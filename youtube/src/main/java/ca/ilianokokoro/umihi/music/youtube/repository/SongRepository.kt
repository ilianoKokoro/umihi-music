package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeMixPage
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.postInnertube
import ca.ilianokokoro.umihi.music.youtube.network.postPlayer
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.MixParser
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.SongParser
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SongRepository {

    suspend fun getSongInfo(songId: String): YoutubeTrack {
        return SongParser.parseSongInfo(
            UmihiHttpClient.ktorClient.postPlayer(videoId = songId)
        )
    }

    suspend fun getMix(
        auth: YoutubeAuth,
        videoId: String? = null,
        playlistId: String? = null,
    ): YoutubeMixPage {
        require(videoId != null || playlistId != null) {
            "A videoId or a playlistId is required to start a mix"
        }

        val response = UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.NEXT,
            auth = auth,
        ) {
            put("enablePersistentPlaylistPanel", true)
            put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
            put("params", "wAEB")
            put("isAudioOnly", true)
            put("queueContextParams", "")

            if (videoId != null) {
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
            } else if (playlistId != null) {
                val sourceId = playlistId.removePrefix("VL")
                put(
                    "playlistId",
                    if (sourceId.startsWith("RDAMPL")) {
                        sourceId
                    } else {
                        "RDAMPL$sourceId"
                    }
                )
            }
        }.bodyAsText()

        return MixParser.parseMixPage(response)
    }

    suspend fun getMixContinuation(
        continuation: String,
        auth: YoutubeAuth
    ): YoutubeMixPage {
        val response = UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.NEXT,
            auth = auth,
        ) {
            put("continuation", continuation)
        }.bodyAsText()

        return MixParser.parseMixPage(response)
    }

    suspend fun setLike(
        videoId: String,
        liked: Boolean,
        auth: YoutubeAuth
    ) {
        val url = if (liked) {
            Urls.Innertube.Like.LIKE
        } else {
            Urls.Innertube.Like.UNLIKE
        }

        UmihiHttpClient.ktorClient.postInnertube(
            urlString = url,
            auth = auth,
        ) {
            put(
                "target",
                buildJsonObject {
                    put("videoId", videoId)
                }
            )
        }.bodyAsText()
    }
}
