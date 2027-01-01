package ca.ilianokokoro.umihi.music.youtube.parsing.parsers

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAddToPlaylistOption
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePlaylist
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePlaylistType
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.parsing.getBestThumbnailUrl
import ca.ilianokokoro.umihi.music.youtube.parsing.safeArray
import ca.ilianokokoro.umihi.music.youtube.parsing.safeObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class PlaylistPage(
    val playlists: List<YoutubePlaylist>,
    val continuations: List<String>,
)

internal data class PlaylistSongsPage(
    val songs: List<YoutubeTrack>,
    val continuation: String?,
)

object PlaylistParser {

    internal fun parsePlaylistsPage(jsonString: String): PlaylistPage {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val playlistInfos = mutableListOf<YoutubePlaylist>()
        val continuations = mutableListOf<String>()

        fun parseGridRenderer(renderer: JsonObject) {
            renderer["items"]
                ?.safeArray()
                ?.forEach { item ->
                    parsePlaylistItem(item)?.let { playlist ->
                        playlistInfos.add(playlist)
                    }
                }

            extractContinuationToken(renderer)?.let(continuations::add)
        }

        fun parseMusicLibraryRenderer(renderer: JsonObject) {
            renderer["contents"]
                ?.safeArray()
                ?.forEach { item ->
                    parseMusicLibraryItem(item)?.let { playlist ->
                        playlistInfos.add(playlist)
                    }
                }

            extractContinuationToken(renderer)?.let(continuations::add)
        }

        val tabs = json["contents"]
            ?.safeObject()
            ?.get("singleColumnBrowseResultsRenderer")
            ?.safeObject()
            ?.get("tabs")
            ?.safeArray()
            ?: json["contents"]
                ?.safeObject()
                ?.get("twoColumnBrowseResultsRenderer")
                ?.safeObject()
                ?.get("tabs")
                ?.safeArray()

        if (tabs != null) {
            val selectedTab = tabs
                .firstOrNull {
                    it.safeObject()?.get("tabRenderer")
                        ?.safeObject()
                        ?.get("selected")
                        ?.jsonPrimitive
                        ?.booleanOrNull == true
                }
                ?.safeObject()?.get("tabRenderer")?.safeObject()

            val sectionList = selectedTab
                ?.get("content")
                ?.safeObject()
                ?.get("sectionListRenderer")
                ?.safeObject()
                ?.get("contents")
                ?.safeArray()

            if (sectionList != null) {
                for (section in sectionList) {
                    val musicLibrary =
                        section.safeObject()?.get("musicLibraryRenderer")?.safeObject()
                    if (musicLibrary != null) {
                        parseMusicLibraryRenderer(musicLibrary)
                        continue
                    }

                    val gridRenderer = section.safeObject()?.get("gridRenderer")?.safeObject()
                    if (gridRenderer != null) {
                        parseGridRenderer(gridRenderer)
                        continue
                    }

                    val nestedSectionList = section.safeObject()
                        ?.get("sectionListRenderer")?.safeObject()
                        ?.get("contents")?.safeArray()
                    if (nestedSectionList != null) {
                        for (nested in nestedSectionList) {
                            val nestedMusicLibrary =
                                nested.safeObject()?.get("musicLibraryRenderer")?.safeObject()
                            if (nestedMusicLibrary != null) {
                                parseMusicLibraryRenderer(nestedMusicLibrary)
                                continue
                            }
                            val nestedGrid =
                                nested.safeObject()?.get("gridRenderer")?.safeObject()
                            if (nestedGrid != null) {
                                parseGridRenderer(nestedGrid)
                                continue
                            }
                        }
                    }
                }
            } else if (selectedTab != null) {
                val tabContent = selectedTab["content"]?.safeObject()
                val directMusicLibrary = tabContent?.get("musicLibraryRenderer")?.safeObject()
                if (directMusicLibrary != null) {
                    parseMusicLibraryRenderer(directMusicLibrary)
                }
                val directGrid = tabContent?.get("gridRenderer")?.safeObject()
                if (directGrid != null) {
                    parseGridRenderer(directGrid)
                }
            }
        }

        val gridContinuation = json["continuationContents"]
            ?.safeObject()
            ?.get("gridContinuation")
            ?.safeObject()
        if (gridContinuation != null) {
            parseGridRenderer(gridContinuation)
        }

        val musicLibraryContinuation = json["continuationContents"]
            ?.safeObject()
            ?.get("musicLibraryContinuation")
            ?.safeObject()
        if (musicLibraryContinuation != null) {
            parseMusicLibraryRenderer(musicLibraryContinuation)
        }

        return PlaylistPage(
            playlists = playlistInfos,
            continuations = continuations
        )
    }

    private fun extractContinuationToken(renderer: JsonObject): String? {
        return renderer["continuations"]
            ?.safeArray()
            ?.firstOrNull()
            ?.safeObject()
            ?.get("nextContinuationData")
            ?.safeObject()
            ?.get("continuation")
            ?.jsonPrimitive
            ?.contentOrNull
    }

    private fun parsePlaylistItem(item: JsonElement): YoutubePlaylist? {
        val playlistRenderer = item.safeObject()?.get("musicTwoRowItemRenderer")
            ?.safeObject()
            ?: return null

        val navigationEndpoint = playlistRenderer["navigationEndpoint"]
            ?.safeObject()
            ?: return null

        val isCreatePlaylistTile =
            navigationEndpoint["createPlaylistEndpoint"] != null

        if (isCreatePlaylistTile) {
            return null
        }

        val browseId = navigationEndpoint["browseEndpoint"]
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val title = playlistRenderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val subtitle = playlistRenderer["subtitle"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()

        val thumbnailRenderer = playlistRenderer["thumbnailRenderer"]
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(thumbnailRenderer)

        return YoutubePlaylist(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = detectPlaylistType(playlistRenderer),
            songCount = extractTrackCount(subtitle)
        )
    }

    private fun parseMusicLibraryItem(item: JsonElement): YoutubePlaylist? {
        val renderer = item.safeObject()?.get("musicLibraryItemRenderer")
            ?.safeObject()
            ?: return null

        val navigationEndpoint = renderer["navigationEndpoint"]
            ?.safeObject()
            ?: return null

        val browseId = navigationEndpoint["browseEndpoint"]
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val title = renderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val thumbnailRenderer = renderer["thumbnailRenderer"]
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(thumbnailRenderer)

        val subtitle = renderer["subtitle"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()

        return YoutubePlaylist(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = detectPlaylistType(renderer),
            songCount = extractTrackCount(subtitle)
        )
    }

    private fun detectPlaylistType(renderer: JsonObject): YoutubePlaylistType {
        val menuItems = renderer["menu"]
            ?.safeObject()
            ?.get("menuRenderer")
            ?.safeObject()
            ?.get("items")
            ?.safeArray()
            ?: return YoutubePlaylistType.AUTOGENERATED

        var saved = false
        for (item in menuItems) {
            val itemObject = item.safeObject() ?: continue

            val navigationRenderer = itemObject["menuNavigationItemRenderer"]?.safeObject()
            val navigationEndpoint = navigationRenderer?.get("navigationEndpoint")?.safeObject()

            if (navigationEndpoint?.get("playlistEditorEndpoint") != null ||
                navigationEndpoint?.get("playlistDeleteEndpoint") != null
            ) {
                return YoutubePlaylistType.CREATED_BY_USER
            }

            if (isLibrarySaveToggle(itemObject["toggleMenuServiceItemRenderer"]?.safeObject())) {
                saved = true
            }

            val serviceEndpoint = itemObject["menuServiceItemRenderer"]
                ?.safeObject()
                ?.get("serviceEndpoint")
                ?.safeObject()

            val confirmEndpoint = navigationEndpoint
                ?.get("confirmDialogEndpoint")?.safeObject()
                ?.get("confirmEndpoint")?.safeObject()

            if (isLibraryRemoveEndpoint(serviceEndpoint) ||
                isLibraryRemoveEndpoint(navigationEndpoint) ||
                isLibraryRemoveEndpoint(confirmEndpoint)
            ) {
                saved = true
            }

            val iconType =
                (navigationRenderer ?: itemObject["menuServiceItemRenderer"]?.safeObject())
                    ?.get("icon")?.safeObject()
                    ?.get("iconType")?.jsonPrimitive?.contentOrNull
            if (iconType == "LIBRARY_REMOVE") {
                saved = true
            }
        }

        return if (saved) YoutubePlaylistType.SAVED else YoutubePlaylistType.AUTOGENERATED
    }

    private fun isLibraryRemoveEndpoint(endpoint: JsonObject?): Boolean =
        endpoint?.keys?.any { key ->
            key.contains("Library", ignoreCase = true) && key.contains("Remove", ignoreCase = true)
        } == true

    private fun isLibrarySaveToggle(toggleRenderer: JsonObject?): Boolean {
        if (toggleRenderer?.get("isToggled")?.jsonPrimitive?.booleanOrNull != true) {
            return false
        }

        val hasLikeEndpoint = toggleRenderer["toggledServiceEndpoint"]
            ?.safeObject()?.get("likeEndpoint") != null
        return hasLikeEndpoint || toggleRenderer["toggledText"]
            ?.safeObject()?.get("runs")?.safeArray()
            ?.any { run ->
                run.safeObject()?.get("text")?.jsonPrimitive
                    ?.contentOrNull?.contains("library", ignoreCase = true) == true
            } == true
    }

    private val ADD_TO_PLAYLIST_RENDERER_KEYS: Set<String> = setOf(
        "playlistAddToOptionRenderer",
        "addToPlaylistItemRenderer",
        "musicResponsiveListItemRenderer",
        "musicTwoRowItemRenderer",
    )

    fun parseAddToPlaylistOptions(jsonString: String): List<YoutubeAddToPlaylistOption> {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val root = json["contents"]
            ?.safeArray()
            ?.firstNotNullOfOrNull { it.safeObject()?.get("addToPlaylistRenderer") }
            ?: return emptyList()

        val collected = mutableListOf<YoutubeAddToPlaylistOption>()
        collectAddToPlaylistOptions(root, collected)

        val seen = mutableSetOf<String>()
        return collected
            .filter { !isLikedMusicPlaylist(it.playlistId) }
            .filter { seen.add(it.playlistId) }
    }

    private fun isLikedMusicPlaylist(playlistId: String): Boolean {
        return playlistId.removePrefix("VL") == "LM"
    }

    private fun collectAddToPlaylistOptions(
        value: JsonElement?,
        sink: MutableList<YoutubeAddToPlaylistOption>
    ) {
        when (value) {
            is JsonObject -> {
                ADD_TO_PLAYLIST_RENDERER_KEYS.forEach { key ->
                    value[key]?.safeObject()?.let { renderer ->
                        parseAddToPlaylistOption(renderer)?.let { sink.add(it) }
                    }
                }
                value.forEach { (_, child) -> collectAddToPlaylistOptions(child, sink) }
            }

            is JsonArray -> value.forEach { collectAddToPlaylistOptions(it, sink) }

            else -> Unit
        }
    }

    private fun parseAddToPlaylistOption(renderer: JsonObject): YoutubeAddToPlaylistOption? {
        val playlistId = findAddToPlaylistPlaylistId(renderer) ?: return null
        val title = extractOptionText(
            renderer,
            "title",
            "text",
            "label",
            "primaryText",
            "header",
            "flexColumns",
        ) ?: return null
        if (title == "Create new playlist" || title == "New playlist") {
            return null
        }

        val thumbnailUrl = getBestThumbnailUrl(renderer).takeIf { it.isNotBlank() }

        return YoutubeAddToPlaylistOption(
            playlistId = playlistId,
            title = title,
            subtitle = extractOptionText(renderer, "subtitle", "secondaryText"),
            thumbnailUrl = thumbnailUrl,
        )
    }

    private fun findAddToPlaylistPlaylistId(value: JsonElement?): String? {
        when (value) {
            is JsonObject -> {
                value["playlistId"]?.jsonPrimitive?.contentOrNull?.let { id ->
                    if (id.isNotBlank()) return id
                }
                value["browseId"]?.jsonPrimitive?.contentOrNull?.let { id ->
                    if (id.startsWith("VL") || id.startsWith("PL")) return id
                }
                value.forEach { (_, child) ->
                    findAddToPlaylistPlaylistId(child)?.let { return it }
                }
            }

            is JsonArray -> value.forEach {
                findAddToPlaylistPlaylistId(it)?.let { id -> return id }
            }

            else -> Unit
        }
        return null
    }

    private fun extractOptionText(renderer: JsonObject, vararg keys: String): String? {
        for (key in keys) {
            if (key == "flexColumns") {
                val text = renderer["flexColumns"]
                    ?.safeArray()
                    ?.firstOrNull()
                    ?.safeObject()
                    ?.get("musicResponsiveListItemFlexColumnRenderer")
                    ?.safeObject()
                    ?.get("text")
                extractTextValue(text)?.let { return it }
                continue
            }

            extractTextValue(renderer[key])?.let { return it }
        }
        extractTextValue(renderer["runs"])?.let { return it }
        return null
    }

    private fun extractTextValue(element: JsonElement?): String? {
        if (element is JsonArray) {
            return element.mapNotNull { run ->
                run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
            }
                .joinToString("")
                .takeIf { it.isNotBlank() }
        }

        val obj = element?.safeObject() ?: return null
        return obj["runs"]
            ?.safeArray()
            ?.mapNotNull { run ->
                run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
            }
            ?.joinToString("")
            ?.takeIf { it.isNotBlank() }
            ?: obj["simpleText"]?.jsonPrimitive?.contentOrNull
    }

    private fun extractTrackCount(runs: JsonArray?): Int? {
        val regex = Regex("""^(\d[\d,.\p{Zs}]*)\p{Zs}""")
        return runs?.firstNotNullOfOrNull { run ->
            run.safeObject()
                ?.takeIf { it.keys == setOf("text") }
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.let(regex::find)
                ?.groupValues?.get(1)
                ?.filter(Char::isDigit)
                ?.toIntOrNull()
        }
    }

    fun parseCreatedPlaylist(jsonString: String): YoutubePlaylist? {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val renderer = json["actions"]
            ?.safeArray()
            ?.firstNotNullOfOrNull { action ->
                action.safeObject()?.get("handlePlaylistCreationCommand")
                    ?.safeObject()
                    ?.get("createdPlaylist")
                    ?.safeObject()
                    ?.get("musicTwoRowItemRenderer")
                    ?.safeObject()
            }
            ?: return null

        val title = renderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val browseId = renderer["navigationEndpoint"]
            ?.safeObject()
            ?.get("browseEndpoint")
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(
            renderer["thumbnailRenderer"] ?: return null
        )

        return YoutubePlaylist(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = YoutubePlaylistType.CREATED_BY_USER,
            songCount = 0
        )
    }

    internal fun findPlaylistContents(jsonString: String): JsonArray? {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val sectionList = json["contents"]
            ?.safeObject()?.get("twoColumnBrowseResultsRenderer")
            ?.safeObject()?.get("secondaryContents")
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()

        val shelfContents = sectionList
            ?.get("contents")
            ?.safeArray()
            ?.firstNotNullOfOrNull {
                it.safeObject()?.get("musicPlaylistShelfRenderer")?.safeObject()
            }
            ?.get("contents")
            ?.safeArray()

        if (shelfContents != null) {
            return shelfContents
        }

        return json["contents"]
            ?.safeObject()?.get("singleColumnBrowseResultsRenderer")
            ?.safeObject()?.get("tabs")
            ?.safeArray()?.firstOrNull()
            ?.safeObject()?.get("tabRenderer")
            ?.safeObject()?.get("content")
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray()?.firstOrNull()
            ?.safeObject()?.get("musicPlaylistShelfRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray()
    }

    internal fun parseSongsPage(contents: JsonArray): PlaylistSongsPage {
        val songs = mutableListOf<YoutubeTrack>()
        var continuationToken: String? = null

        for (shelf in contents) {
            val continuationContent = shelf.safeObject()?.get("continuationItemRenderer")

            if (continuationContent != null) {
                val continuationObject =
                    continuationContent.safeObject()?.get("continuationEndpoint")
                        ?.safeObject()
                continuationToken = continuationObject
                    ?.get("continuationCommand")
                    ?.safeObject()
                    ?.get("token")
                    ?.jsonPrimitive?.contentOrNull
                    ?: continuationObject
                        ?.get("commandExecutorCommand")
                        ?.safeObject()
                        ?.get("commands")
                        ?.safeArray()
                        ?.firstOrNull { it.safeObject()?.get("continuationCommand") != null }
                        ?.safeObject()
                        ?.get("continuationCommand")
                        ?.safeObject()
                        ?.get("token")
                        ?.jsonPrimitive?.contentOrNull

                continue
            }

            val song = TrackParser.parseTrack(shelf) ?: continue
            songs.add(song)
        }

        return PlaylistSongsPage(
            songs = songs,
            continuation = continuationToken
        )
    }

    internal fun parseContinuationContents(jsonString: String): JsonArray? {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val appendItems = json["onResponseReceivedActions"]
            ?.safeArray()?.getOrNull(0)
            ?.safeObject()?.get("appendContinuationItemsAction")
            ?.safeObject()?.get("continuationItems")
            ?.safeArray()

        if (appendItems != null) {
            return appendItems
        }

        val continuationContents = json["continuationContents"]?.safeObject()

        val playlistShelfContents = continuationContents
            ?.get("musicPlaylistShelfContinuation")
            ?.safeObject()
            ?.get("contents")
            ?.safeArray()

        if (playlistShelfContents != null) {
            return playlistShelfContents
        }

        val sectionListContents = continuationContents
            ?.get("sectionListContinuation")
            ?.safeObject()
            ?.get("contents")
            ?.safeArray()

        if (sectionListContents != null) {
            val shelfContentsInSection = sectionListContents
                .firstNotNullOfOrNull {
                    it.safeObject()?.get("musicPlaylistShelfRenderer")?.safeObject()
                }
                ?.get("contents")
                ?.safeArray()
            if (shelfContentsInSection != null) {
                return shelfContentsInSection
            }
        }

        return null
    }
}
