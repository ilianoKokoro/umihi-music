package ca.ilianokokoro.umihi.music.ui.screens.playlist.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ca.ilianokokoro.umihi.music.core.managers.PlayerManager
import ca.ilianokokoro.umihi.music.models.Playlist
import ca.ilianokokoro.umihi.music.ui.components.playlist.PlaylistInfo

@Composable
fun PlaylistHeader(
    modifier: Modifier = Modifier,
    isDownloading: Boolean,
    onDownloadPlaylist: () -> Unit,
    onDeleteDownloadPlaylist: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
    onPlayPlaylist: () -> Unit,
    onCancelDownload: () -> Unit,
    onUnhidePlaylist: () -> Unit,
    onHidePlaylist: () -> Unit,
    onShufflePlaylist: () -> Unit,
    onStartMix: () -> Unit = {},
    isLoading: Boolean = false,
    isFullyLoaded: Boolean = true,
    playlist: Playlist,
    optionsExtended: Boolean = false,
    onOptionsExtendedChange: (Boolean) -> Unit = {},
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 6.dp)
            .padding(bottom = 12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = modifier.padding(vertical = 8.dp, horizontal = 12.dp)) {
            PlaylistInfo(
                playlist = playlist,
                isDownloading = isDownloading,
                onDownloadPressed = onDownloadPlaylist,
                onDeleteDownloadPressed = onDeleteDownloadPlaylist,
                onDeletePressed = onDeletePlaylist,
                onRemoveFromLibraryPressed = onRemoveFromLibrary,
                onCancelDownload = onCancelDownload,
                onUnhidePlaylist = onUnhidePlaylist,
                onHidePlaylist = onHidePlaylist,
                onStartMix = {
                    PlayerManager.requestPlayerOpen()
                    onStartMix()
                },
                isLoading = isLoading,
                isFullyLoaded = isFullyLoaded,
                optionsExtended = optionsExtended,
                onOptionsExtendedChange = onOptionsExtendedChange,
            )
            ActionButtons(
                buttonEnabled = playlist.songs.isNotEmpty(),
                onPlayClicked = {
                    PlayerManager.requestPlayerOpen()
                    onPlayPlaylist()
                },
                onShuffleClicked = {
                    PlayerManager.requestPlayerOpen()
                    onShufflePlaylist()
                }
            )
        }
    }
}