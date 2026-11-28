package com.hotsteel.aurapulse.domain.search

import com.hotsteel.aurapulse.data.library.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackSearchEngineTest {

  private val catalog = listOf(
    TrackEntity(id = "1", uri = "content://a/1", title = "Night", artist = "Aura", album = "Dawn"),
    TrackEntity(id = "2", uri = "content://a/2", title = "Nightfall", artist = "Aura", album = "Dusk"),
    TrackEntity(id = "3", uri = "content://a/3", title = "Midnight Run", artist = "Echo", album = "Night"),
    TrackEntity(id = "4", uri = "content://a/4", title = "Sunrise", artist = "Night Owl", album = "Morning"),
    TrackEntity(id = "5", uri = "content://a/5", title = "Ambient", artist = "Solo", album = "Quiet"),
  )

  @Test
  fun `ranks exact title above prefix above substring above artist and album`() {
    val results = TrackSearchEngine.rank(catalog, "night")
    assertEquals(listOf("1", "2", "3", "4"), results.map { it.id })
  }

  @Test
  fun `multi-token query requires all tokens across metadata fields`() {
    val results = TrackSearchEngine.rank(catalog, "aura dusk")
    assertEquals(listOf("2"), results.map { it.id })
  }

  @Test
  fun `blank query returns empty list`() {
    assertTrue(TrackSearchEngine.rank(catalog, "   ").isEmpty())
  }
}
