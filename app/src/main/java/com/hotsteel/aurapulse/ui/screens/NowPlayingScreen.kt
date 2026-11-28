package com.hotsteel.aurapulse.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.RenderGuard
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.core.fmt
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.Artwork
import com.hotsteel.aurapulse.ui.components.MarqueeText
import com.hotsteel.aurapulse.ui.components.PlayingBars
import com.hotsteel.aurapulse.ui.components.SourceBadge
import com.hotsteel.aurapulse.ui.components.TrackActionsSheet
import com.hotsteel.aurapulse.ui.components.artworkColors
import com.hotsteel.aurapulse.ui.screens.player.AuraRing
import com.hotsteel.aurapulse.ui.screens.player.PanelChips
import com.hotsteel.aurapulse.ui.screens.player.PlayerPanel
import com.hotsteel.aurapulse.ui.screens.player.PlayerSheet
import com.hotsteel.aurapulse.ui.screens.player.TransportRow
import com.hotsteel.aurapulse.ui.screens.player.WavySeekBar
import com.hotsteel.aurapulse.ui.theme.hueGradient

/**
 * Full-screen player screen delegating controls to [PlayerControls] and
 * bottom-sheet panels (lyrics, queue, sound, sleep timer) to [PlayerPanels].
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

  var panel by remember { mutableStateOf(PlayerPanel.NONE) }
  var actions by remember { mutableStateOf(false) }

  val track = playback.track
  val palette = remember(track?.id) { track?.artworkColors() ?: hueGradient(210f) }
  val surfaceColor = MaterialTheme.colorScheme.surface

  Box(
    Modifier
      .fillMaxSize()
      .background(surfaceColor)
      .pointerInput(Unit) { detectTapGestures { } }
      .drawWithCache {
        val wash = Brush.verticalGradient(
          listOf(palette.first().copy(alpha = 0.34f), surfaceColor.copy(alpha = 0.94f), surfaceColor),
        )
        val glowCenter = Offset(size.width * 0.86f, size.height * 0.08f)
        val glowRadius = size.minDimension * 0.9f
        val glow = Brush.radialGradient(
          listOf(palette.last().copy(alpha = 0.26f), Color.Transparent),
          center = glowCenter,
          radius = glowRadius,
        )
        onDrawBehind {
          drawRect(wash)
          drawCircle(glow, radius = glowRadius, center = glowCenter)
        }
      },
  ) {
    Column(
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
    ) {
      PlayerTopBar(
        onDismiss = onDismiss,
        onMore = { actions = true },
        favorite = track != null && track.id in favorites,
        onFavorite = { track?.let(vm::toggleFavorite) },
      )

      if (track == null) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          Text(
            stringResource(R.string.player_connecting),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
          BoxWithConstraints(contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth - 24.dp, maxHeight - 16.dp).coerceAtLeast(120.dp)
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
              size = (side - 26.dp).coerceAtLeast(96.dp),
              modifier = breathingModifier(playback.playing),
              corner = 28.dp,
            )
          }
        }

        MarqueTitle(track, playing = playback.playing)
        Spacer(Modifier.height(4.dp))
        ArtistLine(track) { onOpenArtist(track.artist) }
        Spacer(Modifier.height(10.dp))

        WavySeekBar(
          positionMs = playback.positionMs,
          durationMs = playback.durationMs,
          canSeek = playback.canSeek,
          playing = playback.playing,
          onSeek = vm::seek,
        )
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(
            fmt.duration(playback.positionMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.weight(1f))
          Text(
            if (playback.durationMs > 0) fmt.duration(playback.durationMs) else stringResource(R.string.live_or_unknown),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        TransportRow(vm, playback.playing, playback.shuffle, playback.repeat, settings.haptics)
        Spacer(Modifier.height(10.dp))
        PanelChips(
          panel = panel,
          sleepActive = sleep.active,
          hasLyrics = lyrics != null,
          onPick = { chosen ->
            if (settings.haptics) SafeHaptics.tick(context)
            panel = if (panel == chosen) PlayerPanel.NONE else chosen
          },
        )
        Spacer(Modifier.height(18.dp))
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

@Composable
private fun breathingModifier(playing: Boolean): Modifier {
  val transition = rememberInfiniteTransition(label = "breath")
  val pulse = transition.animateFloat(
    initialValue = 0.988f,
    targetValue = 1f,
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
private fun PlayerTopBar(
  onDismiss: () -> Unit,
  onMore: () -> Unit,
  favorite: Boolean,
  onFavorite: () -> Unit,
) {
  Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onDismiss) {
      Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.minimize_player))
    }
    Text(
      stringResource(R.string.now_playing).uppercase(),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      letterSpacing = 2.2.sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.weight(1f),
    )
    IconButton(onClick = onFavorite) {
      Icon(
        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        contentDescription = stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
        tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconButton(onClick = onMore) {
      Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more_actions))
    }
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
      .padding(vertical = 6.dp),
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
