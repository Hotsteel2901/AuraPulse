package com.hotsteel.aurapulse.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.RenderGuard
import com.hotsteel.aurapulse.data.library.Source
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.theme.hueGradient
import kotlin.math.absoluteValue

/** Deterministic, scheme-aware gradient derived from the track id when no artwork exists. */
fun TrackEntity.artworkColors(): List<Color> {
  val seed = (id.hashCode().absoluteValue % 360).toFloat()
  val offset = when (source) {
    Source.RADIO -> 18f
    Source.PREVIEW -> 44f
    else -> 0f
  }
  return hueGradient(seed + offset)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Artwork(
  track: TrackEntity?,
  size: Dp,
  modifier: Modifier = Modifier,
  shape: Shape? = null,
  corner: Dp = size / 5f,
  contentScale: ContentScale = ContentScale.Crop,
  fillWidth: Boolean = false,
) {
  val surfaceShape = shape ?: RoundedCornerShape(corner)
  val colors = remember(track?.id, track?.source) { track?.artworkColors() ?: hueGradient(160f) }
  val brush = remember(colors) { Brush.linearGradient(colors) }
  val iconSize = if (fillWidth) 44.dp else size * 0.34f
  Box(
    modifier = modifier
      .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.size(size))
      .clip(surfaceShape)
      .background(brush),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      Icons.Default.MusicNote,
      contentDescription = null,
      tint = Color.White.copy(alpha = 0.55f),
      modifier = Modifier.size(iconSize),
    )
    val artwork = track?.artworkUri?.takeIf { it.isNotBlank() }
    if (artwork != null) {
      AsyncImage(
        model = artwork,
        contentDescription = null,
        contentScale = contentScale,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/** Small three-bar "now playing" indicator that pauses under RenderGuard calm mode. */
@Composable
fun PlayingBars(color: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) {
  val calm by RenderGuard.calm.collectAsState()
  val transition = rememberInfiniteTransition(label = "bars")
  val values = (0..2).map { index ->
    transition.animateFloat(
      initialValue = 0.35f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(380 + index * 90),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "bar$index",
    )
  }
  Canvas(modifier.size(width = 14.dp, height = 14.dp)) {
    val barWidth = size.width / 5f
    values.forEachIndexed { index, animated ->
      val height = size.height * (if (calm) 0.62f else animated.value)
      drawRoundRect(
        color = color,
        topLeft = Offset(index * barWidth * 2f, size.height - height),
        size = Size(barWidth, height),
        cornerRadius = CornerRadius(barWidth / 2f),
      )
    }
  }
}

@Composable
fun SourceBadge(track: TrackEntity) {
  val label = when (track.source) {
    Source.RADIO -> "RADIO"
    Source.PREVIEW -> "PREVIEW"
    Source.CUSTOM -> "API"
    Source.DIRECT -> "LINK"
    else -> null
  } ?: return
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
  ) {
    Text(
      label,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
  }
}

@Composable
fun TrackSubtitle(track: TrackEntity, modifier: Modifier = Modifier) {
  Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      track.artist.ifBlank { stringResource(R.string.unknown_artist) },
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f, fill = false),
    )
    SourceBadge(track)
    if (track.missing) {
      Text(
        stringResource(R.string.track_missing_badge),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}
