package ca.ilianokokoro.umihi.music.ui.screens.playlist.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ca.ilianokokoro.umihi.music.core.helpers.UmihiHelper.formatPercent
import ca.ilianokokoro.umihi.music.models.Playlist

@Composable
fun DownloadInfo(
    modifier: Modifier = Modifier,
    playlist: Playlist,
) {
    if (playlist.songs.isEmpty()) {
        return
    }

    Column(modifier = modifier.padding(8.dp)) {
        val progress = playlist.downloadedCount.toFloat() / playlist.songs.size

        val animatedProgress by animateFloatAsState(
            targetValue = progress,
            animationSpec = tween(
                durationMillis = 500,
                easing = FastOutSlowInEasing
            ),
            label = "downloadProgress"
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LinearWavyProgressIndicator(
                modifier = Modifier.weight(1f),
                progress = { animatedProgress }
            )

            Text(
                text = animatedProgress.formatPercent(),
                maxLines = 1
            )
        }
    }
}