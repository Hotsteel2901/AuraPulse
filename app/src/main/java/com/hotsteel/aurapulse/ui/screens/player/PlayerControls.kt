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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.RenderGuard
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.WaveProgressBar
import com.hotsteel.aurapulse.ui.components.rememberPressScale
import com.hotsteel.aurapulse.ui.glass.LiquidGlassPill
import com.hotsteel.aurapulse.ui.glass.liquidGlassSurface
import kotlin.math.cos
import kotlin.math.sin

internal enum class PlayerStageMode { COVER, LYRICS, QUEUE }
internal enum class PlayerPanel { NONE, LYRICS, QUEUE, SOUND, TIMER }

/** Liquid Glass segmented pill switching between Cover, Inline Lyrics, and Inline Queue. */
@Composable
internal fun StageModeSwitcher(
  mode: PlayerStageMode,
  hasLyrics: Boolean,
  onSelect: (PlayerStageMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.surface.luminance() < 0.5f
  Row(
    modifier = modifier
      .height(42.dp)
      .liquidGlassSurface(
        shape = CircleShape,
        tint = if (isDark) scheme.surfaceContainerHigh.copy(alpha = 0.44f) else scheme.surface.copy(alpha = 0.60f),
        blurRadius = 14.dp,
        refractionHeight = 12.dp,
        refractionAmount = 18.dp,
        chromaticAberration = true,
        elevated = false,
      )
      .padding(4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    listOf(
      Triple(PlayerStageMode.COVER, R.string.player_stage_cover, false),
      Triple(PlayerStageMode.LYRICS, R.string.player_lyrics, hasLyrics),
      Triple(PlayerStageMode.QUEUE, R.string.player_queue, false),
    ).forEach { (target, labelRes, dot) ->
      val selected = mode == target
      val bg by animateColorAsState(
        targetValue = if (selected) scheme.primary.copy(alpha = 0.24f) else Color.Transparent,
        label = "stageBg",
      )
      val fg by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
        label = "stageFg",
      )
      Row(
        modifier = Modifier
          .weight(1f)
          .clip(CircleShape)
          .background(bg)
          .clickable { onSelect(target) }
          .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          stringResource(labelRes),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          color = fg,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (dot) {
          Box(Modifier.size(5.dp).clip(CircleShape).background(scheme.primary))
        }
      }
    }
  }
}

/** Rotating orbital glow ring behind the hero album artwork. */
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
    Brush.sweepGradient(colors.map { it.copy(alpha = 0.62f) } + colors.first().copy(alpha = 0.62f))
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
        color = colors[index].copy(alpha = 0.52f),
        startAngle = index * 120f,
        sweepAngle = 48f,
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
        color = colors[index].copy(alpha = 0.88f),
        radius = (2.8f - index * 0.4f).dp.toPx(),
        center = Offset(
          center.x + (cos(angle) * distance).toFloat(),
          center.y + (sin(angle) * distance).toFloat(),
        ),
      )
    }
  }
}

/** Scrubbable wave seek bar with optional visual A–B loop span highlight. */
@Composable
internal fun WavySeekBar(
  positionMs: Long,
  durationMs: Long,
  canSeek: Boolean,
  playing: Boolean,
  loopStartMs: Long?,
  loopEndMs: Long?,
  onSeek: (Long) -> Unit,
) {
  var dragFraction by remember { mutableStateOf<Float?>(null) }
  val liveFraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
  val fraction = dragFraction ?: liveFraction
  val loopHighlightColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.36f)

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
    if (durationMs > 0 && loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs) {
      Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val startX = (loopStartMs.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
        val endX = (loopEndMs.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
        drawRoundRect(
          color = loopHighlightColor,
          topLeft = Offset(startX, 2.dp.toPx()),
          size = Size((endX - startX).coerceAtLeast(4.dp.toPx()), size.height - 4.dp.toPx()),
          cornerRadius = CornerRadius(6.dp.toPx()),
        )
      }
    }
    WaveProgressBar(
      progress = fraction,
      modifier = Modifier.fillMaxWidth().height(30.dp),
      barHeight = 6.dp,
      amplitude = if (playing) 3.dp else 0.dp,
    )
  }
}

/** Floating Liquid Glass Transport Control Dock. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TransportDock(
  vm: AuraViewModel,
  playing: Boolean,
  shuffle: Boolean,
  repeat: Int,
  hapticsOn: Boolean,
) {
  val context = LocalContext.current
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.surface.luminance() < 0.5f

  Row(
    Modifier
      .fillMaxWidth()
      .liquidGlassSurface(
        shape = CircleShape,
        tint = if (isDark) scheme.surfaceContainerHigh.copy(alpha = 0.42f) else scheme.surface.copy(alpha = 0.62f),
        blurRadius = 18.dp,
        refractionHeight = 16.dp,
        refractionAmount = 24.dp,
        chromaticAberration = true,
        elevated = true,
      )
      .padding(horizontal = 12.dp, vertical = 10.dp),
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
        tint = if (shuffle) scheme.primary else scheme.onSurfaceVariant,
      )
    }
    IconButton(onClick = vm::previous, modifier = Modifier.size(50.dp)) {
      Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.previous_track), modifier = Modifier.size(30.dp))
    }
    PlayPauseOrb(vm, playing, hapticsOn)
    IconButton(onClick = vm::next, modifier = Modifier.size(50.dp)) {
      Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_track), modifier = Modifier.size(30.dp))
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
        tint = if (repeat == Player.REPEAT_MODE_OFF) scheme.onSurfaceVariant else scheme.primary,
      )
    }
  }
}

@Composable
private fun PlayPauseOrb(vm: AuraViewModel, playing: Boolean, hapticsOn: Boolean) {
  val context = LocalContext.current
  var lastToggle by remember { mutableLongStateOf(0L) }
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.91f)
  Box(
    modifier = Modifier
      .size(72.dp)
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .clip(CircleShape)
      .background(
        Brush.linearGradient(
          listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
        ),
      )
      .clickable(
        interactionSource = interaction,
        indication = ripple(bounded = true, radius = 36.dp),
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
      modifier = Modifier.size(36.dp),
    )
  }
}

/** Bottom row of tactile Liquid Glass utility pills in Now Playing. */
@Composable
internal fun PlayerActionRow(
  favorite: Boolean,
  sleepActive: Boolean,
  soundModified: Boolean,
  onToggleFavorite: () -> Unit,
  onOpenSound: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenTimer: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    LiquidGlassPill(
      onClick = onToggleFavorite,
      selected = favorite,
      modifier = Modifier.weight(1f),
      contentPaddingHorizontal = 8.dp,
      contentPaddingVertical = 10.dp,
    ) {
      Icon(
        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        contentDescription = stringResource(if (favorite) R.string.favorite_remove else R.string.favorite_add),
        modifier = Modifier.size(20.dp),
      )
    }
    LiquidGlassPill(
      onClick = onOpenSound,
      selected = soundModified,
      modifier = Modifier.weight(1f),
      contentPaddingHorizontal = 8.dp,
      contentPaddingVertical = 10.dp,
    ) {
      Icon(Icons.Default.GraphicEq, contentDescription = stringResource(R.string.player_sound), modifier = Modifier.size(20.dp))
    }
    LiquidGlassPill(
      onClick = onOpenEqualizer,
      selected = false,
      modifier = Modifier.weight(1f),
      contentPaddingHorizontal = 8.dp,
      contentPaddingVertical = 10.dp,
    ) {
      Icon(Icons.Default.Equalizer, contentDescription = stringResource(R.string.open_equalizer), modifier = Modifier.size(20.dp))
    }
    LiquidGlassPill(
      onClick = onOpenTimer,
      selected = sleepActive,
      modifier = Modifier.weight(1f),
      contentPaddingHorizontal = 8.dp,
      contentPaddingVertical = 10.dp,
    ) {
      Icon(Icons.Default.Timer, contentDescription = stringResource(R.string.player_timer), modifier = Modifier.size(20.dp))
    }
  }
}
