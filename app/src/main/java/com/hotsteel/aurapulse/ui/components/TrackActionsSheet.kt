package com.hotsteel.aurapulse.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.data.library.Source
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.ui.AuraViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TrackActionsSheet(track: TrackEntity, vm: AuraViewModel, onDismiss: () -> Unit) {
  val favorites by vm.favorites.collectAsStateWithLifecycle()
  val playlists by vm.playlists.collectAsStateWithLifecycle()
  val downloads by vm.downloads.collectAsStateWithLifecycle()
  var pickingPlaylist by remember { mutableStateOf(false) }
  var confirmingDelete by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val shareChooserTitle = stringResource(R.string.share_track)

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
    Column(Modifier.padding(bottom = 24.dp)) {
      Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(track, 58.dp, corner = 16.dp)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
          Text(
            track.title.ifBlank { stringResource(R.string.untitled_track) },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            track.artist.ifBlank { stringResource(R.string.unknown_artist) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }
      ActionRow(
        icon = { Icon(if (track.id in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null) },
        title = stringResource(if (track.id in favorites) R.string.favorite_remove else R.string.favorite_add),
      ) { vm.toggleFavorite(track); onDismiss() }

      ActionRow(
        icon = { Icon(Icons.Default.SkipNext, null) },
        title = stringResource(R.string.play_next),
      ) { vm.enqueue(track, true); onDismiss() }

      ActionRow(
        icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null) },
        title = stringResource(R.string.add_to_queue),
      ) { vm.enqueue(track, false); onDismiss() }

      ActionRow(
        icon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null) },
        title = stringResource(R.string.add_to_playlist),
      ) { pickingPlaylist = true }

      if (track.source == Source.DIRECT || track.source == Source.CUSTOM || track.source == Source.PREVIEW || track.source == Source.RADIO) {
        val progress = downloads[track.id]
        when {
          progress != null -> ActionRow(
            icon = { Icon(Icons.Default.RemoveCircleOutline, null) },
            title = stringResource(R.string.cancel_download),
          ) { vm.cancelDownload(track.id); onDismiss() }
          track.downloadedPath != null -> ActionRow(
            icon = { Icon(Icons.Default.RemoveCircleOutline, null) },
            title = stringResource(R.string.remove_download),
          ) { vm.removeDownload(track); onDismiss() }
          else -> ActionRow(
            icon = { Icon(Icons.Default.CloudDownload, null) },
            title = stringResource(R.string.download_audio),
          ) { vm.download(track); onDismiss() }
        }
      }

      ActionRow(
        icon = { Icon(Icons.Default.ContentCopy, null) },
        title = stringResource(R.string.copy_info),
      ) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(
          ClipData.newPlainText("track", "${track.title} — ${track.artist}".trim(' ', '—')),
        )
        onDismiss()
      }

      ActionRow(
        icon = { Icon(Icons.Default.Share, null) },
        title = shareChooserTitle,
      ) {
        val text = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" — ")
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
          .putExtra(Intent.EXTRA_TEXT, text)
        runCatching { context.startActivity(Intent.createChooser(intent, shareChooserTitle)) }
        onDismiss()
      }

      if (track.uri.startsWith("http")) {
        ActionRow(
          icon = { Icon(Icons.Default.Info, null) },
          title = stringResource(R.string.open_link),
        ) {
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(track.uri))) }
          onDismiss()
        }
      }

      ActionRow(
        icon = { Icon(Icons.Default.DeleteOutline, null) },
        title = stringResource(R.string.remove_from_library),
        destructive = true,
      ) { confirmingDelete = true }
    }
  }

  if (pickingPlaylist) {
    AlertDialog(
      onDismissRequest = { pickingPlaylist = false },
      title = { Text(stringResource(R.string.add_to_playlist)) },
      text = {
        if (playlists.isEmpty()) {
          Text(stringResource(R.string.no_playlists_yet))
        } else {
          LazyColumn(Modifier.heightIn(max = 320.dp)) {
            items(playlists, key = { it.id }) { playlist ->
              Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                  .clickable { vm.addToPlaylist(playlist.id, track.id); pickingPlaylist = false; onDismiss() }
                  .padding(vertical = 14.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(playlist.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { pickingPlaylist = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }

  if (confirmingDelete) {
    AlertDialog(
      onDismissRequest = { confirmingDelete = false },
      title = { Text(stringResource(R.string.remove_track_title)) },
      text = { Text(stringResource(R.string.remove_track_body)) },
      confirmButton = {
        TextButton(onClick = { confirmingDelete = false; vm.removeTrack(track); onDismiss() }) {
          Text(stringResource(R.string.remove))
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.cancel)) }
      },
    )
  }
}

@Composable
private fun ActionRow(
  icon: @Composable () -> Unit,
  title: String,
  destructive: Boolean = false,
  onClick: () -> Unit,
) {
  Row(
    Modifier.fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 24.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
      CompositionLocalProvider(
        LocalContentColor provides if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
      ) { icon() }
    }
    Text(
      title,
      style = MaterialTheme.typography.bodyLarge,
      color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
  }
}
