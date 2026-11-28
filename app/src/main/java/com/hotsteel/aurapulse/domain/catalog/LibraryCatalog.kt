package com.hotsteel.aurapulse.domain.catalog

import com.hotsteel.aurapulse.data.LibraryFilter
import com.hotsteel.aurapulse.data.TrackSort
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.TrackEntity

/** Grouped view of tracks belonging to the same album. */
data class AlbumGroup(
  val key: String,
  val title: String,
  val artist: String,
  val tracks: List<TrackEntity>,
)

/** Grouped view of tracks belonging to the same artist. */
data class ArtistGroup(
  val name: String,
  val tracks: List<TrackEntity>,
)

enum class SmartMixType {
  RECENT,
  HEAVY_ROTATION,
  FORGOTTEN,
  LONG_FORM,
}

/**
 * Pure, deterministic catalog operations for grouping, filtering, sorting and
 * assembling smart mixes. Free of Android framework dependencies so every rule
 * can be verified with fast JVM unit tests.
 */
object LibraryCatalog {
  private const val FORGOTTEN_WINDOW_MS = 21L * 24 * 3600 * 1000
  private const val LONG_FORM_MIN_MS = 6L * 60_000

  fun albumGroups(
    tracks: List<TrackEntity>,
    unknownArtistLabel: String = "Unknown artist",
    singlesLabel: String = "Singles",
  ): List<AlbumGroup> =
    tracks.filter { it.album.isNotBlank() || it.artist.isNotBlank() }
      .groupBy { (it.albumArtist.ifBlank { it.artist }).ifBlank { "—" } + "\u0001" + it.album.ifBlank { singlesLabel } }
      .map { (key, list) ->
        val first = list.first()
        AlbumGroup(
          key = key,
          title = first.album.ifBlank { singlesLabel },
          artist = (first.albumArtist.ifBlank { first.artist }).ifBlank { unknownArtistLabel },
          tracks = list.sortedBy { it.trackNumber },
        )
      }
      .sortedBy { it.title.lowercase() }

  fun artistGroups(
    tracks: List<TrackEntity>,
    unknownArtistLabel: String = "Unknown artist",
  ): List<ArtistGroup> =
    tracks.groupBy { it.artist.ifBlank { unknownArtistLabel } }
      .map { (name, list) -> ArtistGroup(name, list) }
      .sortedBy { it.name.lowercase() }

  fun filterAndSort(
    tracks: List<TrackEntity>,
    sort: TrackSort,
    favorites: Set<String>,
    stats: Map<String, PlayStat>,
    filter: LibraryFilter,
  ): List<TrackEntity> {
    val filtered = when (filter) {
      LibraryFilter.ALL -> tracks
      LibraryFilter.FAVORITES -> tracks.filter { it.id in favorites }
      LibraryFilter.DOWNLOADED -> tracks.filter { it.downloadedPath != null }
    }
    return when (sort) {
      TrackSort.ADDED -> filtered.sortedByDescending { it.addedAt }
      TrackSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
      TrackSort.ARTIST -> filtered.sortedWith(
        compareBy({ it.artist.ifBlank { "\uFFFF" }.lowercase() }, { it.album.lowercase() }, { it.trackNumber }),
      )
      TrackSort.DURATION -> filtered.sortedByDescending { it.durationMs }
      TrackSort.PLAYS -> filtered.sortedByDescending { stats[it.id]?.plays ?: 0L }
    }
  }

  fun buildSmartMix(
    type: SmartMixType,
    tracks: List<TrackEntity>,
    stats: Map<String, PlayStat>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<TrackEntity> {
    if (tracks.isEmpty()) return emptyList()
    val picked = when (type) {
      SmartMixType.RECENT -> tracks.sortedByDescending { it.addedAt }.take(30)
      SmartMixType.HEAVY_ROTATION -> tracks
        .sortedByDescending { stats[it.id]?.plays ?: 0L }
        .filter { (stats[it.id]?.plays ?: 0L) > 0L }
        .take(30)
        .ifEmpty { tracks.sortedByDescending { stats[it.id]?.plays ?: 0L }.take(30) }
      SmartMixType.FORGOTTEN -> tracks.filter { track ->
        val last = stats[track.id]?.lastPlayedAt ?: 0L
        last == 0L || last < nowMs - FORGOTTEN_WINDOW_MS
      }.take(40)
      SmartMixType.LONG_FORM -> tracks.filter { it.durationMs > LONG_FORM_MIN_MS }.take(40)
    }
    return picked.ifEmpty { tracks }
  }
}
