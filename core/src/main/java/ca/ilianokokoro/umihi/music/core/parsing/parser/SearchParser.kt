package ca.ilianokokoro.umihi.music.core.parsing.parser

import ca.ilianokokoro.umihi.music.core.models.CoreTrack
import ca.ilianokokoro.umihi.music.core.parsing.SongInfoType
import ca.ilianokokoro.umihi.music.core.parsing.getBestThumbnailUrl
import ca.ilianokokoro.umihi.music.core.parsing.getSongInfo
import ca.ilianokokoro.umihi.music.core.parsing.safeArray
import ca.ilianokokoro.umihi.music.core.parsing.safeObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object SearchParser {

    fun parseAutocomplete(jsonString: String): List<String> {
        val json = try {
            Json.parseToJsonElement(jsonString)
        } catch (_: Exception) {
            return emptyList()
        }

        return json.safeObject()
            ?.get("contents")
            ?.safeArray()
            ?.flatMap { section ->
                section.safeObject()
                    ?.get("searchSuggestionsSectionRenderer")
                    ?.safeObject()
                    ?.get("contents")
                    ?.safeArray()
                    ?.mapNotNull { item ->
                        item.safeObject()
                            ?.get("searchSuggestionRenderer")
                            ?.safeObject()
                            ?.get("suggestion")
                            ?.safeObject()
                            ?.get("runs")
                            ?.safeArray()
                            ?.mapNotNull { run ->
                                run.safeObject()
                                    ?.get("text")
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            }
                            ?.joinToString("")
                    }
                    ?: emptyList()
            }
            ?: emptyList()
    }

    fun parseSearchResults(jsonString: String): List<CoreTrack> {
        val json = try {
            Json.parseToJsonElement(jsonString).jsonObject
        } catch (_: Exception) {
            return emptyList()
        }

        val tabs = json["contents"]
            ?.safeObject()?.get("tabbedSearchResultsRenderer")
            ?.safeObject()?.get("tabs")
            ?.safeArray() ?: return emptyList()

        val selectedTab = tabs.firstOrNull {
            it.safeObject()?.get("tabRenderer")
                ?.safeObject()?.get("selected")
                ?.jsonPrimitive?.booleanOrNull == true
        }?.safeObject()?.get("tabRenderer")?.safeObject() ?: return emptyList()

        val contents = selectedTab["content"]
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray() ?: return emptyList()

        val songRendererList = contents
            .firstNotNullOfOrNull {
                it.safeObject()?.get("musicShelfRenderer")
                    ?.safeObject()?.get("contents")
                    ?.safeArray()
            }
            ?: return emptyList()

        return songRendererList.mapNotNull { parseTrack(it) }
    }

    fun parseTrack(json: JsonElement): CoreTrack? {
        val songContent = json.safeObject()?.get("musicResponsiveListItemRenderer")?.safeObject()
            ?: return null

        val thumbnailElement = songContent["thumbnail"] ?: return null
        val thumbnailUrl = getBestThumbnailUrl(thumbnailElement)

        val unavailable = songContent["musicItemRendererDisplayPolicy"]
            ?.jsonPrimitive?.contentOrNull == "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT"
        val title = getSongInfo(songContent, SongInfoType.TITLE)
        val artists = getSongInfo(songContent, SongInfoType.ARTISTS)
        val videoId = songContent["playlistItemData"]
            ?.safeObject()?.get("videoId")
            ?.jsonPrimitive?.contentOrNull ?: return null

        val setVideoId = songContent["playlistItemData"]
            ?.safeObject()?.get("playlistSetVideoId")
            ?.jsonPrimitive?.contentOrNull
            ?: songContent["playlistItemData"]
                ?.safeObject()?.get("setVideoId")
                ?.jsonPrimitive?.contentOrNull
            ?: extractRemovalSetVideoId(json)

        val duration = extractDuration(songContent)

        val isExplicit = songContent["badges"]
            ?.safeArray()
            ?.any { badge ->
                badge.safeObject()
                    ?.get("musicInlineBadgeRenderer")
                    ?.safeObject()
                    ?.get("icon")
                    ?.safeObject()
                    ?.get("iconType")
                    ?.jsonPrimitive
                    ?.contentOrNull == "MUSIC_EXPLICIT_BADGE"
            } ?: false

        val isLiked = songContent["menu"]
            ?.safeObject()?.get("menuRenderer")
            ?.safeObject()?.get("topLevelButtons")
            ?.safeArray()
            ?.firstOrNull { item ->
                item.safeObject()?.get("likeButtonRenderer") != null
            }
            ?.safeObject()?.get("likeButtonRenderer")
            ?.safeObject()?.get("likeStatus")
            ?.jsonPrimitive?.contentOrNull == "LIKE"

        return CoreTrack(
            youtubeId = videoId,
            title = title,
            artists = artists,
            duration = duration,
            thumbnailUrl = thumbnailUrl,
            isExplicit = isExplicit,
            isLiked = isLiked,
            isAvailable = !unavailable,
            setVideoId = setVideoId
        )
    }

    private fun extractRemovalSetVideoId(element: JsonElement): String? {
        val jsonObject = element.safeObject() ?: return null
        val actions = jsonObject["playlistEditEndpoint"]
            ?.safeObject()?.get("actions")
            ?.safeArray()
        if (actions != null) {
            for (action in actions) {
                val actionObject = action.safeObject() ?: continue
                if (actionObject["action"]?.jsonPrimitive?.contentOrNull == "ACTION_REMOVE_VIDEO") {
                    actionObject["setVideoId"]
                        ?.jsonPrimitive?.contentOrNull?.let { return it }
                }
            }
        }
        for (value in jsonObject.values) {
            extractRemovalSetVideoId(value)?.let { return it }
        }
        return null
    }

    private fun extractDuration(songContent: JsonObject): String {
        val durationRegex = Regex("""\d+:\d{2}(:\d{2})?""")

        val fixedDuration = songContent["fixedColumns"]
            ?.safeArray()
            ?.firstOrNull()
            ?.safeObject()
            ?.get("musicResponsiveListItemFixedColumnRenderer")
            ?.safeObject()
            ?.get("text")
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.firstOrNull()
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull

        if (fixedDuration != null) {
            return fixedDuration
        }

        val flexColumns = songContent["flexColumns"]
            ?.safeArray()
            ?: return ""

        for (column in flexColumns) {
            val runs = column.safeObject()?.get("musicResponsiveListItemFlexColumnRenderer")
                ?.safeObject()
                ?.get("text")
                ?.safeObject()
                ?.get("runs")
                ?.safeArray()
                ?: continue

            for (run in runs) {
                val text = run.safeObject()?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: continue

                if (durationRegex.matches(text)) {
                    return text
                }
            }
        }

        return ""
    }
}
