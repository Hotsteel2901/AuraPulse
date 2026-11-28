package com.hotsteel.aurapulse.domain.insights

import com.hotsteel.aurapulse.data.library.PlayEventEntity
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.TrackEntity
import java.util.Calendar
import java.util.TimeZone

/** Aggregated listening statistics rendered by InsightsScreen. */
data class InsightsSnapshot(
  val totalMs: Long = 0,
  val plays: Long = 0,
  val distinctTracks: Int = 0,
  val streak: Int = 0,
  val topTracks: List<Pair<TrackEntity, PlayStat>> = emptyList(),
  val topArtists: List<Pair<String, Long>> = emptyList(),
  val week: List<Long> = List(7) { 0 },
  val hours: List<Int> = List(24) { 0 },
)

/**
 * Pure calculator for listening insights: 7-day listening bars, 24-hour
 * distribution, daily streak, top tracks and top artists.
 */
object InsightsCalculator {
  const val WINDOW_DAYS = 8L
  const val WINDOW_MS = WINDOW_DAYS * 24 * 3600 * 1000

  fun compute(
    events: List<PlayEventEntity>,
    totalMs: Long,
    stats: List<PlayStat>,
    tracks: List<TrackEntity>,
    nowMs: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): InsightsSnapshot {
    val byId = tracks.associateBy { it.id }

    fun calendarAt(ms: Long): Calendar = Calendar.getInstance(timeZone).apply { timeInMillis = ms }
    fun dayKey(calendar: Calendar): Int = calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR)

    val dayKeys = (0..6).associate { offset ->
      val cal = calendarAt(nowMs).apply { add(Calendar.DAY_OF_YEAR, -offset) }
      dayKey(cal) to offset
    }

    val week = MutableList(7) { 0L }
    val hours = MutableList(24) { 0 }
    val playedDays = HashSet<Int>(events.size)

    events.forEach { event ->
      val cal = calendarAt(event.startedAt)
      hours[cal.get(Calendar.HOUR_OF_DAY)] += 1
      val key = dayKey(cal)
      playedDays += key
      val offset = dayKeys[key]
      if (offset != null) {
        week[6 - offset] += event.listenedMs
      }
    }

    var streak = 0
    val cursor = calendarAt(nowMs)
    while (dayKey(cursor) in playedDays) {
      streak++
      cursor.add(Calendar.DAY_OF_YEAR, -1)
    }

    val topTracks = stats
      .sortedByDescending { it.plays }
      .mapNotNull { stat -> byId[stat.trackId]?.let { it to stat } }
      .take(5)

    val topArtists = stats
      .mapNotNull { stat ->
        byId[stat.trackId]?.let { track ->
          (track.artist.ifBlank { track.albumArtist }).ifBlank { "—" } to stat.plays
        }
      }
      .groupBy({ it.first }, { it.second })
      .map { (artist, plays) -> artist to plays.sum() }
      .sortedByDescending { it.second }
      .take(5)

    return InsightsSnapshot(
      totalMs = totalMs,
      plays = stats.sumOf { it.plays },
      distinctTracks = stats.size,
      streak = streak,
      topTracks = topTracks,
      topArtists = topArtists,
      week = week,
      hours = hours,
    )
  }
}
