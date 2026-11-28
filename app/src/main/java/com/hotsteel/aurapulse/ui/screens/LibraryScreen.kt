package com.hotsteel.aurapulse.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hotsteel.aurapulse.R
import com.hotsteel.aurapulse.core.fmt
import com.hotsteel.aurapulse.data.LibraryFilter
import com.hotsteel.aurapulse.data.TrackSort
import com.hotsteel.aurapulse.data.library.TrackEntity
import com.hotsteel.aurapulse.domain.catalog.LibraryCatalog
import com.hotsteel.aurapulse.ui.AuraViewModel
import com.hotsteel.aurapulse.ui.components.EmptyState
import com.hotsteel.aurapulse.ui.components.PageHeader
import com.hotsteel.aurapulse.ui.components.TrackRow
import com.hotsteel.aurapulse.ui.glass.LiquidGlassBar
import com.hotsteel.aurapulse.ui.glass.LiquidGlassIconButton
import com.hotsteel.aurapulse.ui.glass.LiquidGlassPill
import com.hotsteel.aurapulse.ui.screens.library.AlbumGridRow
import com.hotsteel.aurapulse.ui.screens.library.ArtistListRow
import com.hotsteel.aurapulse.ui.screens.library.ContinueListeningCard
import com.hotsteel.aurapulse.ui.screens.library.LibrarySegments
import com.hotsteel.aurapulse.ui.screens.library.LibraryTab
import com.hotsteel.aurapulse.ui.screens.library.PlaylistsSection
import com.hotsteel.aurapulse.ui.screens.library.QuickAccessBentoGrid
import com.hotsteel.aurapulse.ui.screens.library.RecentTracksSection
import com.hotsteel.aurapulse.ui.screens.library.SmartMixesSection
import com.hotsteel.aurapulse.ui.screens.library.StatChip
import com.hotsteel.aurapulse.ui.screens.library.filterLabel
import com.hotsteel.aurapulse.ui.screens.library.sortLabel

typealias AlbumGroup = com.hotsteel.aurapulse.domain.catalog.AlbumGroup
typealias ArtistGroup = com.hotsteel.aurapulse.domain.catalog.ArtistGroup

fun albumGroups(tracks: List<TrackEntity>): List<AlbumGroup> = LibraryCatalog.albumGroups(tracks)
fun artistGroups(tracks: List<TrackEntity>): List<ArtistGroup> = LibraryCatalog.artistGroups(tracks)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
  vm: AuraViewModel,
  onOpenSearch: () -> Unit,
  onOpenAllTracks: () -> Unit,
  onOpenFavorites: () -> Unit,
  onOpenPlaylists: () -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onOpenAlbum: (String) -> Unit,
  onOpenArtist: (String) -> Unit,
  onOpenDownloads: () -> Unit,
  onOpenDiscover: () -> Unit,
) {
  val tracks by vm.tracks.collectAsStateWithLifecycle()
  val playlists by vm.playlists.collectAsStateWithLifecycle()
  val playback by vm.playback.collectAsStateWithLifecycle()
  val favorites by vm.favorites.collectAsStateWithLifecycle()
  val history by vm.history.collectAsStateWithLifecycle()
  val stats by vm.stats.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val selection by vm.selection.collectAsStateWithLifecycle()
  val downloads by vm.downloads.collectAsStateWithLifecycle()

  var tab by remember { mutableStateOf(LibraryTab.Tracks) }
  var importMenu by remember { mutableStateOf(false) }
  var sortMenu by remember { mutableStateOf(false) }
  var filterMenu by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }

  val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
    vm.importUris(uris)
  }
  val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    uri?.let(vm::importTree)
  }

  val listState = rememberLazyListState()
  val selectionMode = selection.isNotEmpty()
  val unknownArtist = stringResource(R.string.unknown_artist)
  val singlesLabel = stringResource(R.string.singles_album)

  val visible = remember(tracks, settings.librarySort, favorites, stats, settings.libraryFilter) {
    vm.sortedTracks(tracks, settings.librarySort, favorites, stats, settings.libraryFilter)
  }
  val albums = remember(tracks, unknownArtist, singlesLabel) {
    LibraryCatalog.albumGroups(tracks, unknownArtist, singlesLabel)
  }
  val artists = remember(tracks, unknownArtist) {
    LibraryCatalog.artistGroups(tracks, unknownArtist)
  }
  val totalMs = remember(tracks) { tracks.sumOf { it.durationMs } }
  val recent = remember(tracks) { tracks.sortedByDescending { it.addedAt }.take(12) }
  val downloadedCount = remember(tracks) { tracks.count { it.downloadedPath != null } }
  val resumeTrack = remember(playback.track, history, tracks) {
    playback.track ?: history.firstOrNull()?.let { id -> tracks.firstOrNull { it.id == id } }
  }

  Scaffold(
    containerColor = Color.Transparent,
    topBar = {
      AnimatedVisibility(
        visible = selectionMode,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
      ) {
        LiquidGlassBar(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
          cornerRadius = 24.dp,
        ) {
          Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              stringResource(R.string.selected_count, selection.size),
              style = MaterialTheme.typography.titleSmall,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vm.selectAll(visible.map { it.id }) }) {
              Icon(Icons.Default.SelectAll, contentDescription = stringResource(R.string.select_all))
            }
            IconButton(onClick = { confirmDelete = true }) {
              Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
            }
            TextButton(onClick = { vm.clearSelection() }) { Text(stringResource(R.string.clear_selection)) }
          }
        }
      }
    },
  ) { padding ->
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        top = padding.calculateTopPadding() + 4.dp,
        bottom = padding.calculateBottomPadding() + 184.dp,
      ),
    ) {
      item("header") {
        PageHeader(
          eyebrow = stringResource(R.string.app_name),
          title = stringResource(R.string.nav_library),
          subtitle = stringResource(R.string.library_subtitle),
          trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              LiquidGlassIconButton(onClick = onOpenSearch, size = 44.dp) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_title))
              }
              Box {
                LiquidGlassIconButton(
                  onClick = { importMenu = true },
                  size = 44.dp,
                  tint = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                  contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  chromaticAberration = true,
                ) {
                  Icon(Icons.Default.Add, contentDescription = stringResource(R.string.library_import))
                }
                DropdownMenu(expanded = importMenu, onDismissRequest = { importMenu = false }) {
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_import_files)) },
                    leadingIcon = { Icon(Icons.Default.UploadFile, null) },
                    onClick = { importMenu = false; filePicker.launch(arrayOf("audio/*", "application/ogg")) },
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_import_folder)) },
                    leadingIcon = { Icon(Icons.Default.Folder, null) },
                    onClick = { importMenu = false; folderPicker.launch(null) },
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.library_import_url)) },
                    leadingIcon = { Icon(Icons.Default.Link, null) },
                    onClick = { importMenu = false; onOpenDiscover() },
                  )
                }
              }
            }
          },
        )
      }

      if (resumeTrack != null) {
        item("continue") {
          ContinueListeningCard(
            track = resumeTrack,
            playing = playback.playing && playback.track?.id == resumeTrack.id,
            onResume = {
              if (playback.track?.id == resumeTrack.id) vm.toggle()
              else vm.play(resumeTrack, visible.ifEmpty { listOf(resumeTrack) })
            },
          )
        }
      }

      item("bento") {
        QuickAccessBentoGrid(
          favoritesCount = favorites.size,
          playlistsCount = playlists.size,
          downloadsCount = downloadedCount,
          tracksCount = tracks.size,
          onOpenFavorites = onOpenFavorites,
          onOpenPlaylists = onOpenPlaylists,
          onOpenDownloads = onOpenDownloads,
          onOpenAllTracks = onOpenAllTracks,
        )
      }

      item("stats") {
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatChip(stringResource(R.string.library_tracks_count, tracks.size))
          StatChip(stringResource(R.string.library_albums_count, albums.size))
          StatChip(stringResource(R.string.library_hours, fmt.hours(totalMs)))
        }
      }

      if (tracks.isEmpty()) {
        item("empty") {
          EmptyState(
            title = stringResource(R.string.empty_library_title),
            body = stringResource(R.string.empty_library_body),
            action = {
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassPill(
                  onClick = { filePicker.launch(arrayOf("audio/*", "application/ogg")) },
                  selected = true,
                  contentPaddingHorizontal = 20.dp,
                  contentPaddingVertical = 12.dp,
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text(stringResource(R.string.empty_library_cta), style = MaterialTheme.typography.labelLarge)
                }
                LiquidGlassIconButton(onClick = { folderPicker.launch(null) }, size = 48.dp) {
                  Icon(Icons.Default.Folder, contentDescription = stringResource(R.string.library_import_folder))
                }
              }
            },
          )
        }
      } else {
        item("playlists") {
          PlaylistsSection(
            playlists = playlists,
            onOpenPlaylists = onOpenPlaylists,
            onOpenPlaylist = onOpenPlaylist,
          )
        }

        item("mixes") {
          SmartMixesSection(
            tracks = tracks,
            stats = stats,
            onPlayMix = { list -> vm.play(list.first(), list) },
            onOpenFavorites = onOpenFavorites,
          )
        }

        if (recent.isNotEmpty()) {
          item("recent") {
            RecentTracksSection(
              recent = recent,
              onPlay = vm::play,
              onOpenAllTracks = onOpenAllTracks,
            )
          }
        }

        item("tabs") {
          Spacer(Modifier.height(14.dp))
          LibrarySegments(tab) { tab = it }
          Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box {
              LiquidGlassPill(
                onClick = { sortMenu = true },
                contentPaddingHorizontal = 12.dp,
                contentPaddingVertical = 7.dp,
              ) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort), modifier = Modifier.size(16.dp))
                Text(sortLabel(settings.librarySort), style = MaterialTheme.typography.labelMedium)
              }
              DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                TrackSort.entries.forEach { sort ->
                  DropdownMenuItem(
                    text = { Text(sortLabel(sort)) },
                    onClick = { sortMenu = false; vm.updateSettings { s -> s.copy(librarySort = sort) } },
                  )
                }
              }
            }
            Box {
              LiquidGlassPill(
                onClick = { filterMenu = true },
                selected = settings.libraryFilter != LibraryFilter.ALL,
                contentPaddingHorizontal = 12.dp,
                contentPaddingVertical = 7.dp,
              ) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.filter_all), modifier = Modifier.size(16.dp))
                Text(filterLabel(settings.libraryFilter), style = MaterialTheme.typography.labelMedium)
              }
              DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                LibraryFilter.entries.forEach { filter ->
                  DropdownMenuItem(
                    text = { Text(filterLabel(filter)) },
                    onClick = { filterMenu = false; vm.updateSettings { s -> s.copy(libraryFilter = filter) } },
                  )
                }
              }
            }
            Spacer(Modifier.weight(1f))
            Text(
              when (tab) {
                LibraryTab.Albums -> stringResource(R.string.library_albums_count, albums.size)
                LibraryTab.Artists -> stringResource(R.string.section_artists) + " · " + artists.size
                LibraryTab.Tracks -> stringResource(R.string.library_tracks_count, visible.size)
              },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        when (tab) {
          LibraryTab.Albums -> {
            items(albums.chunked(2), key = { row -> "albumrow_" + row.first().key }) { row ->
              AlbumGridRow(row = row, onOpenAlbum = onOpenAlbum)
            }
          }
          LibraryTab.Artists -> {
            items(artists, key = { it.name }) { artist ->
              ArtistListRow(artist = artist, onOpenArtist = onOpenArtist)
            }
          }
          LibraryTab.Tracks -> {
            if (visible.isEmpty()) {
              item("nofilter") {
                EmptyState(
                  title = stringResource(R.string.search_no_results, filterLabel(settings.libraryFilter)),
                  body = stringResource(R.string.empty_library_body),
                )
              }
            }
            items(visible, key = { it.id }) { track ->
              TrackRow(
                track = track,
                vm = vm,
                playing = playback.track?.id == track.id,
                progress = downloads[track.id],
                selected = track.id in selection,
                selectionMode = selectionMode,
                onClick = {
                  if (selectionMode) vm.toggleSelection(track.id) else vm.play(track, visible)
                },
                onLongClick = { vm.startSelection(track.id) },
              )
            }
          }
        }
      }
    }
  }

  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text(stringResource(R.string.delete_tracks_title, selection.size)) },
      text = { Text(stringResource(R.string.delete_tracks_body)) },
      confirmButton = {
        TextButton(onClick = { confirmDelete = false; vm.deleteTracks(selection) }) { Text(stringResource(R.string.remove)) }
      },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
  }
}
