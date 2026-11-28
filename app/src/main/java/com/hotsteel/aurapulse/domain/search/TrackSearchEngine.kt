package com.hotsteel.aurapulse.domain.search

import com.hotsteel.aurapulse.data.library.TrackEntity
import java.util.Locale

/**
 * Weighted local track search engine.
 *
 * Ranks matches by specificity: exact title > title prefix > title substring >
 * artist prefix > artist substring > album substring > path match, breaking ties
 * alphabetically by title.
 */
object TrackSearchEngine {
  private const val DEFAULT_LIMIT = 80

  fun rank(
    tracks: List<TrackEntity>,
    query: String,
    limit: Int = DEFAULT_LIMIT,
    locale: Locale = Locale.getDefault(),
  ): List<TrackEntity> {
    val needle = query.trim().lowercase(locale)
    if (needle.isEmpty()) return emptyList()
    val tokens = needle.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.isEmpty()) return emptyList()

    return tracks.mapNotNull { track ->
      val title = track.title.lowercase(locale)
      val artist = track.artist.lowercase(locale)
      val album = track.album.lowercase(locale)
      val haystack = "$title $artist $album ${track.uri.lowercase(locale)}"
      if (!tokens.all { haystack.contains(it) }) return@mapNotNull null

      var score = 0
      if (title == needle) score += 120
      if (title.startsWith(needle)) score += 70
      if (title.contains(needle)) score += 45
      if (artist.startsWith(needle)) score += 35
      if (artist.contains(needle)) score += 20
      if (album.contains(needle)) score += 12
      if (tokens.size > 1) score += 10
      track to score
    }
      .sortedWith(compareByDescending<Pair<TrackEntity, Int>> { it.second }.thenBy { it.first.title.lowercase(locale) })
      .take(limit)
      .map { it.first }
  }
}
