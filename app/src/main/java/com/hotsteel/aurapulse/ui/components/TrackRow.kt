package com.hotsteel.aurapulse.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.fmt
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.DownloadProgress

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
  track: TrackEntity,
  vm: AuraViewModel,
  playing: Boolean,
  modifier: Modifier = Modifier,
  showArtwork: Boolean = true,
  progress: DownloadProgress? = null,
  selected: Boolean = false,
  selectionMode: Boolean = false,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val container by animateColorAsState(
    targetValue = when {
      selected -> MaterialTheme.colorScheme.secondaryContainer
      playing -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
      else -> Color.Transparent
    },
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "rowContainer",
  )
  Row(
    modifier.fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .background(container)
      .combinedClickable(
        onClick = onClick,
        onLongClick = onLongClick,
      )
      .padding(horizontal = 8.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (showArtwork) {
      Box(contentAlignment = Alignment.Center) {
        Artwork(track, 54.dp, Modifier.padding(1.dp), corner = 14.dp)
        if (playing) {
          Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
              .background(Color.Black.copy(alpha = 0.42f)),
            contentAlignment = Alignment.Center,
          ) { PlayingBars(Color.White) }
        }
      }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        track.title.ifBlank { stringResource(R.string.untitled_track) },
        style = MaterialTheme.typography.titleSmall,
        color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        fontWeight = if (playing) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          track.artist.ifBlank { stringResource(R.string.unknown_artist) },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (track.missing) {
          Text(
            "· ${stringResource(R.string.track_missing_badge)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
          )
        } else if (progress != null) {
          val percent = progress.total?.takeIf { it > 0 }?.let { (progress.bytes * 100 / it).toInt() }
          Text(
            if (percent != null) "· $percent%" else "· ${fmt.bytes(progress.bytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
    if (track.durationMs > 0 && progress == null) {
      Text(
        fmt.duration(track.durationMs),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (trailing != null) {
      trailing()
    } else if (!selectionMode) {
      var open by remember(track.id) { mutableStateOf(false) }
      IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
        Icon(
          Icons.Default.MoreVert,
          contentDescription = stringResource(R.string.more_actions),
          modifier = Modifier.size(20.dp),
        )
      }
      if (open) {
        TrackActionsSheet(track, vm, onDismiss = { open = false })
      }
    }
  }
}
