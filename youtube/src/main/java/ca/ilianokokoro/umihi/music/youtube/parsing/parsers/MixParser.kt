package ca.ilianokokoro.umihi.music.youtube.parsing.parsers

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeMixPage
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.parsing.getBestThumbnailUrl
import ca.ilianokokoro.umihi.music.youtube.parsing.safeArray
import ca.ilianokokoro.umihi.music.youtube.parsing.safeObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

object MixParser {

    fun parseMixPage(jsonString: String): YoutubeMixPage {
        val root = Json.parseToJsonElement(jsonString).safeObject() ?: return YoutubeMixPage()
        val panel = findMixPanel(root) ?: return YoutubeMixPage()

        return YoutubeMixPage(
            songs = parseMixPanelContents(panel["contents"]?.safeArray()),
            continuation = extractNextMixContinuation(panel)
        )
    }

    private fun findMixPanel(root: JsonObject): JsonObject? {
        val continuationPanel = root["continuationContents"]?.safeObject()
            ?.get("playlistPanelContinuation")?.safeObject()

        if (continuationPanel != null) {
            return continuationPanel
        }

        return root["contents"]?.safeObject()
            ?.get("singleColumnMusicWatchNextResultsRenderer")?.safeObject()
            ?.get("tabbedRenderer")?.safeObject()
            ?.get("watchNextTabbedResultsRenderer")?.safeObject()
            ?.get("tabs")?.safeArray()
            ?.firstNotNullOfOrNull { tab ->
                tab.safeObject()?.get("tabRenderer")?.safeObject()
                    ?.get("content")?.safeObject()
                    ?.get("musicQueueRenderer")?.safeObject()
                    ?.get("content")?.safeObject()
                    ?.get("playlistPanelRenderer")?.safeObject()
            }
    }

    private fun parseMixPanelContents(contents: JsonArray?): List<YoutubeTrack> {
        if (contents == null) {
            return emptyList()
        }

        return contents.mapNotNull { item ->
            val itemObject = item.safeObject() ?: return@mapNotNull null
            val renderer = itemObject["playlistPanelVideoRenderer"]?.safeObject()
                ?: itemObject["playlistPanelVideoWrapperRenderer"]
                    ?.safeObject()
                    ?.get("primaryRenderer")
                    ?.safeObject()
                    ?.get("playlistPanelVideoRenderer")
                    ?.safeObject()
                ?: return@mapNotNull null

            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val title = renderer["title"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.mapNotNull { run ->
                    run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
                }
                ?.joinToString("")
                .orEmpty()
            val artists = renderer["longBylineText"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.mapNotNull { run ->
                    run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
                }
                ?.joinToString("")
                ?.substringBefore(" • ")
                .orEmpty()
            val duration = renderer["lengthText"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.firstOrNull()
                ?.safeObject()
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()

            YoutubeTrack(
                youtubeId = videoId,
                title = title,
                artists = artists,
                duration = duration,
                thumbnailUrl = getBestThumbnailUrl(renderer["thumbnail"]),
                isAvailable = renderer["unplayableText"] == null
            )
        }
    }

    private fun extractNextMixContinuation(panel: JsonObject): String? {
        return panel["continuations"]?.safeArray()
            ?.firstNotNullOfOrNull { continuation ->
                continuation.safeObject()
                    ?.get("nextRadioContinuationData")?.safeObject()
                    ?.get("continuation")?.jsonPrimitive?.contentOrNull
            }
    }
}
