package com.hotsteel.aurapulse.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.SafeHaptics
import com.hotsteel.aurapulse.ui.AuraViewModel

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
  val scale = rememberPressScale(interaction, 0.98f)

  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
      .scale(scale)
      .clip(MaterialTheme.shapes.extraLarge)
      .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 3.dp,
    shape = MaterialTheme.shapes.extraLarge,
  ) {
    Column {
      Row(
        Modifier.padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Artwork(track, 44.dp, corner = 12.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
          Text(
            track.title.ifBlank { stringResource(R.string.untitled_track) },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            track.artist.ifBlank { stringResource(R.string.unknown_artist) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(onClick = { if (hapticsOn) SafeHaptics.tick(context); vm.toggle() }) {
          Icon(
            if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (state.playing) R.string.pause else R.string.play),
          )
        }
        IconButton(onClick = vm::next) {
          Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_track))
        }
      }
      val fraction = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
      WaveProgressBar(
        progress = fraction,
        modifier = Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 12.dp),
        barHeight = 4.dp,
        amplitude = if (state.playing) 2.dp else 0.dp,
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
      )
      Spacer(Modifier.height(6.dp))
    }
  }
}
