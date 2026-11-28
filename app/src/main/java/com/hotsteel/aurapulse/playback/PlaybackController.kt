package com.hotsteel.aurapulse.playback

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.ErrorFormatter
import com.hotsteel.aurapulse.data.SettingsStore
import com.hotsteel.aurapulse.data.library.LibraryRepository
import com.hotsteel.aurapulse.data.library.Source
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.data.library.decodeIds
import com.hotsteel.aurapulse.domain.playback.QueueOperations
import com.hotsteel.aurapulse.ui.PlaybackUi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the Media3 [MediaController] binding, playback state polling, queue
 * mutations, and session restoration so [com.hotsteel.aurapulse.ui.AuraViewModel]
 * stays decoupled from Media3 plumbing.
 */
class PlaybackController(
  private val application: Application,
  private val scope: CoroutineScope,
  private val library: LibraryRepository,
  private val settingsStore: SettingsStore,
  private val tracks: StateFlow<List<TrackEntity>>,
  private val onNotify: (Int, Array<out Any>) -> Unit,
  private val onOpenPlayer: () -> Unit,
  connectToService: Boolean = true,
) {
  private val mutableQueue = MutableStateFlow<List<TrackEntity>>(emptyList())
  val queue: StateFlow<List<TrackEntity>> = mutableQueue.asStateFlow()

  private val mutablePlayback = MutableStateFlow(PlaybackUi())
  val playback: StateFlow<PlaybackUi> = mutablePlayback.asStateFlow()

  private val mutableReady = MutableStateFlow(false)
  val ready: StateFlow<Boolean> = mutableReady.asStateFlow()

  private val libraryIndex = mutableMapOf<String, TrackEntity>()
  private val sessionTracks = mutableMapOf<String, TrackEntity>()
  private var controller: MediaController? = null
  private var restored = false

  private val controllerFuture: ListenableFuture<MediaController>? =
    if (connectToService) {
      MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)),
      ).buildAsync()
    } else {
      null
    }

  private val listener = object : Player.Listener {
    override fun onEvents(player: Player, events: Player.Events) {
      if (events.contains(Player.EVENT_TIMELINE_CHANGED)) refreshQueue(player)
      refresh(player)
    }

    override fun onPlayerError(error: PlaybackException) {
      val id = controller?.currentMediaItem?.mediaId
      val known = id?.let { tracks.value.firstOrNull { track -> track.id == it } }
      if (known != null && known.source == Source.LOCAL) {
        scope.launch { library.markMissing(known.id, true) }
        onNotify(R.string.track_missing, emptyArray())
      } else {
        onNotify(R.string.playback_error, arrayOf(ErrorFormatter.safeMessage(error)))
      }
      controller?.let { player ->
        if (player.mediaItemCount > player.currentMediaItemIndex + 1) player.seekToNextMediaItem()
      }
    }
  }

  init {
    val future = controllerFuture
    future?.addListener({
      runCatching { future.get() }.onSuccess { media ->
        controller = media
        media.addListener(listener)
        refreshQueue(media)
        refresh(media)
        mutableReady.value = true
        maybeRestoreSession()
      }.onFailure {
        onNotify(R.string.player_unavailable, arrayOf(ErrorFormatter.safeMessage(it)))
      }
    }, ContextCompat.getMainExecutor(application))

    scope.launch {
      library.tracks.collect { list ->
        libraryIndex.clear()
        list.forEach { libraryIndex[it.id] = it }
        controller?.let {
          refreshQueue(it)
          refresh(it)
        }
      }
    }

    scope.launch {
      while (isActive) {
        val player = controller
        val observed = mutablePlayback.subscriptionCount.value > 0
        if (player != null && player.isPlaying && observed) refresh(player)
        delay(if (player?.isPlaying == true && observed) 400L else 1500L)
      }
    }
  }

  fun play(track: TrackEntity, list: List<TrackEntity> = listOf(track), startPositionMs: Long = 0L) {
    val player = controller ?: run { onNotify(R.string.player_connecting, emptyArray()); return }
    val playable = list.distinctBy { it.id }.filter { it.uri.isNotBlank() }
    val index = playable.indexOfFirst { it.id == track.id }
    if (index < 0) {
      onNotify(R.string.track_unavailable, emptyArray())
      return
    }
    playable.forEach { sessionTracks[it.id] = it }
    runCatching {
      player.setMediaItems(playable.map(::toMediaItem), index, startPositionMs.coerceAtLeast(0))
      player.prepare()
      player.play()
      refreshQueue(player)
      refresh(player)
      onOpenPlayer()
    }.onFailure {
      onNotify(R.string.playback_error, arrayOf(ErrorFormatter.safeMessage(it)))
    }
  }

  fun playShuffled(list: List<TrackEntity>) {
    if (list.isEmpty()) return
    val player = controller ?: return
    player.shuffleModeEnabled = true
    play(list.random(), list)
  }

  fun toggle() {
    val player = controller ?: return
    when {
      player.playbackState == Player.STATE_ENDED -> {
        player.seekTo(0)
        player.play()
      }
      player.isPlaying || player.playWhenReady -> player.pause()
      else -> player.play()
    }
  }

  fun next() {
    controller?.seekToNextMediaItem()
  }

  fun previous() {
    controller?.let {
      if (it.isCurrentMediaItemSeekable && it.currentPosition > 3000) it.seekTo(0)
      else it.seekToPreviousMediaItem()
    }
  }

  fun seek(positionMs: Long) {
    controller?.seekTo(positionMs.coerceAtLeast(0))
  }

  fun seekToIndex(index: Int) {
    controller?.let {
      if (index in 0 until it.mediaItemCount) {
        it.seekTo(index, 0)
        it.prepare()
        it.play()
      }
    }
  }

  fun jumpBy(deltaMs: Long) {
    controller?.let { player ->
      if (!player.isCurrentMediaItemSeekable) return
      val end = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: Long.MAX_VALUE
      player.seekTo((player.currentPosition + deltaMs).coerceIn(0, end))
    }
  }

  fun toggleShuffle() {
    controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
  }

  fun cycleRepeat() {
    controller?.let {
      it.repeatMode = when (it.repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
      }
    }
  }

  fun enqueue(track: TrackEntity, playNext: Boolean) {
    val player = controller ?: return
    if (track.uri.isBlank()) {
      onNotify(R.string.track_unavailable, emptyArray())
      return
    }
    sessionTracks[track.id] = track
    val index = if (playNext && player.currentMediaItem != null) {
      (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
    } else {
      player.mediaItemCount
    }
    runCatching {
      player.addMediaItem(index, toMediaItem(track))
      if (player.playbackState == Player.STATE_IDLE) player.prepare()
      refreshQueue(player)
    }
    onNotify(if (playNext) R.string.play_next else R.string.add_to_queue, emptyArray())
  }

  fun moveQueue(from: Int, to: Int) {
    controller?.let {
      if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) {
        it.moveMediaItem(from, to)
      }
    }
  }

  fun removeQueue(index: Int) {
    controller?.let {
      if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }
  }

  fun clearQueue() {
    controller?.let(QueueOperations::clearKeepingCurrent)
  }

  fun setLoopA() {
    val player = controller ?: return
    if (!player.isCurrentMediaItemSeekable) {
      onNotify(R.string.loop_unavailable, emptyArray())
      return
    }
    PlaybackEnhancements.setLoopStart(player.currentPosition)
  }

  fun setLoopB() {
    val player = controller ?: return
    if (!PlaybackEnhancements.setLoopEnd(player.currentPosition)) {
      onNotify(R.string.loop_invalid_end, emptyArray())
    }
  }

  fun release() {
    controller?.removeListener(listener)
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controller = null
  }

  private fun trackOf(item: MediaItem): TrackEntity =
    libraryIndex[item.mediaId] ?: sessionTracks[item.mediaId] ?: TrackEntity(
      id = item.mediaId,
      uri = item.localConfiguration?.uri?.toString().orEmpty(),
      title = item.mediaMetadata.title?.toString().orEmpty().ifBlank { "Unknown" },
      artist = item.mediaMetadata.artist?.toString().orEmpty(),
      album = item.mediaMetadata.albumTitle?.toString().orEmpty(),
      source = Source.DIRECT,
      artworkUri = item.mediaMetadata.artworkUri?.toString(),
    )

  private fun refreshQueue(player: Player) {
    val list = (0 until player.mediaItemCount).map { trackOf(player.getMediaItemAt(it)) }
    if (mutableQueue.value != list) mutableQueue.value = list
  }

  private fun refresh(player: Player) {
    val found = player.currentMediaItem?.let(::trackOf)
    val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
    mutablePlayback.value = PlaybackUi(
      track = found,
      playing = player.isPlaying,
      buffering = player.playbackState == Player.STATE_BUFFERING,
      positionMs = player.currentPosition.coerceAtLeast(0),
      durationMs = duration,
      canSeek = player.isCurrentMediaItemSeekable && duration > 0,
      shuffle = player.shuffleModeEnabled,
      repeat = player.repeatMode,
      index = player.currentMediaItemIndex.takeIf { player.currentMediaItem != null } ?: -1,
    )
  }

  private fun toMediaItem(track: TrackEntity): MediaItem {
    val local = track.downloadedPath?.let(::File)?.takeIf { it.isFile }
    val uri = local?.let(Uri::fromFile) ?: Uri.parse(track.uri)
    return MediaItem.Builder()
      .setMediaId(track.id)
      .setUri(uri)
      .setMediaMetadata(
        MediaMetadata.Builder()
          .setTitle(track.title)
          .setArtist(track.artist.ifBlank { null })
          .setAlbumTitle(track.album.ifBlank { null })
          .setArtworkUri(track.artworkUri?.let(Uri::parse))
          .build(),
      )
      .build()
  }

  private fun maybeRestoreSession() {
    if (restored) return
    restored = true
    if (!settingsStore.current.resumeOnLaunch) return
    scope.launch {
      val player = controller ?: return@launch
      if (player.mediaItemCount > 0) return@launch
      val saved = library.loadQueue() ?: return@launch
      val savedIds = decodeIds(saved.trackIdsJson)
      val known = tracks.value.associateBy { it.id }
      val items = savedIds.mapNotNull(known::get)
      if (items.isEmpty()) return@launch
      val restoredIndex = QueueOperations.resolveRestoredIndex(
        savedIds = savedIds,
        savedIndex = saved.index,
        availableIds = items.map { it.id },
      )
      if (restoredIndex < 0) return@launch
      player.setMediaItems(items.map(::toMediaItem), restoredIndex, saved.positionMs)
      player.prepare()
      refreshQueue(player)
      refresh(player)
    }
  }
}
