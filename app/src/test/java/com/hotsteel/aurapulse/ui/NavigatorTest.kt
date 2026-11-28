package com.hotsteel.aurapulse.ui

import com.hotsteel.aurapulse.domain.playback.QueueOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigatorTest {

  @Test
  fun `navigator guards against duplicate adjacent pushes and empty stack pops`() {
    val nav = Navigator(Route.Library)
    assertFalse(nav.canPop)
    assertFalse(nav.pop())

    nav.navigate(Route.Search)
    nav.navigate(Route.Search) // duplicate ignored
    assertEquals(2, nav.depth)
    assertEquals(Route.Search, nav.current)

    assertTrue(nav.pop())
    assertEquals(Route.Library, nav.current)
    assertFalse(nav.pop())
  }

  @Test
  fun `selectTab resets deep backstack cleanly to chosen root tab`() {
    val nav = Navigator(Route.Library)
    nav.navigate(Route.Search)
    nav.navigate(Route.Album("k"))
    assertEquals(3, nav.depth)

    nav.selectTab(Route.Discover)
    assertEquals(1, nav.depth)
    assertEquals(Route.Discover, nav.current)
  }

  @Test
  fun `queue restore index follows playing track id when earlier items vanish`() {
    val saved = listOf("t1", "t2", "t3", "t4")
    val available = listOf("t3", "t4")
    assertEquals(0, QueueOperations.resolveRestoredIndex(saved, savedIndex = 2, availableIds = available))
  }
}
