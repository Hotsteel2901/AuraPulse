package com.hotsteel.aurapulse.ui.screens.player

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.fmt
import com.hotsteel.aurapulse.data.library.LyricLine
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.playback.EnhancementState
import com.hotsteel.aurapulse.playback.SleepState
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.Artwork
import com.hotsteel.aurapulse.ui.components.PlayingBars
import com.hotsteel.aurapulse.ui.glass.LiquidGlassCard
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Full-stage inline synced lyrics embedded directly in the Now Playing glass canvas. */
@Composable
internal fun InlineLyricsStage(vm: AuraViewModel, track: TrackEntity) {
  val bundle by vm.lyrics.collectAsStateWithLifecycle()
  val playback by vm.playback.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val listState = rememberLazyListState()
  var follow by remember { mutableStateOf(true) }

  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      vm.attachLyrics(track.id, uri)
    }
  }

  val lyrics = bundle?.takeIf { it.trackId == track.id }?.lyrics
  val offset = bundle?.takeIf { it.trackId == track.id }?.offsetMs ?: 0

  LiquidGlassCard(
    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
    cornerRadius = 28.dp,
    padding = 14.dp,
  ) {
    if (lyrics == null || lyrics.lines.isEmpty()) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(horizontal = 20.dp),
        ) {
          Text(stringResource(R.string.lyrics_empty), style = MaterialTheme.typography.titleMedium)
          Text(
            stringResource(R.string.lyrics_empty_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          FilledTonalButton(onClick = { picker.launch(arrayOf("text/*", "application/octet-stream", "*/*")) }) {
            Text(stringResource(R.string.lyrics_attach))
          }
        }
      }
      return@LiquidGlassCard
    }

    val index = if (lyrics.synced) lyrics.indexAt(playback.positionMs - offset) else -1
    LaunchedEffect(index, follow) {
      if (follow && index >= 0) {
        listState.animateScrollToItem(index.coerceAtLeast(0), scrollOffset = -120)
      }
    }

    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      TextButton(onClick = { vm.setLyricsOffset(track.id, offset - 500) }) { Text("−0.5s") }
      Text(
        stringResource(R.string.lyrics_offset_value, offset),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      TextButton(onClick = { vm.setLyricsOffset(track.id, offset + 500) }) { Text("+0.5s") }
      Spacer(Modifier.weight(1f))
      TextButton(onClick = { vm.detachLyrics(track.id) }) { Text(stringResource(R.string.lyrics_detach)) }
    }
    if (!lyrics.synced) {
      Text(
        stringResource(R.string.lyrics_unsynced),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(horizontal = 8.dp),
      )
    }
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      itemsIndexed(lyrics.lines) { lineIndex, line ->
        LyricRow(
          line = line,
          active = lineIndex == index,
          synced = lyrics.synced,
          onClick = { if (lyrics.synced) vm.seek((line.timeMs + offset).coerceAtLeast(0)) },
        )
      }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
      Text(stringResource(R.string.lyrics_follow), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
      Switch(checked = follow, onCheckedChange = { follow = it })
    }
  }
}

/** Full-stage inline interactive queue embedded directly in the Now Playing glass canvas. */
@Composable
internal fun InlineQueueStage(vm: AuraViewModel) {
  val queue by vm.queue.collectAsStateWithLifecycle()
  val playback by vm.playback.collectAsStateWithLifecycle()

  LiquidGlassCard(
    modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
    cornerRadius = 28.dp,
    padding = 12.dp,
  ) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        stringResource(R.string.queue_count, queue.size),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = vm::clearQueue) { Text(stringResource(R.string.queue_clear)) }
    }
    if (queue.isEmpty()) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          stringResource(R.string.queue_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      return@LiquidGlassCard
    }
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(vertical = 4.dp),
    ) {
      itemsIndexed(queue, key = { index, item -> "${item.id}_$index" }) { index, item ->
        val current = index == playback.index
        Row(
          Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (current) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
            .clickable { vm.seekToIndex(index) }
            .padding(start = 6.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            "${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(18.dp),
            textAlign = TextAlign.End,
          )
          Artwork(item, 38.dp, corner = 10.dp)
          Column(Modifier.weight(1f)) {
            Text(
              item.title.ifBlank { stringResource(R.string.untitled_track) },
              style = MaterialTheme.typography.bodyMedium,
              color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              item.artist.ifBlank { stringResource(R.string.unknown_artist) },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
          if (current && playback.playing) PlayingBars()
          IconButton(onClick = { vm.moveQueue(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.move_up), modifier = Modifier.size(16.dp))
          }
          IconButton(
            onClick = { vm.moveQueue(index, index + 1) },
            enabled = index < queue.lastIndex,
            modifier = Modifier.size(32.dp),
          ) {
            Icon(Icons.Default.ArrowDownward, contentDescription = stringResource(R.string.move_down), modifier = Modifier.size(16.dp))
          }
          IconButton(onClick = { vm.removeQueue(index) }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.remove_from_queue), modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun LyricRow(line: LyricLine, active: Boolean, synced: Boolean, onClick: () -> Unit) {
  val color by animateColorAsState(
    targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    label = "lyricColor",
  )
  val scale by animateFloatAsState(
    targetValue = if (active) 1.02f else 0.96f,
    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    label = "lyricScale",
  )
  Text(
    line.text.ifBlank { "♪" },
    style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
    color = color,
    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0.5f) }
      .clip(MaterialTheme.shapes.small)
      .clickable(enabled = synced, onClick = onClick)
      .padding(vertical = 7.dp, horizontal = 6.dp),
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerSheet(
  panel: PlayerPanel,
  onSwitch: (PlayerPanel) -> Unit,
  onClose: () -> Unit,
  vm: AuraViewModel,
  track: TrackEntity,
  enhancements: EnhancementState,
  sleep: SleepState,
  onOpenEqualizer: () -> Unit,
) {
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
    Column(Modifier.fillMaxWidth()) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          when (panel) {
            PlayerPanel.SOUND -> stringResource(R.string.sound_controls)
            else -> stringResource(R.string.sleep_timer)
          },
          style = MaterialTheme.typography.titleLargeEmphasized,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose) {
          Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
        }
      }
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          PlayerPanel.SOUND to R.string.player_sound,
          PlayerPanel.TIMER to R.string.player_timer,
        ).forEach { (target, label) ->
          Surface(
            color = if (panel == target) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (panel == target) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            shape = CircleShape,
            modifier = Modifier.weight(1f).clickable { onSwitch(target) },
          ) {
            Text(
              stringResource(label),
              style = MaterialTheme.typography.labelMedium,
              textAlign = TextAlign.Center,
              maxLines = 1,
              modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(8.dp))
      when (panel) {
        PlayerPanel.SOUND -> SoundPanel(vm, enhancements, onOpenEqualizer)
        PlayerPanel.TIMER -> TimerPanel(vm, sleep)
        else -> Unit
      }
      Spacer(Modifier.height(26.dp))
    }
  }
}

@Composable
private fun SoundPanel(vm: AuraViewModel, enhancements: EnhancementState, onOpenEqualizer: () -> Unit) {
  Column(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (!enhancements.available) {
      Text(
        stringResource(R.string.player_connecting),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    ValueSlider(
      label = stringResource(R.string.speed_value, fmt.speed(enhancements.speed)),
      value = enhancements.speed,
      range = 0.5f..2f,
      onChange = vm::setSpeed,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { preset ->
        Surface(
          color = if (abs(preset - enhancements.speed) < 0.01f) {
            MaterialTheme.colorScheme.secondaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          shape = CircleShape,
          modifier = Modifier.weight(1f).clickable { vm.setSpeed(preset) },
        ) {
          Text(
            "${fmt.speed(preset)}×",
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 7.dp),
          )
        }
      }
    }
    Spacer(Modifier.height(6.dp))
    ValueSlider(
      label = stringResource(R.string.pitch_value, fmt.speed(enhancements.pitch)),
      value = enhancements.pitch,
      range = 0.5f..2f,
      onChange = vm::setPitch,
    )
    ValueSlider(
      label = stringResource(R.string.volume_value, (enhancements.volume * 100).toInt()),
      value = enhancements.volume,
      range = 0f..1f,
      onChange = vm::setVolume,
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(stringResource(R.string.skip_silence), style = MaterialTheme.typography.bodyLarge)
        Text(
          stringResource(R.string.skip_silence_help),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = enhancements.skipSilence, onCheckedChange = vm::setSkipSilence)
    }
    Spacer(Modifier.height(10.dp))
    Text(
      if (enhancements.looping) {
        stringResource(R.string.loop_active, fmt.duration(enhancements.loopStartMs ?: 0), fmt.duration(enhancements.loopEndMs ?: 0))
      } else {
        "A–B"
      },
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalButton(onClick = vm::setLoopA, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.loop_set_a)) }
      FilledTonalButton(onClick = vm::setLoopB, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.loop_set_b)) }
      TextButton(onClick = vm::clearLoop, enabled = enhancements.looping) { Text(stringResource(R.string.loop_clear)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      IconButton(onClick = { vm.jumpBy(-10_000) }) { Icon(Icons.Default.Replay10, stringResource(R.string.jump_back_10)) }
      IconButton(onClick = { vm.jumpBy(30_000) }) { Icon(Icons.Default.Forward30, stringResource(R.string.jump_forward_30)) }
      Spacer(Modifier.weight(1f))
      TextButton(onClick = vm::resetSound) { Text(stringResource(R.string.reset_sound_controls)) }
    }
    FilledTonalButton(onClick = onOpenEqualizer, modifier = Modifier.fillMaxWidth()) {
      Icon(Icons.Default.Equalizer, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(stringResource(R.string.open_equalizer))
    }
  }
}

@Composable
private fun ValueSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
  Column(Modifier.fillMaxWidth()) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Slider(value = value, onValueChange = onChange, valueRange = range)
  }
}

@Composable
private fun TimerPanel(vm: AuraViewModel, sleep: SleepState) {
  var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(sleep.endsAt) {
    while (sleep.endsAt != null) {
      now = System.currentTimeMillis()
      delay(1000)
    }
  }
  val remaining = sleep.remainingMs(now)

  Column(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      stringResource(R.string.sleep_description),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    AnimatedVisibility(visible = sleep.active, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
      Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
          Spacer(Modifier.width(12.dp))
          Text(
            when {
              sleep.fading -> stringResource(R.string.sleep_fading)
              sleep.atTrackEnd -> stringResource(R.string.sleep_active_end)
              remaining != null -> stringResource(R.string.sleep_active_time, fmt.duration(remaining))
              else -> stringResource(R.string.sleep_timer)
            },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = vm::cancelSleep) { Text(stringResource(R.string.sleep_cancel)) }
        }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      listOf(15, 30, 45).forEach { minutes ->
        FilledTonalButton(onClick = { vm.startSleep(minutes) }, modifier = Modifier.weight(1f)) {
          Text(stringResource(R.string.minutes_short, minutes))
        }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      FilledTonalButton(onClick = { vm.startSleep(60) }, modifier = Modifier.weight(1f)) {
        Text(stringResource(R.string.minutes_short, 60))
      }
      FilledTonalButton(onClick = { vm.startSleep(90) }, modifier = Modifier.weight(1f)) {
        Text(stringResource(R.string.minutes_short, 90))
      }
    }
    FilledTonalButton(onClick = vm::sleepAtTrackEnd, modifier = Modifier.fillMaxWidth()) {
      Text(stringResource(R.string.sleep_end_track))
    }
  }
}
