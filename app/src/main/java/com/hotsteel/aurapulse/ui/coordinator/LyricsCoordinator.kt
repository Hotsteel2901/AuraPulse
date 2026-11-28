package com.hotsteel.aurapulse.ui.coordinator

import android.content.ContentResolver
import android.net.Uri
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.data.library.LibraryRepository
import com.hotsteel.aurapulse.data.library.LrcParser
import com.hotsteel.aurapulse.data.library.LyricEntity
import com.hotsteel.aurapulse.ui.LyricsBundle
import com.hotsteel.aurapulse.ui.PlaybackUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Coordinates local `.lrc` attachment, parsing, offset calibration, and automatic
 * observation of the currently playing track's lyrics.
 */
class LyricsCoordinator(
  private val scope: CoroutineScope,
  private val contentResolver: ContentResolver,
  private val library: LibraryRepository,
  playback: StateFlow<PlaybackUi>,
  private val onNotify: (Int, Array<out Any>) -> Unit,
) {
  private val mutableLyrics = MutableStateFlow<LyricsBundle?>(null)
  val lyrics: StateFlow<LyricsBundle?> = mutableLyrics.asStateFlow()

  init {
    scope.launch {
      playback.map { it.track?.id }.distinctUntilChanged().collect { id ->
        if (id == null) {
          mutableLyrics.value = null
          return@collect
        }
        val stored = library.lyrics(id) ?: run {
          mutableLyrics.value = null
          return@collect
        }
        mutableLyrics.value = LyricsBundle(id, LrcParser.parse(stored.content), stored.offsetMs)
      }
    }
  }

  fun attach(trackId: String, uri: Uri) = scope.launch {
    try {
      val text = contentResolver.openInputStream(uri)?.use { input ->
        input.readBytes().toString(Charsets.UTF_8)
      } ?: error("unreadable")
      val parsed = LrcParser.parse(text)
      if (parsed.lines.isEmpty()) {
        onNotify(R.string.lyrics_parse_failed, emptyArray())
        return@launch
      }
      library.putLyrics(LyricEntity(trackId, text.take(MAX_LYRICS_CHARS), uri.toString(), 0))
      mutableLyrics.value = LyricsBundle(trackId, parsed, 0)
      onNotify(R.string.lyrics_loaded, emptyArray())
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      onNotify(R.string.lyrics_parse_failed, emptyArray())
    }
  }

  fun detach(trackId: String) = scope.launch {
    library.deleteLyrics(trackId)
    mutableLyrics.value = null
  }

  fun setOffset(trackId: String, offsetMs: Int) = scope.launch {
    val stored = library.lyrics(trackId) ?: return@launch
    library.putLyrics(stored.copy(offsetMs = offsetMs))
    mutableLyrics.value = LyricsBundle(trackId, LrcParser.parse(stored.content), offsetMs)
  }

  private companion object {
    const val MAX_LYRICS_CHARS = 400_000
  }
}
