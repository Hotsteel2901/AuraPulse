package com.hotsteel.aurapulse.ui.coordinator

import android.net.Uri
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.ErrorFormatter
import com.hotsteel.aurapulse.data.discovery.RemoteTrack
import com.hotsteel.aurapulse.data.library.LibraryRepository
import com.hotsteel.aurapulse.data.library.ListeningStore
import com.hotsteel.aurapulse.data.library.PlaylistEntity
import com.hotsteel.aurapulse.data.library.Source
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.data.library.stableId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Coordinates local library imports, rescanning, remote track registration,
 * multi-select state, track removal/restoration, and playlist CRUD operations.
 */
class LibraryCoordinator(
  private val scope: CoroutineScope,
  private val library: LibraryRepository,
  private val listening: ListeningStore,
  private val tracks: StateFlow<List<TrackEntity>>,
  private val playlists: StateFlow<List<PlaylistEntity>>,
  private val onNotify: (Int, Array<out Any>) -> Unit,
) {
  private val mutableImporting = MutableStateFlow(false)
  val importing: StateFlow<Boolean> = mutableImporting.asStateFlow()

  private val mutableSelection = MutableStateFlow<Set<String>>(emptySet())
  val selection: StateFlow<Set<String>> = mutableSelection.asStateFlow()

  private val mutableStorage = MutableStateFlow(0L)
  val storage: StateFlow<Long> = mutableStorage.asStateFlow()

  fun importUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    scope.launch {
      mutableImporting.value = true
      try {
        val result = library.importUris(uris)
        onNotify(R.string.import_result, arrayOf(result.added, result.skipped, result.failed))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        onNotify(R.string.import_failed, arrayOf(ErrorFormatter.safeMessage(e)))
      } finally {
        mutableImporting.value = false
      }
    }
  }

  fun importTree(uri: Uri) {
    scope.launch {
      mutableImporting.value = true
      try {
        val result = library.importTree(uri)
        val resId = if (result.limited) R.string.import_result_limited else R.string.import_result
        onNotify(resId, arrayOf(result.added, result.skipped, result.failed))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        onNotify(R.string.import_failed, arrayOf(ErrorFormatter.safeMessage(e)))
      } finally {
        mutableImporting.value = false
      }
    }
  }

  fun rescan() {
    scope.launch {
      mutableImporting.value = true
      try {
        val result = library.rescan()
        onNotify(R.string.settings_rescan_done, arrayOf(result.added, result.missing))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        onNotify(R.string.action_failed, arrayOf(ErrorFormatter.safeMessage(e)))
      } finally {
        mutableImporting.value = false
      }
    }
  }

  fun addDirectUrl(title: String, url: String): Boolean {
    val parsed = url.trim().toHttpUrlOrNull()
    if (title.isBlank() || parsed == null || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
      onNotify(R.string.invalid_stream, emptyArray())
      return false
    }
    val normalized = parsed.toString()
    scope.launch {
      val added = library.add(
        TrackEntity(
          id = stableId("url", normalized),
          uri = normalized,
          title = title.trim().take(200),
          source = Source.DIRECT,
          artist = parsed.host,
        ),
      )
      onNotify(if (added) R.string.added_to_library else R.string.already_in_library, emptyArray())
    }
    return true
  }

  fun addRemote(remote: RemoteTrack): Boolean {
    if (!remote.streamUrl.startsWith("http")) return false
    scope.launch {
      val added = library.add(remote.toTrackEntity())
      onNotify(if (added) R.string.added_to_library else R.string.already_in_library, emptyArray())
    }
    return true
  }

  fun registerRemoteList(list: List<RemoteTrack>): List<TrackEntity> {
    val entities = list.map { it.toTrackEntity() }
    scope.launch { entities.forEach { entity -> library.add(entity) } }
    return entities
  }

  fun toggleFavorite(track: TrackEntity) {
    val added = listening.toggleFavorite(track.id)
    if (added && tracks.value.none { it.id == track.id }) {
      scope.launch { library.add(track) }
    }
  }

  fun startSelection(id: String) = mutableSelection.update { it + id }
  fun toggleSelection(id: String) = mutableSelection.update { if (id in it) it - id else it + id }
  fun selectAll(ids: Collection<String>) = mutableSelection.update { it + ids }
  fun clearSelection() = mutableSelection.update { emptySet() }

  fun deleteTracks(ids: Collection<String>) {
    scope.launch {
      val removed = library.delete(ids)
      removed.forEach { listening.removeTrack(it.id) }
      mutableSelection.value = emptySet()
      onNotify(R.string.tracks_removed, arrayOf(removed.size))
    }
  }

  fun restoreTracks(tracks: List<TrackEntity>) {
    scope.launch {
      library.restore(tracks)
      onNotify(R.string.restored, emptyArray())
    }
  }

  fun createPlaylist(name: String) = scope.launch {
    if (library.createPlaylist(name) == null) {
      onNotify(R.string.action_failed, arrayOf("empty name"))
    } else {
      onNotify(R.string.playlist_new, emptyArray())
    }
  }

  fun renamePlaylist(id: String, name: String) = scope.launch { library.renamePlaylist(id, name) }
  fun deletePlaylist(id: String) = scope.launch { library.deletePlaylist(id) }
  fun duplicatePlaylist(id: String) = scope.launch { library.duplicatePlaylist(id) }

  fun addToPlaylist(playlistId: String, trackId: String) = scope.launch {
    library.addToPlaylist(playlistId, trackId)
    val count = (playlists.value.firstOrNull { it.id == playlistId }?.trackIds()?.size ?: 0) + 1
    onNotify(R.string.playlist_track_count, arrayOf(count))
  }

  fun addManyToPlaylist(playlistId: String, trackIds: List<String>) = scope.launch {
    trackIds.forEach { library.addToPlaylist(playlistId, it) }
    mutableSelection.value = emptySet()
    val count = playlists.value.firstOrNull { it.id == playlistId }?.trackIds()?.size ?: trackIds.size
    onNotify(R.string.playlist_track_count, arrayOf(count))
  }

  fun removeFromPlaylist(playlistId: String, trackId: String) = scope.launch {
    library.removeFromPlaylist(playlistId, trackId)
  }

  fun setPlaylistOrder(playlistId: String, ids: List<String>) = scope.launch {
    library.setPlaylistTracks(playlistId, ids)
  }

  fun clearArtworkCache() = scope.launch {
    library.clearArtworkCache()
    onNotify(R.string.settings_cache_cleared, emptyArray())
  }

  fun refreshStorage() = scope.launch {
    mutableStorage.value = library.storageBytes()
  }

  private fun RemoteTrack.toTrackEntity(): TrackEntity = TrackEntity(
    id = stableId("remote", streamUrl),
    uri = streamUrl,
    title = title.take(200),
    artist = artist,
    album = album,
    durationMs = durationMs,
    source = source,
    artworkUri = artworkUrl,
  )
}
