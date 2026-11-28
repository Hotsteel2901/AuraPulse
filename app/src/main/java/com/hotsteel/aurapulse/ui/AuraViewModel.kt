package com.hotsteel.aurapulse.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hotsteel.aurapulse.AuraApp
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.data.AppSettings
import com.hotsteel.aurapulse.data.LibraryFilter
import com.hotsteel.aurapulse.data.TrackSort
import com.hotsteel.aurapulse.data.discovery.DiscoverySource
import com.hotsteel.aurapulse.data.discovery.RemoteTrack
import com.hotsteel.aurapulse.data.github.AuthState
import com.hotsteel.aurapulse.data.github.SyncState
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.PlaylistEntity
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.domain.catalog.LibraryCatalog
import com.hotsteel.aurapulse.domain.insights.InsightsCalculator
import com.hotsteel.aurapulse.domain.playback.QueueOperations
import com.hotsteel.aurapulse.domain.search.TrackSearchEngine
import com.hotsteel.aurapulse.playback.EqPreset
import com.hotsteel.aurapulse.playback.EqualizerController
import com.hotsteel.aurapulse.playback.PlaybackController
import com.hotsteel.aurapulse.playback.PlaybackEnhancements
import com.hotsteel.aurapulse.playback.SleepTimer
import com.hotsteel.aurapulse.ui.coordinator.DiscoveryCoordinator
import com.hotsteel.aurapulse.ui.coordinator.DownloadCoordinator
import com.hotsteel.aurapulse.ui.coordinator.LibraryCoordinator
import com.hotsteel.aurapulse.ui.coordinator.LyricsCoordinator
import com.hotsteel.aurapulse.ui.coordinator.SyncCoordinator
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Thin application-scoped UI facade wiring focused domain coordinators and
 * [PlaybackController] together.
 *
 * @param connectToService binds the Media3 session on construction. Tests and
 *   headless tooling pass false so the UI can be composed without a playback
 *   service.
 */
class AuraViewModel @JvmOverloads constructor(
  application: Application,
  connectToService: Boolean = true,
) : AndroidViewModel(application) {
  private val container = AuraApp.container
  private val library = container.library
  private val listening = container.listening
  private val settingsStore = container.settings

  private val noticesChannel = Channel<Notice>(Channel.BUFFERED)
  val notices = noticesChannel.receiveAsFlow()

  private val openPlayerChannel = Channel<Unit>(Channel.CONFLATED)
  val openPlayerRequests = openPlayerChannel.receiveAsFlow()

  val settings: StateFlow<AppSettings> = settingsStore.state
  val tracks: StateFlow<List<TrackEntity>> = library.tracks.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
  val playlists: StateFlow<List<PlaylistEntity>> = library.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
  val favorites: StateFlow<Set<String>> = listening.favorites
  val history: StateFlow<List<String>> = listening.history
  val stats: StateFlow<Map<String, PlayStat>> = library.stats.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
  val eq = EqualizerController.state
  val enhancements = PlaybackEnhancements.state
  val sleep = SleepTimer.state

  private val playbackController = PlaybackController(
    application = application,
    scope = viewModelScope,
    library = library,
    settingsStore = settingsStore,
    tracks = tracks,
    onNotify = ::notify,
    onOpenPlayer = { openPlayerChannel.trySend(Unit) },
    connectToService = connectToService,
  )

  private val libraryCoordinator = LibraryCoordinator(
    scope = viewModelScope,
    library = library,
    listening = listening,
    tracks = tracks,
    playlists = playlists,
    onNotify = ::notify,
  )

  private val discoveryCoordinator = DiscoveryCoordinator(
    scope = viewModelScope,
    client = container.discovery,
    preferences = container.discoveryPrefs,
    importer = container.importer,
    library = library,
    onNotify = ::notify,
  )

  private val downloadCoordinator = DownloadCoordinator(
    scope = viewModelScope,
    downloadManager = container.downloads,
    library = library,
    onNotify = ::notify,
  )

  private val lyricsCoordinator = LyricsCoordinator(
    scope = viewModelScope,
    contentResolver = application.contentResolver,
    library = library,
    playback = playbackController.playback,
    onNotify = ::notify,
  )

  private val syncCoordinator = SyncCoordinator(
    application = application,
    scope = viewModelScope,
    account = container.account,
    gist = container.gistSync,
    tracks = tracks,
    playlists = playlists,
    onNotify = ::notify,
  )

  val queue: StateFlow<List<TrackEntity>> = playbackController.queue
  val playback: StateFlow<PlaybackUi> = playbackController.playback
  val ready: StateFlow<Boolean> = playbackController.ready

  val importing: StateFlow<Boolean> = libraryCoordinator.importing
  val selection: StateFlow<Set<String>> = libraryCoordinator.selection
  val storage: StateFlow<Long> = libraryCoordinator.storage

  val discovery: StateFlow<DiscoveryUi> = discoveryCoordinator.state
  val downloads: StateFlow<Map<String, DownloadProgress>> = downloadCoordinator.downloads
  val lyrics: StateFlow<LyricsBundle?> = lyricsCoordinator.lyrics

  val auth: StateFlow<AuthState> = syncCoordinator.auth
  val sync: StateFlow<SyncState> = syncCoordinator.sync
  val syncBusy: StateFlow<Boolean> = syncCoordinator.syncBusy
  val deviceFlow: StateFlow<DeviceFlow?> = syncCoordinator.deviceFlow

  private val mutableSearch = MutableStateFlow("")
  val searchQuery: StateFlow<String> = mutableSearch.asStateFlow()

  private val mutableSearching = MutableStateFlow(false)
  val searching: StateFlow<Boolean> = mutableSearching.asStateFlow()

  val searchResults: StateFlow<List<TrackEntity>> = combine(tracks, searchQuery) { list, query ->
    TrackSearchEngine.rank(list, query)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), emptyList())

  private val mutableInsights = MutableStateFlow(InsightsUi())
  val insights: StateFlow<InsightsUi> = mutableInsights.asStateFlow()

  init {
    viewModelScope.launch { refreshInsights() }
  }

  // ------------------------------------------------------------------ player

  fun play(track: TrackEntity, list: List<TrackEntity> = listOf(track), startPositionMs: Long = 0L) =
    playbackController.play(track, list, startPositionMs)

  fun playShuffled(list: List<TrackEntity>) = playbackController.playShuffled(list)
  fun toggle() = playbackController.toggle()
  fun next() = playbackController.next()
  fun previous() = playbackController.previous()
  fun seek(positionMs: Long) = playbackController.seek(positionMs)
  fun seekToIndex(index: Int) = playbackController.seekToIndex(index)
  fun jumpBy(deltaMs: Long) = playbackController.jumpBy(deltaMs)
  fun toggleShuffle() = playbackController.toggleShuffle()
  fun cycleRepeat() = playbackController.cycleRepeat()
  fun enqueue(track: TrackEntity, playNext: Boolean) = playbackController.enqueue(track, playNext)
  fun moveQueue(from: Int, to: Int) = playbackController.moveQueue(from, to)
  fun removeQueue(index: Int) = playbackController.removeQueue(index)
  fun clearQueue() = playbackController.clearQueue()

  // ---------------------------------------------------------------- library

  fun importUris(uris: List<Uri>) = libraryCoordinator.importUris(uris)
  fun importTree(uri: Uri) = libraryCoordinator.importTree(uri)
  fun rescan() = libraryCoordinator.rescan()
  fun addDirectUrl(title: String, url: String): Boolean = libraryCoordinator.addDirectUrl(title, url)
  fun addRemote(remote: RemoteTrack): Boolean = libraryCoordinator.addRemote(remote)

  fun playRemote(remote: RemoteTrack, list: List<RemoteTrack> = listOf(remote)) {
    val entities = libraryCoordinator.registerRemoteList(list)
    val target = entities.firstOrNull { it.uri == remote.streamUrl } ?: return
    play(target, entities)
  }

  fun toggleFavorite(track: TrackEntity) = libraryCoordinator.toggleFavorite(track)
  fun startSelection(id: String) = libraryCoordinator.startSelection(id)
  fun toggleSelection(id: String) = libraryCoordinator.toggleSelection(id)
  fun selectAll(ids: Collection<String>) = libraryCoordinator.selectAll(ids)
  fun clearSelection() = libraryCoordinator.clearSelection()
  fun deleteTracks(ids: Collection<String>) = libraryCoordinator.deleteTracks(ids)
  fun restoreTracks(tracks: List<TrackEntity>) = libraryCoordinator.restoreTracks(tracks)
  fun removeTrack(track: TrackEntity) = libraryCoordinator.deleteTracks(listOf(track.id))

  fun sortedTracks(
    list: List<TrackEntity>,
    sort: TrackSort,
    favorites: Set<String>,
    stats: Map<String, PlayStat>,
    filter: LibraryFilter,
  ): List<TrackEntity> = LibraryCatalog.filterAndSort(list, sort, favorites, stats, filter)

  // --------------------------------------------------------------- playlists

  fun createPlaylist(name: String) = libraryCoordinator.createPlaylist(name)
  fun renamePlaylist(id: String, name: String) = libraryCoordinator.renamePlaylist(id, name)
  fun deletePlaylist(id: String) = libraryCoordinator.deletePlaylist(id)
  fun duplicatePlaylist(id: String) = libraryCoordinator.duplicatePlaylist(id)
  fun addToPlaylist(playlistId: String, trackId: String) = libraryCoordinator.addToPlaylist(playlistId, trackId)
  fun addManyToPlaylist(playlistId: String, trackIds: List<String>) = libraryCoordinator.addManyToPlaylist(playlistId, trackIds)
  fun removeFromPlaylist(playlistId: String, trackId: String) = libraryCoordinator.removeFromPlaylist(playlistId, trackId)
  fun setPlaylistOrder(playlistId: String, ids: List<String>) = libraryCoordinator.setPlaylistOrder(playlistId, ids)

  fun playPlaylist(playlist: PlaylistEntity, shuffled: Boolean = false) {
    val byId = tracks.value.associateBy { it.id }
    val list = playlist.trackIds().mapNotNull(byId::get)
    if (list.isEmpty()) {
      notify(R.string.playlist_empty)
      return
    }
    if (shuffled) playShuffled(list) else play(list.first(), list)
  }

  fun publishPlaylist(playlist: PlaylistEntity, public: Boolean) = syncCoordinator.publishPlaylist(playlist, public)

  // ------------------------------------------------------------------ search

  fun setSearchQuery(value: String) {
    mutableSearch.value = value
    mutableSearching.value = value.isNotBlank()
  }

  fun submitSearch(value: String) {
    if (value.isNotBlank()) settingsStore.addSearchTerm(value)
  }

  // --------------------------------------------------------------- discovery

  fun setDiscoverySource(source: DiscoverySource) = discoveryCoordinator.setSource(source)
  fun setDiscoveryQuery(value: String) = discoveryCoordinator.setQuery(value)
  fun setCountry(value: String) = discoveryCoordinator.setCountry(value)
  fun saveCustomApi(name: String, template: String): Boolean = discoveryCoordinator.saveCustomApi(name, template)
  fun searchDiscovery() = discoveryCoordinator.search()
  fun browseRadioTag(tag: String) = discoveryCoordinator.browseRadioTag(tag)
  fun importPlaylistFromUrl(url: String) = discoveryCoordinator.importPlaylistFromUrl(url)

  // --------------------------------------------------------------- downloads

  fun download(track: TrackEntity) = downloadCoordinator.download(track)
  fun cancelDownload(id: String) = downloadCoordinator.cancel(id)
  fun removeDownload(track: TrackEntity) = downloadCoordinator.remove(track)

  // ------------------------------------------------------------------ lyrics

  fun attachLyrics(trackId: String, uri: Uri) = lyricsCoordinator.attach(trackId, uri)
  fun detachLyrics(trackId: String) = lyricsCoordinator.detach(trackId)
  fun setLyricsOffset(trackId: String, offsetMs: Int) = lyricsCoordinator.setOffset(trackId, offsetMs)

  // --------------------------------------------------------------- equalizer

  fun setEqEnabled(enabled: Boolean) = EqualizerController.setEnabled(enabled)
  fun setEqBand(index: Int, level: Int) = EqualizerController.setBand(index, level)
  fun applyPreset(preset: EqPreset) = EqualizerController.applyPreset(preset)
  fun savePreset(name: String) { EqualizerController.saveCustomPreset(name); notify(R.string.preset_saved) }
  fun deletePreset(id: String) { EqualizerController.deleteCustomPreset(id); notify(R.string.preset_deleted) }
  fun setBass(enabled: Boolean, strength: Int) = EqualizerController.setBass(enabled, strength)
  fun setVirtualizer(enabled: Boolean, strength: Int) = EqualizerController.setVirtualizer(enabled, strength)
  fun setLoudness(enabled: Boolean, gain: Int) = EqualizerController.setLoudness(enabled, gain)
  fun resetEq() = EqualizerController.reset()

  fun setSpeed(value: Float) = PlaybackEnhancements.setSpeed(value)
  fun setPitch(value: Float) = PlaybackEnhancements.setPitch(value)
  fun setVolume(value: Float) = PlaybackEnhancements.setVolume(value)
  fun setSkipSilence(value: Boolean) = PlaybackEnhancements.setSkipSilence(value)
  fun setLoopA() = playbackController.setLoopA()
  fun setLoopB() = playbackController.setLoopB()
  fun clearLoop() = PlaybackEnhancements.clearLoop()
  fun resetSound() = PlaybackEnhancements.reset()

  fun startSleep(minutes: Int) = SleepTimer.start(minutes)
  fun sleepAtTrackEnd() = SleepTimer.endOfTrack()
  fun cancelSleep() = SleepTimer.cancel()

  // ------------------------------------------------------------------ github

  fun signIn(token: String) = syncCoordinator.signIn(token)
  fun startDeviceFlow() = syncCoordinator.startDeviceFlow()
  fun cancelDeviceFlow() = syncCoordinator.cancelDeviceFlow()
  fun signOut() = syncCoordinator.signOut()
  fun refreshSyncState() = syncCoordinator.refreshSyncState()
  fun pushBackup() = syncCoordinator.pushBackup()
  fun pullBackup() = syncCoordinator.pullBackup()
  fun exportBackup(uri: Uri) = syncCoordinator.exportBackup(uri)
  fun importBackup(uri: Uri) = syncCoordinator.importBackup(uri)

  // --------------------------------------------------------------- insights

  fun refreshInsights() = viewModelScope.launch {
    try {
      val now = System.currentTimeMillis()
      val events = library.eventsSince(now - InsightsCalculator.WINDOW_MS)
      val totalMs = library.totalMs()
      val statsList = library.topStats()
      mutableInsights.value = InsightsCalculator.compute(
        events = events,
        totalMs = totalMs,
        stats = statsList,
        tracks = tracks.value,
        nowMs = now,
      )
    } catch (_: Exception) {
      // Insights are best-effort; retain previous snapshot on transient errors.
    }
  }

  fun clearListening() = viewModelScope.launch {
    library.clearListening()
    library.clearQueueState()
    listening.clearResume()
    listening.clearHistory()
    refreshInsights()
  }

  // ---------------------------------------------------------------- settings

  fun updateSettings(transform: (AppSettings) -> AppSettings) = settingsStore.update(transform)
  fun setLanguage(tag: String) = settingsStore.setLanguage(tag)
  fun clearSearchHistory() = settingsStore.clearSearchHistory()
  fun clearArtworkCache() = libraryCoordinator.clearArtworkCache()
  fun refreshStorage() = libraryCoordinator.refreshStorage()

  // ---------------------------------------------------------------- internal

  private fun notify(@StringRes resource: Int, args: Array<out Any> = emptyArray()) {
    noticesChannel.trySend(Notice(resource, args.toList()))
  }

  override fun onCleared() {
    downloadCoordinator.cancelAll()
    playbackController.release()
    noticesChannel.close()
    openPlayerChannel.close()
    super.onCleared()
  }
}

internal fun clearQueueKeepingCurrent(player: Player) = QueueOperations.clearKeepingCurrent(player)
