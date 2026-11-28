package com.hotsteel.aurapulse.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.RenderGuard
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.core.fmt
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.playback.SleepState
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.Artwork
import com.hotsteel.aurapulse.ui.components.MarqueeText
import com.hotsteel.aurapulse.ui.components.PlayingBars
import com.hotsteel.aurapulse.ui.components.SourceBadge
import com.hotsteel.aurapulse.ui.components.TrackActionsSheet
import com.hotsteel.aurapulse.ui.components.artworkColors
import com.hotsteel.aurapulse.ui.glass.LiquidGlassIconButton
import com.hotsteel.aurapulse.ui.glass.LiquidGlassPill
import com.hotsteel.aurapulse.ui.glass.LocalLiquidGlass
import com.hotsteel.aurapulse.ui.glass.isLiquidGlassHardwareReady
import com.hotsteel.aurapulse.ui.screens.player.AuraRing
import com.hotsteel.aurapulse.ui.screens.player.InlineLyricsStage
import com.hotsteel.aurapulse.ui.screens.player.InlineQueueStage
import com.hotsteel.aurapulse.ui.screens.player.PlayerActionRow
import com.hotsteel.aurapulse.ui.screens.player.PlayerPanel
import com.hotsteel.aurapulse.ui.screens.player.PlayerSheet
import com.hotsteel.aurapulse.ui.screens.player.PlayerStageMode
import com.hotsteel.aurapulse.ui.screens.player.StageModeSwitcher
import com.hotsteel.aurapulse.ui.screens.player.TransportDock
import com.hotsteel.aurapulse.ui.screens.player.WavySeekBar
import com.hotsteel.aurapulse.ui.theme.hueGradient
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay

/**
 * Immersive Liquid Glass full-screen player.
 *
 * Features its own [rememberLayerBackdrop] over the dynamic ambient artwork
 * backdrop so all glass controls genuinely refract the album colors beneath,
 * inline Cover / Lyrics / Queue stage switching, swipe-down to dismiss,
 * swipe-left/right on artwork to skip tracks, and visual A-B loop indicators.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NowPlayingScreen(
  vm: AuraViewModel,
  onDismiss: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenArtist: (String) -> Unit,
) {
  val playback by vm.playback.collectAsStateWithLifecycle()
  val favorites by vm.favorites.collectAsStateWithLifecycle()
  val enhancements by vm.enhancements.collectAsStateWithLifecycle()
  val sleep by vm.sleep.collectAsStateWithLifecycle()
  val lyrics by vm.lyrics.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val context = LocalContext.current

  var stageMode by remember { mutableStateOf(PlayerStageMode.COVER) }
  var panel by remember { mutableStateOf(PlayerPanel.NONE) }
  var actions by remember { mutableStateOf(false) }

  val track = playback.track
  val palette = remember(track?.id) { track?.artworkColors() ?: hueGradient(210f) }
  val surfaceColor = MaterialTheme.colorScheme.surface

  val parentGlass = LocalLiquidGlass.current
  val glassActive = parentGlass.enabled && isLiquidGlassHardwareReady()
  val playerBackdrop = rememberLayerBackdrop()
  val playerGlass = remember(parentGlass, glassActive, playerBackdrop) {
    parentGlass.copy(backdrop = if (glassActive) playerBackdrop else null)
  }

  CompositionLocalProvider(LocalLiquidGlass provides playerGlass) {
    Box(
      Modifier
        .fillMaxSize()
        .background(surfaceColor)
        .pointerInput(Unit) { detectTapGestures { } },
    ) {
      // Ambient dynamic color backdrop captured by playerBackdrop for real Liquid Glass refraction.
      Box(
        Modifier
          .fillMaxSize()
          .then(if (glassActive) Modifier.layerBackdrop(playerBackdrop) else Modifier)
          .drawWithCache {
            val wash = Brush.verticalGradient(
              listOf(
                palette.first().copy(alpha = 0.56f),
                palette.getOrElse(1) { palette.first() }.copy(alpha = 0.28f),
                surfaceColor.copy(alpha = 0.94f),
                surfaceColor,
              ),
            )
            val glow1Center = Offset(size.width * 0.84f, size.height * 0.14f)
            val glow1Radius = size.minDimension * 0.92f
            val glow1 = Brush.radialGradient(
              listOf(palette.last().copy(alpha = 0.36f), Color.Transparent),
              center = glow1Center,
              radius = glow1Radius,
            )
            val glow2Center = Offset(size.width * 0.18f, size.height * 0.72f)
            val glow2Radius = size.minDimension * 0.80f
            val glow2 = Brush.radialGradient(
              listOf(palette.first().copy(alpha = 0.26f), Color.Transparent),
              center = glow2Center,
              radius = glow2Radius,
            )
            onDrawBehind {
              drawRect(wash)
              drawCircle(glow1, radius = glow1Radius, center = glow1Center)
              drawCircle(glow2, radius = glow2Radius, center = glow2Center)
            }
          },
      )

      Column(
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp),
      ) {
        // Top Liquid Glass Bar (swipe down here to dismiss).
        var verticalDrag by remember { mutableFloatStateOf(0f) }
        Row(
          Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp)
            .pointerInput(Unit) {
              detectVerticalDragGestures(
                onDragStart = { verticalDrag = 0f },
                onVerticalDrag = { _, delta -> verticalDrag += delta },
                onDragEnd = {
                  if (verticalDrag > 96f) onDismiss()
                  verticalDrag = 0f
                },
                onDragCancel = { verticalDrag = 0f },
              )
            },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          LiquidGlassIconButton(onClick = onDismiss, size = 44.dp) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.minimize_player))
          }
          StageModeSwitcher(
            mode = stageMode,
            hasLyrics = lyrics != null,
            onSelect = { next ->
              if (settings.haptics) SafeHaptics.tick(context)
              stageMode = next
            },
            modifier = Modifier.weight(1f),
          )
          LiquidGlassIconButton(onClick = { actions = true }, size = 44.dp) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_actions))
          }
        }

        AnimatedVisibility(visible = sleep.active) {
          SleepCountdownPill(
            sleep = sleep,
            onClick = { panel = PlayerPanel.TIMER },
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        if (track == null) {
          Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
              stringResource(R.string.player_connecting),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          // Central Interactive Stage: Cover / Inline Synced Lyrics / Inline Queue.
          AnimatedContent(
            targetState = stageMode,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "playerStage",
          ) { mode ->
            when (mode) {
              PlayerStageMode.COVER -> {
                var horizDrag by remember { mutableFloatStateOf(0f) }
                Box(
                  Modifier
                    .fillMaxSize()
                    .pointerInput(track.id, settings.haptics) {
                      detectHorizontalDragGestures(
                        onDragStart = { horizDrag = 0f },
                        onHorizontalDrag = { _, delta -> horizDrag += delta },
                        onDragEnd = {
                          if (horizDrag < -80f) {
                            if (settings.haptics) SafeHaptics.tick(context)
                            vm.next()
                          } else if (horizDrag > 80f) {
                            if (settings.haptics) SafeHaptics.tick(context)
                            vm.previous()
                          }
                          horizDrag = 0f
                        },
                        onDragCancel = { horizDrag = 0f },
                      )
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  BoxWithConstraints(contentAlignment = Alignment.Center) {
                    val side = minOf(maxWidth - 16.dp, maxHeight - 16.dp).coerceAtLeast(130.dp)
                    AuraRing(
                      size = side,
                      playing = playback.playing,
                      primary = palette[0],
                      secondary = palette.getOrElse(1) { palette[0] },
                      tertiary = palette.getOrElse(2) { palette[0] },
                      modifier = Modifier.align(Alignment.Center),
                    )
                    Artwork(
                      track = track,
                      size = (side - 26.dp).coerceAtLeast(100.dp),
                      modifier = breathingModifier(playback.playing),
                      corner = 32.dp,
                    )
                  }
                }
              }
              PlayerStageMode.LYRICS -> InlineLyricsStage(vm = vm, track = track)
              PlayerStageMode.QUEUE -> InlineQueueStage(vm = vm)
            }
          }

          Spacer(Modifier.height(6.dp))
          MarqueTitle(track, playing = playback.playing)
          Spacer(Modifier.height(2.dp))
          ArtistLine(track) { onOpenArtist(track.artist) }
          Spacer(Modifier.height(8.dp))

          WavySeekBar(
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            canSeek = playback.canSeek,
            playing = playback.playing,
            loopStartMs = enhancements.loopStartMs,
            loopEndMs = enhancements.loopEndMs,
            onSeek = vm::seek,
          )
          Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
              fmt.duration(playback.positionMs),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (enhancements.speed != 1f) {
              Text(
                "${fmt.speed(enhancements.speed)}×",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp),
              )
            }
            Text(
              if (playback.durationMs > 0) fmt.duration(playback.durationMs) else stringResource(R.string.live_or_unknown),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Spacer(Modifier.height(10.dp))
          TransportDock(
            vm = vm,
            playing = playback.playing,
            shuffle = playback.shuffle,
            repeat = playback.repeat,
            hapticsOn = settings.haptics,
          )
          Spacer(Modifier.height(12.dp))
          PlayerActionRow(
            favorite = track.id in favorites,
            sleepActive = sleep.active,
            soundModified = enhancements.speed != 1f || enhancements.pitch != 1f || enhancements.looping,
            onToggleFavorite = {
              if (settings.haptics) SafeHaptics.tick(context)
              vm.toggleFavorite(track)
            },
            onOpenSound = {
              if (settings.haptics) SafeHaptics.tick(context)
              panel = PlayerPanel.SOUND
            },
            onOpenEqualizer = {
              if (settings.haptics) SafeHaptics.tick(context)
              onOpenEqualizer()
            },
            onOpenTimer = {
              if (settings.haptics) SafeHaptics.tick(context)
              panel = PlayerPanel.TIMER
            },
          )
          Spacer(Modifier.height(14.dp))
        }
      }

      if (actions && track != null) {
        TrackActionsSheet(track, vm, onDismiss = { actions = false })
      }

      if (panel != PlayerPanel.NONE && track != null) {
        PlayerSheet(
          panel = panel,
          onSwitch = { panel = it },
          onClose = { panel = PlayerPanel.NONE },
          vm = vm,
          track = track,
          enhancements = enhancements,
          sleep = sleep,
          onOpenEqualizer = {
            panel = PlayerPanel.NONE
            onOpenEqualizer()
          },
        )
      }
    }
  }
}

@Composable
private fun SleepCountdownPill(sleep: SleepState, onClick: () -> Unit, modifier: Modifier = Modifier) {
  var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(sleep.endsAt) {
    while (sleep.endsAt != null) {
      now = System.currentTimeMillis()
      delay(1000)
    }
  }
  val remaining = sleep.remainingMs(now)
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    LiquidGlassPill(
      onClick = onClick,
      selected = true,
      contentPaddingHorizontal = 14.dp,
      contentPaddingVertical = 6.dp,
    ) {
      Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
      Text(
        when {
          sleep.fading -> stringResource(R.string.sleep_fading)
          sleep.atTrackEnd -> stringResource(R.string.sleep_active_end)
          remaining != null -> stringResource(R.string.sleep_active_time, fmt.duration(remaining))
          else -> stringResource(R.string.sleep_timer)
        },
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

@Composable
private fun breathingModifier(playing: Boolean): Modifier {
  val transition = rememberInfiniteTransition(label = "breath")
  val pulse = transition.animateFloat(
    initialValue = 0.985f,
    targetValue = 1.005f,
    animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "pulse",
  )
  val calm by RenderGuard.calm.collectAsState()
  return Modifier.graphicsLayer {
    val value = if (playing && !calm) pulse.value else 1f
    scaleX = value
    scaleY = value
  }
}

@Composable
private fun MarqueTitle(track: TrackEntity, playing: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.weight(1f, fill = false)) {
      MarqueeText(
        text = track.title.ifBlank { stringResource(R.string.untitled_track) },
        style = MaterialTheme.typography.headlineSmallEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    if (playing) PlayingBars()
    SourceBadge(track)
  }
}

@Composable
private fun ArtistLine(track: TrackEntity, onOpenArtist: () -> Unit) {
  val artist = track.artist.ifBlank { track.albumArtist }
  Row(
    Modifier
      .clip(CircleShape)
      .clickable(enabled = artist.isNotBlank(), onClick = onOpenArtist)
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      artist.ifBlank { stringResource(R.string.unknown_artist) },
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    if (track.album.isNotBlank()) {
      Text(
        "  ·  ${track.album}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
