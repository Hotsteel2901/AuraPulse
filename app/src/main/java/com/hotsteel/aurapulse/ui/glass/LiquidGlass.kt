package com.hotsteel.aurapulse.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hotsteel.aurapulse.ui.components.rememberPressScale
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow

/**
 * Liquid Glass environment provided to sibling layers painted ABOVE a
 * [com.kyant.backdrop.backdrops.LayerBackdrop].
 *
 * IMPORTANT: Never pass a [backdrop] to descendants of the node that owns its
 * `Modifier.layerBackdrop(backdrop)`, as drawing a GraphicsLayer while it is
 * actively recording causes a RenderNode recursion crash on Android.
 */
@Immutable
data class LiquidGlassConfig(
  val enabled: Boolean = true,
  val intensity: Float = 1f,
  val backdrop: Backdrop? = null,
)

val LocalLiquidGlass = staticCompositionLocalOf { LiquidGlassConfig(enabled = false) }

/** Robolectric lacks real GPU Skia RuntimeShader support; fall back cleanly in JVM UI tests. */
internal fun isLiquidGlassHardwareReady(): Boolean =
  Build.FINGERPRINT != "robolectric" && Build.HARDWARE != "robolectric"

/**
 * Applies Kyant0 AndroidLiquidGlass refraction, blur, vibrancy and specular
 * rim highlights when hardware + backdrop are active, degrading seamlessly to a
 * translucent frosted glass surface with a top-edge specular border on older
 * Android versions, Safe Mode, or JVM tests.
 */
fun Modifier.liquidGlassSurface(
  shape: Shape,
  tint: Color = Color.Unspecified,
  blurRadius: Dp = 14.dp,
  refractionHeight: Dp = 14.dp,
  refractionAmount: Dp = 22.dp,
  chromaticAberration: Boolean = false,
  depthEffect: Boolean = true,
  elevated: Boolean = true,
): Modifier = composed {
  val config = LocalLiquidGlass.current
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.surface.luminance() < 0.5f
  val k = config.intensity.coerceIn(0.5f, 1.5f)

  val surfaceTint = if (tint != Color.Unspecified) {
    tint
  } else if (isDark) {
    scheme.surfaceContainerHigh.copy(alpha = 0.44f)
  } else {
    scheme.surface.copy(alpha = 0.56f)
  }

  val specularBorder = remember(isDark, scheme.onSurface, scheme.primary) {
    Brush.verticalGradient(
      colors = if (isDark) {
        listOf(
          Color.White.copy(alpha = 0.24f),
          Color.White.copy(alpha = 0.06f),
          scheme.primary.copy(alpha = 0.14f),
        )
      } else {
        listOf(
          Color.White.copy(alpha = 0.85f),
          Color.White.copy(alpha = 0.25f),
          scheme.outlineVariant.copy(alpha = 0.22f),
        )
      },
    )
  }

  val backdrop = config.backdrop
  if (config.enabled && backdrop != null && isLiquidGlassHardwareReady()) {
    this
      .drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
          val minDim = size.minDimension
          if (minDim > 2f) {
            vibrancy()
            blur((blurRadius * k).toPx())
            val maxLens = (minDim * 0.42f).coerceAtLeast(1f)
            val safeHeight = (refractionHeight * k).toPx().coerceAtMost(maxLens)
            val safeAmount = (refractionAmount * k).toPx().coerceAtMost(maxLens * 1.4f)
            lens(
              refractionHeight = safeHeight,
              refractionAmount = safeAmount,
              depthEffect = depthEffect,
              chromaticAberration = chromaticAberration,
            )
          }
        },
        highlight = {
          Highlight.Default.copy(alpha = if (isDark) 0.52f else 0.78f)
        },
        shadow = if (elevated) {
          { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = if (isDark) 0.32f else 0.12f)) }
        } else {
          null
        },
        innerShadow = {
          InnerShadow(
            radius = 8.dp,
            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.35f),
          )
        },
        onDrawSurface = {
          drawRect(surfaceTint)
        },
      )
      .border(0.75.dp, specularBorder, shape)
  } else {
    val fallbackFill = if (tint != Color.Unspecified) {
      tint.copy(alpha = (tint.alpha + 0.28f).coerceAtMost(0.92f))
    } else if (isDark) {
      scheme.surfaceContainerHigh.copy(alpha = 0.84f)
    } else {
      scheme.surfaceContainerLowest.copy(alpha = 0.88f)
    }
    this
      .clip(shape)
      .background(fallbackFill)
      .border(0.75.dp, specularBorder, shape)
  }
}

/** Tactile refractive Liquid Glass card for bento widgets, stats, and settings groups. */
@Composable
fun LiquidGlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 26.dp,
  tint: Color = Color.Unspecified,
  padding: Dp = 18.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
  val interaction = remember { MutableInteractionSource() }
  val pressScale = if (onClick != null) rememberPressScale(interaction, 0.975f) else 1f

  Column(
    modifier = modifier
      .fillMaxWidth()
      .scale(pressScale)
      .liquidGlassSurface(
        shape = shape,
        tint = tint,
        blurRadius = 12.dp,
        refractionHeight = 10.dp,
        refractionAmount = 18.dp,
        elevated = false,
      )
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = onClick,
          )
        } else {
          Modifier
        },
      )
      .padding(padding),
    content = content,
  )
}

/** Capsule-shaped refractive Liquid Glass pill button or filter chip. */
@Composable
fun LiquidGlassPill(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  tint: Color = Color.Unspecified,
  contentPaddingHorizontal: Dp = 16.dp,
  contentPaddingVertical: Dp = 10.dp,
  content: @Composable RowScope.() -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.94f)
  val scheme = MaterialTheme.colorScheme
  val resolvedTint = when {
    tint != Color.Unspecified -> tint
    selected -> scheme.primaryContainer.copy(alpha = 0.72f)
    else -> Color.Unspecified
  }
  val contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface

  Row(
    modifier = modifier
      .scale(scale)
      .liquidGlassSurface(
        shape = CircleShape,
        tint = resolvedTint,
        blurRadius = 10.dp,
        refractionHeight = 12.dp,
        refractionAmount = 20.dp,
        chromaticAberration = selected,
        elevated = selected,
      )
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = contentPaddingHorizontal, vertical = contentPaddingVertical),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
  ) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
      content()
    }
  }
}

/** Circular refractive Liquid Glass icon button for headers and player controls. */
@Composable
fun LiquidGlassIconButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 46.dp,
  tint: Color = Color.Unspecified,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  chromaticAberration: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.90f)

  Box(
    modifier = modifier
      .size(size)
      .scale(scale)
      .liquidGlassSurface(
        shape = CircleShape,
        tint = tint,
        blurRadius = 10.dp,
        refractionHeight = 12.dp,
        refractionAmount = 22.dp,
        chromaticAberration = chromaticAberration,
        elevated = true,
      )
      .clickable(
        interactionSource = interaction,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
      content()
    }
  }
}

/** Rounded floating glass container used for dialogs, sheets, and selection bars. */
@Composable
fun LiquidGlassBar(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 28.dp,
  tint: Color = Color.Unspecified,
  content: @Composable BoxScope.() -> Unit,
) {
  val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
  Box(
    modifier = modifier.liquidGlassSurface(
      shape = shape,
      tint = tint,
      blurRadius = 16.dp,
      refractionHeight = 14.dp,
      refractionAmount = 24.dp,
      chromaticAberration = true,
      elevated = true,
    ),
    content = content,
  )
}
