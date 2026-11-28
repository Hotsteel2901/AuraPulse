package com.hotsteel.aurapulse.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.data.LibraryFilter
import com.hotsteel.aurapulse.data.TrackSort
import com.hotsteel.aurapulse.data.library.PlayStat
import com.hotsteel.aurapulse.data.library.PlaylistEntity
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.domain.catalog.AlbumGroup
import com.hotsteel.aurapulse.domain.catalog.ArtistGroup
import com.hotsteel.aurapulse.domain.catalog.LibraryCatalog
import com.hotsteel.aurapulse.domain.catalog.SmartMixType
import com.hotsteel.aurapulse.ui.components.Artwork
import com.hotsteel.aurapulse.ui.components.MixCard
import com.hotsteel.aurapulse.ui.components.PlayingBars
import com.hotsteel.aurapulse.ui.components.PlaylistCard
import com.hotsteel.aurapulse.ui.components.SectionHeader
import com.hotsteel.aurapulse.ui.components.artworkColors
import com.hotsteel.aurapulse.ui.glass.LiquidGlassCard
import com.hotsteel.aurapulse.ui.glass.LiquidGlassPill
import com.hotsteel.aurapulse.ui.theme.hueGradient
import kotlin.math.absoluteValue

internal enum class LibraryTab { Albums, Artists, Tracks }

/** Hero Liquid Glass card to jump right back into the last played or active track. */
@Composable
internal fun ContinueListeningCard(
  track: TrackEntity,
  playing: Boolean,
  onResume: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = track.artworkColors().first()
  LiquidGlassCard(
    modifier = modifier.padding(horizontal = 20.dp, vertical = 6.dp),
    cornerRadius = 28.dp,
    tint = accent.copy(alpha = 0.22f),
    padding = 14.dp,
    onClick = onResume,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Artwork(track = track, size = 64.dp, corner = 18.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          stringResource(R.string.library_continue_listening).uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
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
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (playing) {
        PlayingBars()
      } else {
        Box(
          Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Default.PlayArrow,
            contentDescription = stringResource(R.string.library_resume_playback),
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }
  }
}

/** 2×2 Liquid Glass Bento Quick-Access grid for instant navigation to core collections. */
@Composable
internal fun QuickAccessBentoGrid(
  favoritesCount: Int,
  playlistsCount: Int,
  downloadsCount: Int,
  tracksCount: Int,
  onOpenFavorites: () -> Unit,
  onOpenPlaylists: () -> Unit,
  onOpenDownloads: () -> Unit,
  onOpenAllTracks: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      BentoTile(
        title = stringResource(R.string.quick_access_favorites),
        count = "$favoritesCount",
        icon = Icons.Default.Favorite,
        tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f),
        onClick = onOpenFavorites,
        modifier = Modifier.weight(1f),
      )
      BentoTile(
        title = stringResource(R.string.quick_access_playlists),
        count = "$playlistsCount",
        icon = Icons.AutoMirrored.Filled.QueueMusic,
        tint = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.36f),
        onClick = onOpenPlaylists,
        modifier = Modifier.weight(1f),
      )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      BentoTile(
        title = stringResource(R.string.quick_access_downloads),
        count = "$downloadsCount",
        icon = Icons.Default.CloudDownload,
        tint = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.36f),
        onClick = onOpenDownloads,
        modifier = Modifier.weight(1f),
      )
      BentoTile(
        title = stringResource(R.string.quick_access_all_tracks),
        count = "$tracksCount",
        icon = Icons.Default.LibraryMusic,
        tint = Color.Unspecified,
        onClick = onOpenAllTracks,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun BentoTile(
  title: String,
  count: String,
  icon: ImageVector,
  tint: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LiquidGlassCard(
    modifier = modifier,
    cornerRadius = 22.dp,
    tint = tint,
    padding = 14.dp,
    onClick = onClick,
  ) {
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
      }
      Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(count, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
internal fun StatChip(text: String) {
  LiquidGlassPill(
    onClick = {},
    contentPaddingHorizontal = 12.dp,
    contentPaddingVertical = 6.dp,
  ) {
    Text(
      text,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibrarySegments(selected: LibraryTab, onSelect: (LibraryTab) -> Unit) {
  val options = listOf(LibraryTab.Albums, LibraryTab.Artists, LibraryTab.Tracks)
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    options.forEach { option ->
      ToggleButton(
        checked = selected == option,
        onCheckedChange = { onSelect(option) },
        shapes = ToggleButtonDefaults.shapes(),
        modifier = Modifier.weight(1f).height(42.dp),
      ) {
        Text(
          when (option) {
            LibraryTab.Albums -> stringResource(R.string.section_albums)
            LibraryTab.Artists -> stringResource(R.string.section_artists)
            LibraryTab.Tracks -> stringResource(R.string.section_tracks)
          },
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun PlaylistsSection(
  playlists: List<PlaylistEntity>,
  onOpenPlaylists: () -> Unit,
  onOpenPlaylist: (String) -> Unit,
) {
  SectionHeader(
    stringResource(R.string.playlists_title),
    action = { TextButton(onClick = onOpenPlaylists) { Text(stringResource(R.string.see_all)) } },
  )
  if (playlists.isEmpty()) {
    Text(
      stringResource(R.string.no_playlists_yet),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.fillMaxWidth()
        .clickable(onClick = onOpenPlaylists)
        .padding(horizontal = 20.dp, vertical = 14.dp),
    )
  } else {
    LazyRow(
      contentPadding = PaddingValues(horizontal = 20.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(playlists.take(10), key = { it.id }) { playlist ->
        PlaylistCard(
          playlist = playlist,
          trackCount = playlist.trackIds().size,
          onClick = { onOpenPlaylist(playlist.id) },
        )
      }
    }
  }
}

@Composable
internal fun SmartMixesSection(
  tracks: List<TrackEntity>,
  stats: Map<String, PlayStat>,
  onPlayMix: (List<TrackEntity>) -> Unit,
  onOpenFavorites: () -> Unit,
) {
  SectionHeader(stringResource(R.string.section_mixes))
  val mixes = listOf(
    Triple(stringResource(R.string.mix_recent), stringResource(R.string.mix_recent_desc), hueGradient(142f)),
    Triple(stringResource(R.string.mix_heavy), stringResource(R.string.mix_heavy_desc), hueGradient(28f)),
    Triple(stringResource(R.string.mix_forgotten), stringResource(R.string.mix_forgotten_desc), hueGradient(196f)),
    Triple(stringResource(R.string.mix_long), stringResource(R.string.mix_long_desc), hueGradient(300f)),
    Triple(stringResource(R.string.mix_favorites), stringResource(R.string.mix_favorites_desc), hueGradient(330f)),
  )
  LazyRow(
    contentPadding = PaddingValues(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    items(mixes.size) { index ->
      val (title, subtitle, colors) = mixes[index]
      MixCard(title, subtitle, colors, onClick = {
        if (index == mixes.lastIndex) {
          onOpenFavorites()
        } else {
          val type = when (index) {
            0 -> SmartMixType.RECENT
            1 -> SmartMixType.HEAVY_ROTATION
            2 -> SmartMixType.FORGOTTEN
            else -> SmartMixType.LONG_FORM
          }
          val list = LibraryCatalog.buildSmartMix(type, tracks, stats)
          if (list.isNotEmpty()) onPlayMix(list)
        }
      })
    }
  }
}

@Composable
internal fun RecentTracksSection(
  recent: List<TrackEntity>,
  onPlay: (TrackEntity, List<TrackEntity>) -> Unit,
  onOpenAllTracks: () -> Unit,
) {
  SectionHeader(
    stringResource(R.string.section_recent),
    action = { TextButton(onClick = onOpenAllTracks) { Text(stringResource(R.string.see_all)) } },
  )
  LazyRow(
    contentPadding = PaddingValues(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    items(recent, key = { it.id }) { track ->
      Column(Modifier.width(134.dp).clickable { onPlay(track, recent) }) {
        Artwork(track, 134.dp, corner = 22.dp)
        Spacer(Modifier.height(8.dp))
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
    }
  }
}

@Composable
internal fun AlbumGridRow(row: List<AlbumGroup>, onOpenAlbum: (String) -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    row.forEach { album ->
      Column(Modifier.weight(1f).clickable { onOpenAlbum(album.key) }) {
        Box {
          Artwork(album.tracks.firstOrNull(), 158.dp, Modifier.fillMaxWidth().height(158.dp), corner = 22.dp, fillWidth = true)
          Box(
            Modifier.fillMaxWidth().height(158.dp).clip(MaterialTheme.shapes.large)
              .background(hueGradient((album.key.hashCode().absoluteValue % 360).toFloat()).first().copy(alpha = 0.16f)),
          )
        }
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          "${album.artist} · ${album.tracks.size}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (row.size == 1) Spacer(Modifier.weight(1f))
  }
}

@Composable
internal fun ArtistListRow(artist: ArtistGroup, onOpenArtist: (String) -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable { onOpenArtist(artist.name) }
      .padding(horizontal = 20.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
    Column(Modifier.weight(1f)) {
      Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(
        stringResource(R.string.library_tracks_count, artist.tracks.size) + " · " +
          stringResource(R.string.library_albums_count, artist.tracks.map { it.album }.distinct().size),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
  }
}

@Composable
internal fun sortLabel(sort: TrackSort): String = stringResource(
  when (sort) {
    TrackSort.ADDED -> R.string.sort_added
    TrackSort.TITLE -> R.string.sort_title
    TrackSort.ARTIST -> R.string.sort_artist
    TrackSort.DURATION -> R.string.sort_duration
    TrackSort.PLAYS -> R.string.sort_plays
  },
)

@Composable
internal fun filterLabel(filter: LibraryFilter): String = stringResource(
  when (filter) {
    LibraryFilter.ALL -> R.string.filter_all
    LibraryFilter.FAVORITES -> R.string.filter_favorites
    LibraryFilter.DOWNLOADED -> R.string.filter_downloaded
  },
)
