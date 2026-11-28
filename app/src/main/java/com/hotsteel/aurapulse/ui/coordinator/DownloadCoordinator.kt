package com.hotsteel.aurapulse.ui.coordinator

import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.ErrorFormatter
import com.hotsteel.aurapulse.data.library.DownloadManager
import com.hotsteel.aurapulse.data.library.LibraryRepository
import com.hotsteel.aurapulse.data.library.SegmentedStreamException
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.DownloadProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates private offline downloads of remote audio tracks with throttled
 * progress updates and cancellation cleanup.
 */
class DownloadCoordinator(
  private val scope: CoroutineScope,
  private val downloadManager: DownloadManager,
  private val library: LibraryRepository,
  private val onNotify: (Int, Array<out Any>) -> Unit,
) {
  private val mutableDownloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
  val downloads: StateFlow<Map<String, DownloadProgress>> = mutableDownloads.asStateFlow()

  private val jobs = mutableMapOf<String, Job>()

  fun download(track: TrackEntity) {
    if (jobs.containsKey(track.id)) return
    val job = scope.launch {
      try {
        mutableDownloads.update { it + (track.id to DownloadProgress(0, null)) }
        var lastReportMs = 0L
        val path = downloadManager.download(track) { bytes, total ->
          val nowMs = System.nanoTime() / 1_000_000
          if (nowMs - lastReportMs > PROGRESS_THROTTLE_MS || (total != null && bytes >= total)) {
            lastReportMs = nowMs
            mutableDownloads.update { it + (track.id to DownloadProgress(bytes, total)) }
          }
        }
        library.setDownloadedPath(track.id, path)
        onNotify(R.string.download_complete, emptyArray())
      } catch (e: CancellationException) {
        onNotify(R.string.download_cancelled, emptyArray())
        throw e
      } catch (_: SegmentedStreamException) {
        onNotify(R.string.download_stream_not_supported, emptyArray())
      } catch (e: Exception) {
        onNotify(R.string.download_failed, arrayOf(ErrorFormatter.safeMessage(e)))
      } finally {
        mutableDownloads.update { it - track.id }
        jobs.remove(track.id)
      }
    }
    jobs[track.id] = job
  }

  fun cancel(id: String) {
    jobs[id]?.cancel()
    downloadManager.cancel(id)
  }

  fun remove(track: TrackEntity) = scope.launch {
    downloadManager.remove(track.downloadedPath)
    library.setDownloadedPath(track.id, null)
    onNotify(R.string.download_removed, emptyArray())
  }

  fun cancelAll() {
    jobs.values.forEach { it.cancel() }
    jobs.clear()
  }

  private companion object {
    const val PROGRESS_THROTTLE_MS = 250L
  }
}
