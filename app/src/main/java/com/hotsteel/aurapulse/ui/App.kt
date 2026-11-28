package com.hotsteel.aurapulse.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.ui.components.AuraBackdrop
import com.hotsteel.aurapulse.ui.components.MiniPlayer
import com.hotsteel.aurapulse.ui.glass.LiquidGlassConfig
import com.hotsteel.aurapulse.ui.glass.LiquidGlassNavBar
import com.hotsteel.aurapulse.ui.glass.LiquidTabItem
import com.hotsteel.aurapulse.ui.glass.LocalLiquidGlass
import com.hotsteel.aurapulse.ui.glass.isLiquidGlassHardwareReady
import com.hotsteel.aurapulse.ui.screens.AboutScreen
import com.hotsteel.aurapulse.ui.screens.AccountScreen
import com.hotsteel.aurapulse.ui.screens.AlbumScreen
import com.hotsteel.aurapulse.ui.screens.AllTracksScreen
import com.hotsteel.aurapulse.ui.screens.ArtistScreen
import com.hotsteel.aurapulse.ui.screens.DiscoverScreen
import com.hotsteel.aurapulse.ui.screens.DownloadsScreen
import com.hotsteel.aurapulse.ui.screens.EqualizerScreen
import com.hotsteel.aurapulse.ui.screens.FavoritesScreen
import com.hotsteel.aurapulse.ui.screens.InsightsScreen
import com.hotsteel.aurapulse.ui.screens.LibraryScreen
import com.hotsteel.aurapulse.ui.screens.NowPlayingScreen
import com.hotsteel.aurapulse.ui.screens.OnboardingScreen
import com.hotsteel.aurapulse.ui.screens.PlaylistDetailScreen
import com.hotsteel.aurapulse.ui.screens.PlaylistsScreen
import com.hotsteel.aurapulse.ui.screens.SearchScreen
import com.hotsteel.aurapulse.ui.screens.SettingsScreen
import com.hotsteel.aurapulse.ui.theme.AuraTheme
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class Tab(val route: Route, val label: Int, val icon: ImageVector)

private val tabs = listOf(
  Tab(Route.Library, R.string.nav_library, Icons.Default.LibraryMusic),
  Tab(Route.Discover, R.string.nav_discover, Icons.Default.Explore),
  Tab(Route.Insights, R.string.nav_insights, Icons.Default.Insights),
  Tab(Route.Settings, R.string.nav_settings, Icons.Default.Settings),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuraRoot(
  vm: AuraViewModel,
  onChangeLanguage: (String) -> Unit,
  onChangeDarkTheme: (Boolean) -> Unit = {},
  initialRoute: Route = Route.Library,
  safeMode: Boolean = false,
) {
  val settings by vm.settings.collectAsStateWithLifecycle()
  val hasTrack by remember(vm) {
    vm.playback.map { it.track != null }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = false)
  val isPlaying by remember(vm) {
    vm.playback.map { it.playing }.distinctUntilChanged()
  }.collectAsStateWithLifecycle(initialValue = false)

  val resources = LocalContext.current.resources
  val snackbar = remember { SnackbarHostState() }
  val navigator = rememberNavigator(initialRoute)
  var playerOpen by rememberSaveable { mutableStateOf(false) }
  var onboarded by rememberSaveable { mutableStateOf(settings.onboardingDone || safeMode) }

  AuraTheme(settings = settings, systemDark = isSystemInDarkTheme(), safeMode = safeMode) {
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    LaunchedEffect(darkSurface) { onChangeDarkTheme(darkSurface) }
    LaunchedEffect(Unit) {
      vm.notices.collect { notice ->
        snackbar.showSnackbar(resources.getString(notice.resource, *notice.args.toTypedArray()))
      }
    }
    LaunchedEffect(Unit) {
      vm.openPlayerRequests.collect { playerOpen = true }
    }

    BackHandler(enabled = playerOpen) { playerOpen = false }
    BackHandler(enabled = !playerOpen && navigator.canPop) { navigator.pop() }

    val current = navigator.current
    val motion = MaterialTheme.motionScheme
    val playerVisible = remember { MutableTransitionState(false) }
    playerVisible.targetState = playerOpen

    val glassActive = !safeMode && settings.liquidGlass && isLiquidGlassHardwareReady()
    // Two strictly acyclic backdrop layers:
    // 1. ambientBackdrop captures ONLY the leaf AuraBackdrop glow layer; screens
    //    painted as its siblings refract it without ever referencing their own layer.
    // 2. chromeBackdrop captures the full background + scrolling screens; ONLY the
    //    floating bottom chrome (MiniPlayer + LiquidGlassNavBar) painted as its
    //    sibling above it refracts chromeBackdrop.
    val ambientBackdrop = rememberLayerBackdrop()
    val chromeBackdrop = rememberLayerBackdrop()

    val screenGlassConfig = remember(glassActive, settings.glassIntensity, ambientBackdrop) {
      LiquidGlassConfig(
        enabled = glassActive,
        intensity = settings.glassIntensity,
        backdrop = if (glassActive) ambientBackdrop else null,
      )
    }
    val chromeGlassConfig = remember(glassActive, settings.glassIntensity, chromeBackdrop) {
      LiquidGlassConfig(
        enabled = glassActive,
        intensity = settings.glassIntensity,
        backdrop = if (glassActive) chromeBackdrop else null,
      )
    }

    Box(
      Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
    ) {
      // Layer 1 + 2: Ambient glow + full-bleed scrollable route content, captured by chromeBackdrop.
      Box(
        Modifier
          .fillMaxSize()
          .drawWithContent {
            if (!(playerOpen && playerVisible.isIdle)) drawContent()
          }
          .then(if (glassActive) Modifier.layerBackdrop(chromeBackdrop) else Modifier),
      ) {
        // Pure leaf ambient background captured by ambientBackdrop.
        AuraBackdrop(
          modifier = Modifier
            .fillMaxSize()
            .then(if (glassActive) Modifier.layerBackdrop(ambientBackdrop) else Modifier),
          playing = isPlaying,
        )
        // Screens are siblings of AuraBackdrop, so they safely refract ambientBackdrop.
        CompositionLocalProvider(LocalLiquidGlass provides screenGlassConfig) {
          AnimatedContent(
            targetState = current,
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding(),
            transitionSpec = {
              if (targetState.isRoot && initialState.isRoot) {
                fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
              } else {
                (slideInHorizontally(motion.defaultSpatialSpec()) { it / 10 } + fadeIn(motion.fastEffectsSpec())) togetherWith
                  (slideOutHorizontally(motion.fastSpatialSpec()) { -it / 16 } + fadeOut(motion.fastEffectsSpec()))
              }
            },
            label = "route",
          ) { route ->
            AuraRouteHost(
              route = route,
              vm = vm,
              navigator = navigator,
              onChangeLanguage = onChangeLanguage,
            )
          }
        }
      }

      // Layer 3: Floating Liquid Glass bottom chrome — sibling of chromeBackdrop, refracting
      // both the ambient glow and all scrolling cards/artwork beneath it.
      CompositionLocalProvider(LocalLiquidGlass provides chromeGlassConfig) {
        Column(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding(),
        ) {
          SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
          )
          AnimatedVisibility(
            visible = hasTrack,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
          ) {
            MiniPlayer(
              vm = vm,
              onOpen = { playerOpen = true },
              modifier = Modifier.padding(bottom = if (current.isRoot) 2.dp else 8.dp),
            )
          }
          if (current.isRoot) {
            val tabItems = tabs.map { tab ->
              LiquidTabItem(label = stringResource(tab.label), icon = tab.icon)
            }
            val selectedIndex = tabs.indexOfFirst { it.route == current }.coerceAtLeast(0)
            LiquidGlassNavBar(
              items = tabItems,
              selectedIndex = selectedIndex,
              onSelect = { index -> navigator.selectTab(tabs[index].route) },
              hapticsEnabled = settings.haptics,
            )
          }
        }
      }

      // Full-screen immersive Liquid Glass Now Playing sheet (owns its own acyclic playerBackdrop).
      CompositionLocalProvider(LocalLiquidGlass provides screenGlassConfig) {
        AnimatedVisibility(
          visibleState = playerVisible,
          enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.fastEffectsSpec()),
          exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
        ) {
          NowPlayingScreen(
            vm = vm,
            onDismiss = { playerOpen = false },
            onOpenEqualizer = {
              playerOpen = false
              navigator.navigate(Route.Equalizer)
            },
            onOpenArtist = { name ->
              playerOpen = false
              navigator.navigate(Route.Artist(name))
            },
          )
        }

        AnimatedVisibility(
          visible = !onboarded,
          enter = fadeIn(motion.defaultEffectsSpec()),
          exit = fadeOut(motion.defaultEffectsSpec()),
        ) {
          OnboardingScreen(
            onDone = {
              vm.updateSettings { it.copy(onboardingDone = true) }
              onboarded = true
            },
          )
        }
      }
    }
  }
}

@Composable
private fun AuraRouteHost(
  route: Route,
  vm: AuraViewModel,
  navigator: Navigator,
  onChangeLanguage: (String) -> Unit,
) {
  when (route) {
    Route.Library -> LibraryScreen(
      vm = vm,
      onOpenSearch = { navigator.navigate(Route.Search) },
      onOpenAllTracks = { navigator.navigate(Route.AllTracks) },
      onOpenFavorites = { navigator.navigate(Route.Favorites) },
      onOpenPlaylists = { navigator.navigate(Route.Playlists) },
      onOpenPlaylist = { navigator.navigate(Route.Playlist(it)) },
      onOpenAlbum = { navigator.navigate(Route.Album(it)) },
      onOpenArtist = { navigator.navigate(Route.Artist(it)) },
      onOpenDownloads = { navigator.navigate(Route.Downloads) },
      onOpenDiscover = { navigator.selectTab(Route.Discover) },
    )
    Route.Discover -> DiscoverScreen(vm, onOpenDownloads = { navigator.navigate(Route.Downloads) })
    Route.Insights -> InsightsScreen(vm)
    Route.Settings -> SettingsScreen(
      vm = vm,
      onOpenAccount = { navigator.navigate(Route.Account) },
      onOpenEqualizer = { navigator.navigate(Route.Equalizer) },
      onOpenAbout = { navigator.navigate(Route.About) },
      onChangeLanguage = onChangeLanguage,
    )
    Route.Search -> SearchScreen(
      vm = vm,
      onBack = { navigator.pop() },
      onOpenAlbum = { navigator.navigate(Route.Album(it)) },
      onOpenArtist = { navigator.navigate(Route.Artist(it)) },
    )
    Route.AllTracks -> AllTracksScreen(vm, onBack = { navigator.pop() })
    Route.Favorites -> FavoritesScreen(vm, onBack = { navigator.pop() })
    Route.Playlists -> PlaylistsScreen(
      vm = vm,
      onBack = { navigator.pop() },
      onOpen = { navigator.navigate(Route.Playlist(it)) },
    )
    is Route.Playlist -> PlaylistDetailScreen(
      vm = vm,
      playlistId = route.id,
      onBack = { navigator.pop() },
      onOpenAlbum = { navigator.navigate(Route.Album(it)) },
      onOpenArtist = { navigator.navigate(Route.Artist(it)) },
    )
    is Route.Album -> AlbumScreen(
      vm = vm,
      key = route.key,
      onBack = { navigator.pop() },
      onOpenArtist = { navigator.navigate(Route.Artist(it)) },
    )
    is Route.Artist -> ArtistScreen(
      vm = vm,
      name = route.name,
      onBack = { navigator.pop() },
      onOpenAlbum = { navigator.navigate(Route.Album(it)) },
    )
    Route.Equalizer -> EqualizerScreen(vm) { navigator.pop() }
    Route.Account -> AccountScreen(vm) { navigator.pop() }
    Route.Downloads -> DownloadsScreen(vm) { navigator.pop() }
    Route.About -> AboutScreen { navigator.pop() }
  }
}
