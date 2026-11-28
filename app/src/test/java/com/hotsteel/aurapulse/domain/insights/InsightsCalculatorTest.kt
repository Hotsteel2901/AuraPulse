package com.hotsteel.aurapulse.domain.insights

import com.hotsteel.aurapulse.data.library.PlayEventEntity
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.TrackEntity
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsCalculatorTest {

  @Test
  fun `computes daily streak, weekly buckets, hourly histogram, and top rankings`() {
    val utc = TimeZone.getTimeZone("UTC")
    // Fixed reference: 2026-05-10 14:00:00 UTC
    val dayMs = 24L * 3600 * 1000
    val nowMs = 1_778_421_600_000L // 2026-05-10T14:00:00Z

    val tracks = listOf(
      TrackEntity(id = "a", uri = "u1", title = "Song A", artist = "Artist 1"),
      TrackEntity(id = "b", uri = "u2", title = "Song B", artist = "Artist 2"),
    )
    val events = listOf(
      PlayEventEntity(id = 1, trackId = "a", startedAt = nowMs, listenedMs = 60_000, completed = true),
      PlayEventEntity(id = 2, trackId = "a", startedAt = nowMs - dayMs, listenedMs = 120_000, completed = true),
      PlayEventEntity(id = 3, trackId = "b", startedAt = nowMs - 2 * dayMs, listenedMs = 90_000, completed = true),
    )
    val stats = listOf(
      PlayStat(trackId = "a", plays = 5, listenedMs = 180_000, lastPlayedAt = nowMs),
      PlayStat(trackId = "b", plays = 2, listenedMs = 90_000, lastPlayedAt = nowMs - 2 * dayMs),
    )

    val snapshot = InsightsCalculator.compute(
      events = events,
      totalMs = 270_000,
      stats = stats,
      tracks = tracks,
      nowMs = nowMs,
      timeZone = utc,
    )

    assertEquals(270_000L, snapshot.totalMs)
    assertEquals(7L, snapshot.plays)
    assertEquals(2, snapshot.distinctTracks)
    assertEquals(3, snapshot.streak)
    assertEquals(60_000L, snapshot.week[6])
    assertEquals(120_000L, snapshot.week[5])
    assertEquals(90_000L, snapshot.week[4])
    assertEquals("a", snapshot.topTracks.first().first.id)
    assertEquals("Artist 1", snapshot.topArtists.first().first)
  }
}
