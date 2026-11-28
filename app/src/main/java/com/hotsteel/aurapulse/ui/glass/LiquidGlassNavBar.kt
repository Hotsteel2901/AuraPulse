package com.hotsteel.aurapulse.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hotsteel.aurapulse.core.SafeHaptics

data class LiquidTabItem(
  val label: String,
  val icon: ImageVector,
)

/**
 * Floating iOS-26 / Kyant0-inspired Liquid Glass bottom tab bar.
 *
 * Hovers cleanly above edge-to-edge scrolling content so the underlying artwork
 * and gradients refract through the capsule and the sliding active lens pill.
 */
@Composable
fun LiquidGlassNavBar(
  items: List<LiquidTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  hapticsEnabled: Boolean,
  modifier: Modifier = Modifier,
) {
  if (items.isEmpty()) return
  val context = LocalContext.current
  val scheme = MaterialTheme.colorScheme
  val isDark = scheme.surface.luminance() < 0.5f

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .height(66.dp)
      .liquidGlassSurface(
        shape = CircleShape,
        tint = if (isDark) scheme.surfaceContainerHigh.copy(alpha = 0.42f) else scheme.surface.copy(alpha = 0.58f),
        blurRadius = 18.dp,
        refractionHeight = 20.dp,
        refractionAmount = 26.dp,
        chromaticAberration = true,
        elevated = true,
      )
      .padding(5.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    val slotWidth = maxWidth / items.size
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val indicatorOffset by animateDpAsState(
      targetValue = slotWidth * safeIndex,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
      label = "liquidTabIndicator",
    )

    // Sliding refractive lens capsule marking the active destination.
    Box(
      modifier = Modifier
        .offset(x = indicatorOffset)
        .width(slotWidth)
        .fillMaxHeight()
        .clip(CircleShape)
        .background(
          if (isDark) scheme.primary.copy(alpha = 0.24f) else scheme.primaryContainer.copy(alpha = 0.85f),
        ),
    )

    Row(
      modifier = Modifier.fillMaxWidth().fillMaxHeight(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      items.forEachIndexed { index, item ->
        val selected = index == safeIndex
        val tint by animateColorAsState(
          targetValue = if (selected) {
            if (isDark) scheme.primary else scheme.onPrimaryContainer
          } else {
            scheme.onSurfaceVariant
          },
          label = "tabTint",
        )
        val interaction = remember { MutableInteractionSource() }
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
              interactionSource = interaction,
              indication = null,
              role = Role.Tab,
              onClick = {
                if (!selected && hapticsEnabled) SafeHaptics.tick(context)
                onSelect(index)
              },
            ),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
          Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
