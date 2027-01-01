package ca.ilianokokoro.umihi.music.data.datasources

import ca.ilianokokoro.umihi.music.core.YoutubeEngine
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeApiClient
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import ca.ilianokokoro.umihi.music.models.youtube.MixPage

class SongDataSource(
    private val youtubeEngine: YoutubeEngine = YoutubeEngine.default,
) {
    suspend fun getSongInfo(songId: String): Song {
        return YoutubeDataExtractor.extractSongInfo(
            YoutubeApiClient.getPlayerInfo(
                songId,
                //  fields = Constants.YoutubeApi.PlayerInfo.Fields.SONG_INFO
            )
        )
    }

    suspend fun getMix(
        settings: UmihiSettings,
        videoId: String? = null,
        playlistId: String? = null,
    ): MixPage {
        return YoutubeDataExtractor.extractMixPage(
            YoutubeApiClient.getMix(
                settings = settings,
                videoId = videoId,
                playlistId = playlistId
            )
        )
    }

    suspend fun getMixContinuation(
        continuation: String,
        settings: UmihiSettings
    ): MixPage {
        return YoutubeDataExtractor.extractMixPage(
            YoutubeApiClient.getMixContinuation(continuation, settings)
        )
    }

    suspend fun searchAutoComplete(query: String): List<String> {
        return youtubeEngine.searchAutocomplete(query)
    }

    suspend fun search(query: String): List<Song> {
        val tracks = youtubeEngine.search(query)
        return tracks.map { track ->
            Song(
                youtubeId = track.youtubeId,
                title = track.title,
                artists = track.artists,
                duration = track.duration,
                thumbnailHref = track.thumbnailUrl ?: "",
                isExplicit = track.isExplicit,
                isLiked = track.isLiked,
                isAvailable = track.isAvailable
            ).apply {
                setVideoId = track.setVideoId
            }
        }
    }
}
