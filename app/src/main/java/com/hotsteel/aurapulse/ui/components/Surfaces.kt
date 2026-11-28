package com.hotsteel.aurapulse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.data.library.PlaylistEntity
import com.hotsteel.aurapulse.ui.glass.LiquidGlassCard
import com.hotsteel.aurapulse.ui.theme.hueGradient

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  action: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        title,
        style = MaterialTheme.typography.titleLargeEmphasized,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (subtitle != null) {
        Text(
          subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    action?.invoke()
  }
}

@Composable
fun PageHeader(
  eyebrow: String,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(
          eyebrow.uppercase(),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.8.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          title,
          style = MaterialTheme.typography.displaySmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }
      trailing?.invoke()
    }
    Spacer(Modifier.height(6.dp))
    Text(
      subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/**
 * Glassmorphic bento surface card shared across Settings, Discover, Insights,
 * Equalizer, Account, Downloads, and About screens.
 */
@Composable
fun SurfaceCard(
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
  content: @Composable ColumnScope.() -> Unit,
) {
  LiquidGlassCard(
    modifier = modifier,
    cornerRadius = 26.dp,
    tint = color,
    padding = 18.dp,
    content = content,
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 48.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      Modifier.size(88.dp).clip(MaterialShapes.Cookie9Sided.toShape())
        .background(
          Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.tertiaryContainer),
          ),
        )
        .border(1.dp, Color.White.copy(alpha = 0.28f), MaterialShapes.Cookie9Sided.toShape()),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.Default.PlayArrow,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(40.dp),
      )
    }
    Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
    Text(
      body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth(),
      textAlign = TextAlign.Center,
    )
    action?.invoke()
  }
}

@Composable
fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
  Column(modifier) {
    Text(
      value,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
  }
}

@Composable
fun LabeledRow(
  title: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  trailing: @Composable (() -> Unit)? = null,
) {
  Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
      if (subtitle != null) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    trailing?.invoke()
  }
}

@Composable
fun MixCard(
  title: String,
  subtitle: String,
  colors: List<Color>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.955f)
  val shape = MaterialTheme.shapes.large
  Box(
    modifier.width(192.dp).height(126.dp)
      .scale(scale)
      .clip(shape)
      .background(Brush.linearGradient(colors))
      .border(
        1.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f))),
        shape,
      )
      .clickable(interactionSource = interaction, indication = null, onClick = onClick)
      .padding(16.dp),
  ) {
    Column(Modifier.align(Alignment.BottomStart)) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.82f))
    }
    Box(
      Modifier.align(Alignment.TopEnd).size(36.dp).clip(CircleShape)
        .background(Color.White.copy(alpha = 0.24f))
        .border(0.75.dp, Color.White.copy(alpha = 0.45f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
  }
}

@Composable
fun PlaylistCard(playlist: PlaylistEntity, trackCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = hueGradient(playlist.accent * 57f + 20f)
  val interaction = remember { MutableInteractionSource() }
  val scale = rememberPressScale(interaction, 0.96f)
  val shape = MaterialTheme.shapes.large
  Column(
    modifier.width(152.dp).scale(scale)
      .clickable(interactionSource = interaction, indication = null, onClick = onClick),
  ) {
    Box(
      Modifier.size(152.dp).clip(shape)
        .background(Brush.linearGradient(colors))
        .border(
          1.dp,
          Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f))),
          shape,
        ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        Icons.AutoMirrored.Filled.QueueMusic,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.92f),
        modifier = Modifier.size(46.dp),
      )
    }
    Spacer(Modifier.height(8.dp))
    Text(playlist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
      stringResource(R.string.library_tracks_count, trackCount),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
