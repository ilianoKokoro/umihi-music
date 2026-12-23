package ca.ilianokokoro.umihi.music.audio

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.ResolvingDataSource
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.data.repositories.ExtractorRepository
import ca.ilianokokoro.umihi.music.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File

class YoutubeDataSourceFactory(
    private val application: Application,
    private val cacheDataSourceFactory: DataSource.Factory
) : DataSource.Factory {
    private val extractorRepository = ExtractorRepository()

    @OptIn(UnstableApi::class)
    override fun createDataSource(): DataSource {
        return ResolvingDataSource(cacheDataSourceFactory.createDataSource()) { dataSpec ->
            dataSpec.withUri(resolveUri(dataSpec.uri))
        }
    }

    private fun resolveUri(uri: Uri): Uri {
        if (!uri.toString()
                .startsWith(Constants.YoutubeApi.YOUTUBE_URL_PREFIX) && uri.scheme != null
        ) {
            return uri
        }

        val streamUri = runBlocking(Dispatchers.IO) {
            extractorRepository.getSongPlayerUrl(
                context = application,
                song = Song.createFromYoutubeUrl(uri.toString()),
                allowLocal = true
            )
        }

        return if (streamUri.startsWith("/")) {
            Uri.fromFile(File(streamUri))
        } else {
            streamUri.toUri()
        }
    }
}