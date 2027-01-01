package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeMixPage
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.YoutubeApiClient
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.MixParser
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.SongParser

class SongRepository {

    suspend fun getSongInfo(songId: String): YoutubeTrack {
        return SongParser.parseSongInfo(
            YoutubeApiClient.getPlayerInfo(songId)
        )
    }

    suspend fun getMix(
        auth: YoutubeAuth,
        videoId: String? = null,
        playlistId: String? = null,
    ): YoutubeMixPage {
        return MixParser.parseMixPage(
            YoutubeApiClient.getMix(
                auth = auth,
                videoId = videoId,
                playlistId = playlistId
            )
        )
    }

    suspend fun getMixContinuation(
        continuation: String,
        auth: YoutubeAuth
    ): YoutubeMixPage {
        return MixParser.parseMixPage(
            YoutubeApiClient.getMixContinuation(continuation, auth)
        )
    }

    suspend fun setLike(
        videoId: String,
        liked: Boolean,
        auth: YoutubeAuth
    ) {
        YoutubeApiClient.setLike(
            videoId = videoId,
            liked = liked,
            auth = auth
        )
    }
}
