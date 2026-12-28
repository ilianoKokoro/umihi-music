package ca.ilianokokoro.umihi.music.ui.screens.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.ui.components.SquareImage
import ca.ilianokokoro.umihi.music.ui.icons.download
import ca.ilianokokoro.umihi.music.ui.icons.download_done
import ca.ilianokokoro.umihi.music.ui.icons.downloading

private val CARD_WIDTH = 128.dp

@Composable
fun RecentSongsSection(
    songs: List<Song>,
    pendingDownloadIds: Set<String>,
    currentSongId: String?,
    onPlay: (Song) -> Unit,
    onDownload: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (songs.isEmpty()) {
        return
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.recently_played),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            items(items = songs, key = { it.youtubeId }) { song ->
                RecentSongCard(
                    song = song,
                    isCurrentSong = song.youtubeId == currentSongId,
                    isDownloading = song.youtubeId in pendingDownloadIds,
                    onClick = { onPlay(song) },
                    onDownload = { onDownload(song) },
                )
            }
        }
    }
}

@Composable
private fun RecentSongCard(
    song: Song,
    isCurrentSong: Boolean,
    isDownloading: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(CARD_WIDTH)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            SquareImage(
                uri = song.thumbnailPath ?: song.thumbnailHref,
                modifier = Modifier.matchParentSize()
            )

            FilledTonalIconButton(
                onClick = onDownload,
                enabled = !song.downloaded && !isDownloading,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(34.dp)
            ) {
                Icon(
                    imageVector = when {
                        song.downloaded -> download_done
                        isDownloading -> downloading
                        else -> download
                    },
                    contentDescription = stringResource(
                        if (song.downloaded) R.string.downloaded else R.string.download
                    ),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isCurrentSong) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp)
        )
        Text(
            text = song.artists,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 4.dp)
        )
    }
}
