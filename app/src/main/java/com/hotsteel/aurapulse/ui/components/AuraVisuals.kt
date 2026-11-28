package com.hotsteel.aurapulse.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hotsteel.aurapulse.core.RenderGuard
import kotlin.math.cos

@Composable
fun rememberPressScale(interactionSource: MutableInteractionSource, pressedScale: Float = 0.955f): Float {
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) pressedScale else 1f,
    animationSpec = spring(dampingRatio = 0.55f, stiffness = 1200f),
    label = "press",
  )
  return scale
}

/** Marquee that only scrolls when the text actually overflows its container. */
@Composable
fun MarqueeText(
  text: String,
  style: TextStyle,
  color: Color = MaterialTheme.colorScheme.onSurface,
  modifier: Modifier = Modifier,
) {
  var containerWidth by remember { mutableIntStateOf(0) }
  var textWidth by remember { mutableIntStateOf(0) }
  val overflows = textWidth > containerWidth && containerWidth > 0
  val calm by RenderGuard.calm.collectAsState()
  val transition = rememberInfiniteTransition(label = "marquee")
  val progress = transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(if (overflows) 9000 else 2000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "marqueeProgress",
  )
  Box(modifier.onSizeChanged { containerWidth = it.width }) {
    Text(
      text = text,
      style = style,
      color = color,
      maxLines = 1,
      softWrap = false,
      onTextLayout = { layout -> textWidth = layout.size.width },
      modifier = Modifier.graphicsLayer {
        translationX = if (overflows && !calm) {
          -((textWidth - containerWidth + 32).coerceAtLeast(0) * progress.value)
        } else {
          0f
        }
      },
    )
  }
}

/** Static, display-list-cached generative aura backdrop. */
@Composable
fun AuraBackdrop(
  modifier: Modifier = Modifier,
  playing: Boolean,
  seed: Int = 0,
) {
  val primary = MaterialTheme.colorScheme.primary
  val tertiary = MaterialTheme.colorScheme.tertiary
  val secondary = MaterialTheme.colorScheme.secondary
  val base = (seed % 360) / 360f
  Box(
    modifier
      .fillMaxSize()
      .drawWithCache {
        val w = size.width
        val h = size.height
        val d = size.minDimension
        val c1 = Offset(w * (0.24f + 0.05f * cos(base * 6f)), h * 0.18f)
        val c2 = Offset(w * 0.82f, h * 0.30f)
        val c3 = Offset(w * 0.55f, h * 0.92f)
        val r1 = d * 0.70f
        val r2 = d * 0.58f
        val r3 = d * 0.64f
        val b1 = Brush.radialGradient(
          listOf(primary.copy(alpha = if (playing) 0.24f else 0.13f), Color.Transparent),
          center = c1,
          radius = r1,
        )
        val b2 = Brush.radialGradient(
          listOf(tertiary.copy(alpha = if (playing) 0.19f else 0.10f), Color.Transparent),
          center = c2,
          radius = r2,
        )
        val b3 = Brush.radialGradient(
          listOf(secondary.copy(alpha = if (playing) 0.16f else 0.09f), Color.Transparent),
          center = c3,
          radius = r3,
        )
        onDrawBehind {
          drawCircle(b1, radius = r1, center = c1)
          drawCircle(b2, radius = r2, center = c2)
          drawCircle(b3, radius = r3, center = c3)
        }
      },
  )
}

/** Static sine-wave progress bar that repaints only when [progress] changes. */
@Composable
fun WaveProgressBar(
  progress: Float,
  modifier: Modifier = Modifier,
  barHeight: Dp = 6.dp,
  amplitude: Dp = 2.5.dp,
  color: Color = MaterialTheme.colorScheme.primary,
  trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
  showThumb: Boolean = true,
) {
  Canvas(modifier) {
    val width = size.width
    if (width <= 0f) return@Canvas
    val cy = size.height / 2f
    val stroke = barHeight.toPx()
    val cap = stroke / 2f
    drawRoundRect(
      color = trackColor,
      topLeft = Offset(0f, cy - cap),
      size = Size(width, stroke),
      cornerRadius = CornerRadius(cap),
    )
    val value = progress.coerceIn(0f, 1f)
    if (value <= 0f) return@Canvas
    val filled = (width * value).coerceIn(stroke, width)
    val wave = amplitude.toPx()
    val wavelength = 26.dp.toPx()
    val path = Path()
    path.moveTo(0f, cy)
    var x = 0f
    var up = true
    while (x < filled) {
      val next = (x + wavelength / 2f).coerceAtMost(filled)
      path.quadraticTo((x + next) / 2f, if (up) cy - wave else cy + wave, next, cy)
      x = next
      up = !up
    }
    drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
    if (showThumb) {
      drawCircle(
        color = color,
        radius = stroke * 1.15f,
        center = Offset(filled.coerceIn(cap, (width - cap).coerceAtLeast(cap)), cy),
      )
    }
  }
}

/** Rounded outline used by sheets and floating cards to separate them from the backdrop. */
@Composable
fun outlineModifier(): Modifier = Modifier.border(
  width = 1.dp,
  color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
  shape = MaterialTheme.shapes.extraLarge,
)

/** Simple wave decoration for empty and onboarding surfaces. */
@Composable
fun WaveDecoration(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
  Canvas(modifier) {
    val path = Path()
    val mid = size.height / 2f
    path.moveTo(0f, mid)
    var x = 0f
    val step = size.width / 24f
    while (x < size.width) {
      path.quadraticTo(x + step / 2f, mid - size.height * 0.35f, x + step, mid)
      x += step
    }
    drawPath(path, color, style = Stroke(width = 3f))
  }
}
