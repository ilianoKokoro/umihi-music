package ca.ilianokokoro.umihi.music.youtube.parsing.parsers

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.parsing.getBestThumbnailUrl
import ca.ilianokokoro.umihi.music.youtube.parsing.safeObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object SongParser {

    fun parseSongInfo(jsonString: String): YoutubeTrack {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val details = json["videoDetails"]?.safeObject()

        val videoId = details?.get("videoId")?.jsonPrimitive?.contentOrNull ?: ""
        val title = details?.get("title")?.jsonPrimitive?.contentOrNull ?: ""

        val artists = details?.get("author")?.jsonPrimitive?.contentOrNull ?: ""
        val lengthSeconds =
            details?.get("lengthSeconds")?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                ?: 0

        val isExplicit = json["microformat"]
            ?.safeObject()?.get("microformatDataRenderer")
            ?.safeObject()?.get("familySafe")
            ?.jsonPrimitive?.booleanOrNull
            ?.let { !it }
            ?: false

        return YoutubeTrack(
            youtubeId = videoId,
            title = title,
            artists = artists,
            duration = lengthSeconds.toTimeString(),
            thumbnailUrl = getBestThumbnailUrl(details?.get("thumbnail")),
            isExplicit = isExplicit
        )
    }

    private fun Int.toTimeString(): String {
        val hours = this / 3600
        val minutes = (this % 3600) / 60
        val seconds = this % 60
        val secondsPart = seconds.toString().padStart(2, '0')
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:$secondsPart"
        } else {
            "$minutes:$secondsPart"
        }
    }
}
