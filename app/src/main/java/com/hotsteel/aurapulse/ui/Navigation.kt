package com.hotsteel.aurapulse.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember

/** Flat route table for all AuraPulse destinations. */
sealed interface Route {
  data object Library : Route
  data object Discover : Route
  data object Insights : Route
  data object Settings : Route
  data object Search : Route
  data object AllTracks : Route
  data object Favorites : Route
  data object Playlists : Route
  data class Playlist(val id: String) : Route
  data class Album(val key: String) : Route
  data class Artist(val name: String) : Route
  data object Equalizer : Route
  data object Account : Route
  data object Downloads : Route
  data object About : Route
}

val Route.isRoot: Boolean
  get() = this is Route.Library || this is Route.Discover || this is Route.Insights || this is Route.Settings

/**
 * Deterministic back-stack controller that prevents empty-stack crashes on
 * rapid double-back taps and avoids pushing duplicate adjacent destinations.
 */
@Stable
class Navigator(initialRoute: Route = Route.Library) {
  private val backStack = mutableStateListOf(initialRoute)

  val current: Route get() = backStack.last()
  val canPop: Boolean get() = backStack.size > 1
  val depth: Int get() = backStack.size

  fun navigate(route: Route) {
    if (backStack.lastOrNull() == route) return
    backStack.add(route)
  }

  fun selectTab(route: Route) {
    if (backStack.size == 1) {
      if (backStack[0] != route) backStack[0] = route
    } else {
      backStack.clear()
      backStack.add(route)
    }
  }

  fun pop(): Boolean {
    if (backStack.size <= 1) return false
    backStack.removeAt(backStack.lastIndex)
    return true
  }
}

@Composable
fun rememberNavigator(initialRoute: Route = Route.Library): Navigator =
  remember(initialRoute) { Navigator(initialRoute) }
