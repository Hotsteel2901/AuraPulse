package com.hotsteel.aurapulse.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.glass.liquidGlassSurface
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Floating Liquid Glass Mini-Player capsule.
 *
 * Supports horizontal swipe-left (next track) and swipe-right (previous track)
 * with spring snap-back, plus real-time backdrop refraction via Kyant0 Backdrop.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
  vm: AuraViewModel,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by vm.playback.collectAsStateWithLifecycle()
  val track = state.track ?: return
  val context = LocalContext.current
  val settings by vm.settings.collectAsStateWithLifecycle()
  val hapticsOn = settings.haptics
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.97f)
  val swipeOffset = remember { Animatable(0f) }
  val scope = rememberCoroutineScope()
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.surface.luminance() < 0.5f

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .offset { IntOffset(swipeOffset.value.roundToInt(), 0) }
      .scale(scale)
      .liquidGlassSurface(
        shape = CircleShape,
        tint = if (isDark) scheme.surfaceContainerHigh.copy(alpha = 0.46f) else scheme.surface.copy(alpha = 0.62f),
        blurRadius = 18.dp,
        refractionHeight = 16.dp,
        refractionAmount = 24.dp,
        chromaticAberration = true,
        elevated = true,
      )
      .pointerInput(track.id, hapticsOn) {
        detectHorizontalDragGestures(
          onHorizontalDrag = { _, dragAmount ->
            scope.launch {
              swipeOffset.snapTo((swipeOffset.value + dragAmount * 0.65f).coerceIn(-120f, 120f))
            }
          },
          onDragEnd = {
            val offset = swipeOffset.value
            if (offset < -64f) {
              if (hapticsOn) SafeHaptics.tick(context)
              vm.next()
            } else if (offset > 64f) {
              if (hapticsOn) SafeHaptics.tick(context)
              vm.previous()
            }
            scope.launch { swipeOffset.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 500f)) }
          },
          onDragCancel = {
            scope.launch { swipeOffset.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 500f)) }
          },
        )
      }
      .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
  ) {
    Column(Modifier.fillMaxWidth()) {
      Row(
        Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Artwork(track, 44.dp, shape = CircleShape)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
          Text(
            track.title.ifBlank { stringResource(R.string.untitled_track) },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            track.artist.ifBlank { stringResource(R.string.unknown_artist) },
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(scheme.primary.copy(alpha = 0.16f))
            .clickable {
              if (hapticsOn) SafeHaptics.tick(context)
              vm.toggle()
            },
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (state.playing) R.string.pause else R.string.play),
            tint = scheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        IconButton(onClick = {
          if (hapticsOn) SafeHaptics.tick(context)
          vm.next()
        }) {
          Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_track))
        }
      }
      val fraction = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
      WaveProgressBar(
        progress = fraction,
        modifier = Modifier
          .fillMaxWidth()
          .height(6.dp)
          .padding(horizontal = 24.dp),
        barHeight = 2.5.dp,
        amplitude = if (state.playing) 1.5.dp else 0.dp,
        color = scheme.primary,
        trackColor = scheme.onSurface.copy(alpha = 0.12f),
        showThumb = false,
      )
    }
  }
}
