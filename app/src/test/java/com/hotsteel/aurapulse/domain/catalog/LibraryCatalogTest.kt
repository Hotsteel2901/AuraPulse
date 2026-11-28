package com.hotsteel.aurapulse.domain.catalog

import com.hotsteel.aurapulse.data.LibraryFilter
import com.hotsteel.aurapulse.data.TrackSort
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.TrackEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryCatalogTest {

  private val t1 = TrackEntity(id = "1", uri = "u1", title = "Beta", artist = "Zeta", album = "Orbit", trackNumber = 2, durationMs = 200_000, addedAt = 100)
  private val t2 = TrackEntity(id = "2", uri = "u2", title = "Alpha", artist = "Zeta", album = "Orbit", trackNumber = 1, durationMs = 420_000, addedAt = 300, downloadedPath = "/dl/2.mp3")
  private val t3 = TrackEntity(id = "3", uri = "u3", title = "Gamma", artist = "Apex", album = "", trackNumber = 1, durationMs = 150_000, addedAt = 200)

  @Test
  fun `albumGroups orders tracks by trackNumber and albums alphabetically`() {
    val groups = LibraryCatalog.albumGroups(listOf(t1, t2, t3))
    assertEquals(listOf("Orbit", "Singles"), groups.map { it.title })
    assertEquals(listOf("2", "1"), groups.first().tracks.map { it.id })
  }

  @Test
  fun `filterAndSort filters favorites and downloaded tracks and sorts accurately`() {
    val stats = mapOf("1" to PlayStat("1", 10, 1000, 1000), "3" to PlayStat("3", 25, 2000, 2000))
    val byPlays = LibraryCatalog.filterAndSort(listOf(t1, t2, t3), TrackSort.PLAYS, emptySet(), stats, LibraryFilter.ALL)
    assertEquals(listOf("3", "1", "2"), byPlays.map { it.id })

    val downloaded = LibraryCatalog.filterAndSort(listOf(t1, t2, t3), TrackSort.TITLE, emptySet(), stats, LibraryFilter.DOWNLOADED)
    assertEquals(listOf("2"), downloaded.map { it.id })

    val favs = LibraryCatalog.filterAndSort(listOf(t1, t2, t3), TrackSort.TITLE, setOf("1", "3"), stats, LibraryFilter.FAVORITES)
    assertEquals(listOf("1", "3"), favs.map { it.id })
  }

  @Test
  fun `buildSmartMix selects long form and recent tracks cleanly`() {
    val longForm = LibraryCatalog.buildSmartMix(SmartMixType.LONG_FORM, listOf(t1, t2, t3), emptyMap())
    assertEquals(listOf("2"), longForm.map { it.id })

    val recent = LibraryCatalog.buildSmartMix(SmartMixType.RECENT, listOf(t1, t2, t3), emptyMap())
    assertEquals(listOf("2", "3", "1"), recent.map { it.id })
  }
}
