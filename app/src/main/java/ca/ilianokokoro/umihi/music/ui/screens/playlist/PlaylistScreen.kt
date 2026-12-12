package ca.ilianokokoro.umihi.music.ui.screens.playlist

import android.app.Application
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.managers.PlayerManager
import ca.ilianokokoro.umihi.music.models.Playlist
import ca.ilianokokoro.umihi.music.models.PlaylistInfo
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.ui.components.BackButton
import ca.ilianokokoro.umihi.music.ui.components.ErrorMessage
import ca.ilianokokoro.umihi.music.ui.components.LoadingAnimation
import ca.ilianokokoro.umihi.music.ui.components.SearchBar
import ca.ilianokokoro.umihi.music.ui.components.bottomsheet.addtoplaylist.AddToPlaylistBottomSheet
import ca.ilianokokoro.umihi.music.ui.components.dialog.ConfirmDialog
import ca.ilianokokoro.umihi.music.ui.components.song.SongListItem
import ca.ilianokokoro.umihi.music.ui.icons.close
import ca.ilianokokoro.umihi.music.ui.icons.search
import ca.ilianokokoro.umihi.music.ui.navigation.viewmodels.SharedViewModel
import ca.ilianokokoro.umihi.music.ui.screens.playlist.components.PlaylistHeader


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistScreen(
    sharedViewModel: SharedViewModel,
    playlistInfo: PlaylistInfo,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    application: Application,
    playlistViewModel: PlaylistViewModel = viewModel(
        factory =
            PlaylistViewModel.Factory(
                playlistInfo = playlistInfo,
                sharedViewModel = sharedViewModel,
                application = application
            )
    )

) {
    val uiState = playlistViewModel.uiState.collectAsStateWithLifecycle().value
    val currentSongId = PlayerManager.currentSongId.collectAsStateWithLifecycle().value
    val isLoggedIn = uiState.isLoggedIn
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var songToRemove by remember { mutableStateOf<Song?>(null) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    LaunchedEffect(uiState.showingSearch) {
        if (uiState.showingSearch) {
            focusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Scaffold(topBar = {
            if (uiState.showingSearch) {
                TopAppBar(
                    modifier = modifier,
                    navigationIcon = {
                        BackButton(onBack = onBack)
                    },
                    actions = {
                        FilledIconButton(
                            onClick = playlistViewModel::hideSearch,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                        ) {
                            Icon(
                                imageVector = close,
                                contentDescription = stringResource(R.string.close)
                            )
                        }
                    },
                    title = {
                        SearchBar(
                            modifier = Modifier
                                .focusRequester(focusRequester),
                            value = uiState.searchQuery,
                            onValueChange = playlistViewModel::onSearchQueryChange,
                            onSearch = {
                                focusRequester.freeFocus()
                            },
                            focusManager = focusManager,
                            focusRequester = focusRequester,
                        )
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            playlistInfo.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        BackButton(onBack = onBack)
                    },
                    actions = {
                        FilledIconButton(
                            onClick = playlistViewModel::showSearch,
                            enabled = uiState.isFullyLoaded,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                        ) {
                            Icon(
                                imageVector = search,
                                contentDescription = stringResource(R.string.search)
                            )
                        }
                    }
                )
            }
        }) { paddingValues ->
            Column(
                modifier = modifier
                    .fillMaxSize()
            ) {

                if (uiState.screenState is ScreenState.Error) {
                    ErrorMessage(
                        ex = uiState.screenState.exception,
                        onRetry = playlistViewModel::getPlaylistInfo
                    )
                } else {
                    val playlistInfo: Playlist = when (uiState.screenState) {
                        is ScreenState.Loading -> {
                            Playlist(uiState.screenState.playlistInfo)
                        }

                        is ScreenState.Success -> {
                            uiState.screenState.playlist
                        }
                    }
                    val songs = playlistInfo.songs

                    val pullToRefreshState = rememberPullToRefreshState()

                    Box(
                        modifier = modifier
                            .fillMaxSize()
                    ) {
                        PullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            state = pullToRefreshState,
                            onRefresh = playlistViewModel::refreshPlaylistInfo,
                            indicator = {
                                PullToRefreshDefaults.LoadingIndicator(
                                    state = pullToRefreshState,
                                    isRefreshing = uiState.isRefreshing,
                                    Modifier.align(Alignment.TopCenter)
                                )
                            },
                            modifier = modifier
                                .fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING),
                            ) {
                                item { Spacer(modifier = Modifier.height(paddingValues.calculateTopPadding())) }

                                item {
                                    PlaylistHeader(
                                        isDownloading = uiState.isDownloading,
                                        onDownloadPlaylist = playlistViewModel::downloadPlaylist,
                                        onShufflePlaylist = playlistViewModel::shufflePlaylist,
                                        onPlayPlaylist = playlistViewModel::playPlaylist,
                                        onDeleteDownloadPlaylist = {
                                            playlistViewModel.deleteLocalPlaylist(
                                                context
                                            )
                                        },

                                        onDeletePlaylist = {
                                            playlistViewModel.deletePlaylist(
                                                onBack
                                            )
                                        },
                                        onRemoveFromLibrary = {
                                            playlistViewModel.removeFromLibrary(
                                                onBack
                                            )
                                        },
                                        onCancelDownload = playlistViewModel::cancelDownload,
                                        onUnhidePlaylist = playlistViewModel::unhidePlaylist,
                                        onHidePlaylist = { playlistViewModel.hidePlaylist(onBack) },
                                        onStartMix = {
                                            val playlistId = playlistInfo.info.id
                                            if (playlistId.isNotBlank()) {
                                                PlayerManager.playPlaylistMix(playlistId)
                                            } else if (playlistInfo.songs.isNotEmpty()) {
                                                PlayerManager.playMix(playlistInfo.songs.first())
                                            }
                                        },
                                        isLoading = uiState.screenState is ScreenState.Loading,
                                        isFullyLoaded = uiState.isFullyLoaded,
                                        playlist = playlistInfo,
                                        optionsExtended = uiState.optionsExtended,
                                        onOptionsExtendedChange = playlistViewModel::setOptionsExtended
                                    )
                                }

                                if (uiState.screenState !is ScreenState.Loading) {
                                    if (playlistInfo.songs.isNotEmpty()) {
                                        val filteredSongs = if (uiState.searchQuery.isBlank()) {
                                            songs
                                        } else {
                                            songs.filter { song ->
                                                song.title.contains(
                                                    uiState.searchQuery,
                                                    ignoreCase = true
                                                ) ||
                                                        song.artists.contains(
                                                            uiState.searchQuery,
                                                            ignoreCase = true
                                                        )
                                            }
                                        }

                                        if (uiState.searchQuery.isNotBlank() && filteredSongs.isEmpty()) {
                                            item {
                                                Text(
                                                    text = stringResource(R.string.no_results),
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(32.dp)
                                                )
                                            }
                                        }

                                        items(
                                            items = filteredSongs,
                                            key = { song ->
                                                song.entryKey
                                            }
                                        ) { song ->
                                            SongListItem(
                                                song,
                                                isCurrentSong = song.youtubeId == currentSongId,
                                                onPress = {
                                                    PlayerManager.requestPlayerOpen()
                                                    playlistViewModel.playPlaylist(song)
                                                },
                                                playNext = {
                                                    PlayerManager.addNext(song)
                                                },
                                                addToQueue = {
                                                    PlayerManager.addToQueue(song)
                                                },
                                                download = if (uiState.isFullyLoaded) {
                                                    { playlistViewModel.downloadSong(song) }
                                                } else {
                                                    null
                                                },
                                                deleteDownload = if (uiState.isFullyLoaded) {
                                                    { playlistViewModel.deleteSongDownload(song) }
                                                } else {
                                                    null
                                                },
                                                addToPlaylist = if (isLoggedIn) {
                                                    { addToPlaylistSong = song }
                                                } else {
                                                    null
                                                },
                                                removeFromPlaylist = if (isLoggedIn && playlistViewModel.isUserEditablePlaylist) {
                                                    { songToRemove = song }
                                                } else {
                                                    null
                                                },
                                                startMix = {
                                                    PlayerManager.requestPlayerOpen()
                                                    PlayerManager.playMix(song)
                                                }
                                            )
                                        }
                                    } else {
                                        item {

                                            Text(
                                                stringResource(R.string.empty_playlist),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(32.dp)
                                            )
                                        }
                                    }

                                    if (!uiState.isFullyLoaded) {
                                        item {
                                            LoadingMoreFooter(
                                                loadedCount = uiState.loadedSongsCount,
                                                totalCount = playlistInfo.info.songCount
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.screenState is ScreenState.Loading) {
                            val totalCount = playlistInfo.info.songCount
                            val targetFraction =
                                if (totalCount != null && totalCount > 0) {
                                    (uiState.loadedSongsCount.toFloat() / totalCount)
                                        .coerceIn(0f, 1f)
                                } else {
                                    null
                                }
                            val animatedFraction by animateFloatAsState(
                                targetValue = targetFraction ?: 0f,
                                animationSpec = tween(durationMillis = 600)
                            )
                            LoadingAnimation(
                                progress = targetFraction?.let { { animatedFraction } }
                            )
                        }
                    }
                }
            }
        }

    }

    addToPlaylistSong?.let { song ->
        AddToPlaylistBottomSheet(
            song = song,
            application = application,
            onClose = { addToPlaylistSong = null },
            onStateChanged = {
                playlistViewModel.refreshPlaylistInfo()
                sharedViewModel.requestPlaylistRefresh()
            },
        )
    }

    songToRemove?.let { song ->
        ConfirmDialog(
            title = stringResource(R.string.remove_from_playlist),
            text = stringResource(R.string.remove_song_from_playlist_confirm_text),
            onConfirm = {
                playlistViewModel.removeSongFromPlaylist(song)
                songToRemove = null
            },
            onDismiss = { songToRemove = null }
        )
    }

}

@Composable
private fun LoadingMoreFooter(
    loadedCount: Int,
    totalCount: Int?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularWavyProgressIndicator(modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = if (totalCount != null && totalCount > loadedCount) {
                stringResource(R.string.loading_songs_progress, loadedCount, totalCount)
            } else {
                stringResource(R.string.loading_songs)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
