package com.hotsteel.aurapulse.ui.coordinator

import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.ErrorFormatter
import com.hotsteel.aurapulse.data.discovery.DiscoveryClient
import com.hotsteel.aurapulse.data.discovery.DiscoveryPreferences
import com.hotsteel.aurapulse.data.discovery.DiscoverySource
import com.hotsteel.aurapulse.data.library.LibraryRepository
import com.hotsteel.aurapulse.data.library.PlaylistImporter
import com.hotsteel.aurapulse.data.library.Source
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.data.library.stableId
import com.hotsteel.aurapulse.ui.DiscoveryUi
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates remote discovery (iTunes previews, Radio Browser stations,
 * custom HTTPS JSON sources) and remote M3U/JSON playlist imports.
 */
class DiscoveryCoordinator(
  private val scope: CoroutineScope,
  private val client: DiscoveryClient,
  private val preferences: DiscoveryPreferences,
  private val importer: PlaylistImporter,
  private val library: LibraryRepository,
  private val onNotify: (Int, Array<out Any>) -> Unit,
) {
  private val initialCustom = preferences.loadCustomSource()
  private val mutableState = MutableStateFlow(
    DiscoveryUi(
      country = Locale.getDefault().country.uppercase(Locale.US)
        .takeIf { it.matches(COUNTRY_REGEX) } ?: "US",
      customName = initialCustom.name,
      customTemplate = initialCustom.template,
    ),
  )
  val state: StateFlow<DiscoveryUi> = mutableState.asStateFlow()

  private var searchJob: Job? = null

  fun setSource(source: DiscoverySource) {
    searchJob?.cancel()
    mutableState.update {
      it.copy(source = source, searched = false, results = emptyList(), error = null, loading = false)
    }
  }

  fun setQuery(value: String) = mutableState.update { it.copy(query = value) }

  fun setCountry(value: String) = mutableState.update {
    it.copy(country = value.uppercase(Locale.US).take(2))
  }

  fun saveCustomApi(name: String, template: String): Boolean {
    if (name.isBlank() || !DiscoveryClient.isValidTemplate(template)) {
      onNotify(R.string.invalid_custom_source, emptyArray())
      return false
    }
    val saved = preferences.saveCustomSource(name, template)
    mutableState.update { it.copy(customName = saved.name, customTemplate = saved.template) }
    return true
  }

  fun search() {
    val current = mutableState.value
    if (current.source != DiscoverySource.RADIO && current.query.isBlank()) {
      onNotify(R.string.enter_search, emptyArray())
      return
    }
    if (current.source == DiscoverySource.RADIO && current.query.isBlank() && !current.country.matches(COUNTRY_REGEX)) {
      onNotify(R.string.invalid_country, emptyArray())
      return
    }
    if (current.source == DiscoverySource.CUSTOM && current.customTemplate.isBlank()) {
      onNotify(R.string.configure_custom_first, emptyArray())
      return
    }
    searchJob?.cancel()
    searchJob = scope.launch {
      mutableState.update { it.copy(loading = true, searched = true, error = null) }
      try {
        val results = when (current.source) {
          DiscoverySource.PREVIEWS -> client.previews(current.query, current.country)
          DiscoverySource.RADIO -> client.radio(current.query, current.country)
          DiscoverySource.CUSTOM -> client.custom(current.customTemplate, current.query)
        }
        mutableState.update { it.copy(loading = false, results = results) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        mutableState.update {
          it.copy(loading = false, results = emptyList(), error = ErrorFormatter.safeMessage(e))
        }
      }
    }
  }

  fun browseRadioTag(tag: String) {
    searchJob?.cancel()
    searchJob = scope.launch {
      mutableState.update {
        it.copy(source = DiscoverySource.RADIO, query = tag, loading = true, searched = true, error = null)
      }
      runCatching { client.radioByTag(tag) }
        .onSuccess { results -> mutableState.update { it.copy(loading = false, results = results) } }
        .onFailure { error ->
          mutableState.update { it.copy(loading = false, error = ErrorFormatter.safeMessage(error)) }
        }
    }
  }

  fun importPlaylistFromUrl(url: String) = scope.launch {
    try {
      val imported = importer.fetch(url)
      val playlist = library.createPlaylist(imported.name)
      var added = 0
      val ids = mutableListOf<String>()
      imported.entries.take(LibraryRepository.MAX_PLAYLIST).forEach { entry ->
        if (!entry.url.startsWith("http")) return@forEach
        val track = TrackEntity(
          id = stableId("remote", entry.url),
          uri = entry.url,
          title = entry.title.take(200),
          artist = entry.artist,
          durationMs = entry.durationMs,
          source = Source.DIRECT,
        )
        if (library.add(track)) added++
        ids += track.id
      }
      if (playlist != null) library.setPlaylistTracks(playlist.id, ids)
      onNotify(R.string.playlist_imported, arrayOf(added))
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      onNotify(R.string.playlist_import_failed, emptyArray())
    }
  }

  private companion object {
    val COUNTRY_REGEX = Regex("[A-Z]{2}")
  }
}
