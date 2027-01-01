package ca.ilianokokoro.umihi.music.youtube.parsing.parsers

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.parsing.safeArray
import ca.ilianokokoro.umihi.music.youtube.parsing.safeObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object SearchParser {

    fun parseAutocomplete(jsonString: String): List<String> {
        val json = Json.parseToJsonElement(jsonString)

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

    fun parseSearchResults(jsonString: String): List<YoutubeTrack> {
        val json = Json.parseToJsonElement(jsonString).jsonObject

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

        return songRendererList.mapNotNull { TrackParser.parseTrack(it) }
    }
}
