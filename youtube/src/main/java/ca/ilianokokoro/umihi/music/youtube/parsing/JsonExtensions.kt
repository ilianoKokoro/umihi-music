package ca.ilianokokoro.umihi.music.youtube.parsing

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal fun JsonElement.safeObject(): JsonObject? =
    try {
        this.jsonObject
    } catch (_: Exception) {
        null
    }

internal fun JsonElement.safeArray(): JsonArray? =
    try {
        this.jsonArray
    } catch (_: Exception) {
        null
    }

private val THUMBNAIL_KEYS = listOf(
    "musicThumbnailRenderer",
    "croppedSquareThumbnailRenderer",
    "thumbnailRenderer",
    "thumbnail",
    "thumbnails",
    "foregroundThumbnail",
)

internal fun getBestThumbnailUrl(element: JsonElement?): String {
    when (element) {
        is JsonArray -> element.asReversed().forEach { item ->
            getBestThumbnailUrl(item).takeIf { it.isNotBlank() }?.let { return it }
        }

        is JsonObject -> {
            THUMBNAIL_KEYS.forEach { key ->
                getBestThumbnailUrl(element[key]).takeIf { it.isNotBlank() }?.let { return it }
            }
            element["url"]?.jsonPrimitive?.contentOrNull?.let { return it }
        }

        else -> Unit
    }
    return ""
}

internal fun JsonElement?.runsText(): String? {
    val runs = when (this) {
        is JsonArray -> this
        is JsonObject -> this["runs"]?.safeArray()
        else -> null
    } ?: return null

    return runs
        .mapNotNull { run ->
            run.safeObject()
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
        }
        .joinToString("")
}

fun JsonObject.getClientName(): String {
    return this["clientName"]?.jsonPrimitive?.contentOrNull ?: ""
}

internal enum class SongInfoType(val index: Int) {
    TITLE(0),
    ARTISTS(1)
}

internal fun getSongInfo(songMap: JsonElement, songInfoIndex: SongInfoType): String {
    return songMap.safeObject()
        ?.get("flexColumns")
        ?.safeArray()
        ?.getOrNull(songInfoIndex.index)
        ?.safeObject()
        ?.get("musicResponsiveListItemFlexColumnRenderer")
        ?.safeObject()
        ?.get("text")
        ?.safeObject()
        ?.get("runs")
        ?.safeArray()
        ?.mapNotNull { run ->
            run.safeObject()
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
        }
        ?.let { runs ->
            when (songInfoIndex) {
                SongInfoType.TITLE ->
                    runs.joinToString("")

                SongInfoType.ARTISTS ->
                    runs
                        .takeWhile { !it.contains(" • ") }
                        .joinToString("")
            }
        }
        ?: ""
}
