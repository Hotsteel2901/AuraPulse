package com.hotsteel.aurapulse.ui.screens.player

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.RenderGuard
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.WaveProgressBar
import com.hotsteel.aurapulse.ui.components.rememberPressScale
import kotlin.math.cos
import kotlin.math.sin

internal enum class PlayerPanel { NONE, LYRICS, QUEUE, SOUND, TIMER }

/**
 * Rotating shape ring behind the artwork. The display list is static and
 * rotation is applied as a layer transform.
 */
@Composable
internal fun AuraRing(
  size: Dp,
  playing: Boolean,
  primary: Color,
  secondary: Color,
  tertiary: Color,
  modifier: Modifier = Modifier,
) {
  val colors = remember(primary, secondary, tertiary) { listOf(primary, secondary, tertiary) }
  val calm by RenderGuard.calm.collectAsState()
  val transition = rememberInfiniteTransition(label = "ring")
  val spin = transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(if (playing) 26_000 else 64_000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "spin",
  )
  val ringBrush = remember(colors) {
    Brush.sweepGradient(colors.map { it.copy(alpha = 0.55f) } + colors.first().copy(alpha = 0.55f))
  }
  Canvas(
    modifier
      .size(size)
      .graphicsLayer { rotationZ = if (playing && !calm) spin.value else 0f },
  ) {
    val radius = this.size.minDimension / 2f - 2.dp.toPx()
    drawCircle(
      brush = ringBrush,
      radius = radius,
      style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
    )
    val inner = radius - 9.dp.toPx()
    for (index in 0..2) {
      drawArc(
        color = colors[index].copy(alpha = 0.5f),
        startAngle = index * 120f,
        sweepAngle = 46f,
        useCenter = false,
        topLeft = Offset(center.x - inner, center.y - inner),
        size = Size(inner * 2, inner * 2),
        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
      )
    }
    repeat(3) { index ->
      val angle = Math.toRadians((index * 120).toDouble())
      val distance = radius - 22.dp.toPx()
      drawCircle(
        color = colors[index].copy(alpha = 0.85f),
        radius = (2.6f - index * 0.4f).dp.toPx(),
        center = Offset(
          center.x + (cos(angle) * distance).toFloat(),
          center.y + (sin(angle) * distance).toFloat(),
        ),
      )
    }
  }
}

@Composable
internal fun WavySeekBar(
  positionMs: Long,
  durationMs: Long,
  canSeek: Boolean,
  playing: Boolean,
  onSeek: (Long) -> Unit,
) {
  var dragFraction by remember { mutableStateOf<Float?>(null) }
  val liveFraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
  val fraction = dragFraction ?: liveFraction

  Box(
    Modifier
      .fillMaxWidth()
      .height(34.dp)
      .then(
        if (canSeek) {
          Modifier
            .pointerInput(durationMs) {
              detectTapGestures { offset ->
                if (durationMs > 0) onSeek((offset.x / size.width * durationMs).toLong())
              }
            }
            .pointerInput(durationMs) {
              detectHorizontalDragGestures(
                onDragStart = { offset ->
                  if (durationMs > 0) dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                },
                onHorizontalDrag = { change, _ ->
                  if (durationMs > 0) dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                },
                onDragEnd = {
                  dragFraction?.let { value -> if (durationMs > 0) onSeek((value * durationMs).toLong()) }
                  dragFraction = null
                },
                onDragCancel = { dragFraction = null },
              )
            }
        } else {
          Modifier
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    WaveProgressBar(
      progress = fraction,
      modifier = Modifier.fillMaxWidth().height(30.dp),
      barHeight = 6.dp,
      amplitude = if (playing) 3.dp else 0.dp,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TransportRow(
  vm: AuraViewModel,
  playing: Boolean,
  shuffle: Boolean,
  repeat: Int,
  hapticsOn: Boolean,
) {
  val context = LocalContext.current
  Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    IconButton(onClick = {
      if (hapticsOn) SafeHaptics.tick(context)
      vm.toggleShuffle()
    }) {
      Icon(
        Icons.Default.Shuffle,
        contentDescription = stringResource(R.string.shuffle),
        tint = if (shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    IconButton(onClick = vm::previous, modifier = Modifier.size(52.dp)) {
      Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.previous_track), modifier = Modifier.size(32.dp))
    }
    PlayPauseButton(vm, playing, hapticsOn)
    IconButton(onClick = vm::next, modifier = Modifier.size(52.dp)) {
      Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_track), modifier = Modifier.size(32.dp))
    }
    IconButton(onClick = {
      if (hapticsOn) SafeHaptics.tick(context)
      vm.cycleRepeat()
    }) {
      Icon(
        if (repeat == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
        contentDescription = when (repeat) {
          Player.REPEAT_MODE_ONE -> stringResource(R.string.repeat_one)
          Player.REPEAT_MODE_ALL -> stringResource(R.string.repeat_all)
          else -> stringResource(R.string.repeat_off)
        },
        tint = if (repeat == Player.REPEAT_MODE_OFF) {
          MaterialTheme.colorScheme.onSurfaceVariant
        } else {
          MaterialTheme.colorScheme.primary
        },
      )
    }
  }
}

@Composable
private fun PlayPauseButton(vm: AuraViewModel, playing: Boolean, hapticsOn: Boolean) {
  val context = LocalContext.current
  var lastToggle by remember { mutableLongStateOf(0L) }
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.92f)
  Box(
    modifier = Modifier
      .size(84.dp)
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.primary)
      .clickable(
        interactionSource = interaction,
        indication = ripple(bounded = true, radius = 42.dp),
        role = Role.Button,
        onClick = toggle@{
          val now = SystemClock.uptimeMillis()
          if (now - lastToggle < 350L) return@toggle
          lastToggle = now
          if (hapticsOn) SafeHaptics.press(context)
          vm.toggle()
        },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
      contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
      tint = MaterialTheme.colorScheme.onPrimary,
      modifier = Modifier.size(40.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PanelChips(
  panel: PlayerPanel,
  sleepActive: Boolean,
  hasLyrics: Boolean,
  onPick: (PlayerPanel) -> Unit,
) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    PanelChip(
      label = stringResource(R.string.player_lyrics),
      icon = Icons.Default.Subtitles,
      selected = panel == PlayerPanel.LYRICS,
      badge = hasLyrics,
      modifier = Modifier.weight(1f),
    ) { onPick(PlayerPanel.LYRICS) }
    PanelChip(
      label = stringResource(R.string.player_queue),
      icon = Icons.AutoMirrored.Filled.QueueMusic,
      selected = panel == PlayerPanel.QUEUE,
      modifier = Modifier.weight(1f),
    ) { onPick(PlayerPanel.QUEUE) }
    PanelChip(
      label = stringResource(R.string.player_sound),
      icon = Icons.Default.GraphicEq,
      selected = panel == PlayerPanel.SOUND,
      modifier = Modifier.weight(1f),
    ) { onPick(PlayerPanel.SOUND) }
    PanelChip(
      label = stringResource(R.string.player_timer),
      icon = Icons.Default.Timer,
      selected = panel == PlayerPanel.TIMER,
      badge = sleepActive,
      modifier = Modifier.weight(1f),
    ) { onPick(PlayerPanel.TIMER) }
  }
}

@Composable
private fun PanelChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  modifier: Modifier = Modifier,
  badge: Boolean = false,
  onClick: () -> Unit,
) {
  val container by animateColorAsState(
    targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "chip",
  )
  val content by animateColorAsState(
    targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "chipContent",
  )
  Column(
    modifier
      .clip(MaterialTheme.shapes.large)
      .background(container)
      .clickable(onClick = onClick)
      .padding(vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box {
      Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
      if (badge) {
        Box(
          Modifier
            .align(Alignment.TopEnd)
            .size(6.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        )
      }
    }
    Text(label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
  }
}
