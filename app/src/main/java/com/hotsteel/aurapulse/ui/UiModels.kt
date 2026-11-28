package com.hotsteel.aurapulse.ui

import androidx.annotation.StringRes
import androidx.media3.common.Player
import com.hotsteel.aurapulse.data.discovery.DiscoverySource
import com.hotsteel.aurapulse.data.discovery.RemoteTrack
import com.hotsteel.aurapulse.data.github.DeviceCode
import com.hotsteel.aurapulse.data.library.Lyrics
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.domain.insights.InsightsSnapshot

/** One-shot user-facing notification dispatched via Snackbar. */
data class Notice(@param:StringRes val resource: Int, val args: List<Any> = emptyList())

/** Snapshot of active playback transport state observed by the UI. */
data class PlaybackUi(
  val track: TrackEntity? = null,
  val playing: Boolean = false,
  val buffering: Boolean = false,
  val positionMs: Long = 0,
  val durationMs: Long = 0,
  val canSeek: Boolean = false,
  val shuffle: Boolean = false,
  val repeat: Int = Player.REPEAT_MODE_OFF,
  val index: Int = -1,
)

/** UI state for the Discover tab. */
data class DiscoveryUi(
  val source: DiscoverySource = DiscoverySource.PREVIEWS,
  val query: String = "",
  val country: String = "US",
  val customName: String = "",
  val customTemplate: String = "",
  val loading: Boolean = false,
  val searched: Boolean = false,
  val results: List<RemoteTrack> = emptyList(),
  val error: String? = null,
)

/** Byte progress for an active remote track download. */
data class DownloadProgress(val bytes: Long, val total: Long?)

/** Alias keeping existing UI references to InsightsUi cleanly backed by domain InsightsSnapshot. */
typealias InsightsUi = InsightsSnapshot

/** Active GitHub OAuth Device Authorization session state. */
data class DeviceFlow(val code: DeviceCode, val waiting: Boolean = true)

/** Parsed lyrics and user-calibrated sync offset for a single track. */
data class LyricsBundle(val trackId: String, val lyrics: Lyrics, val offsetMs: Int)
