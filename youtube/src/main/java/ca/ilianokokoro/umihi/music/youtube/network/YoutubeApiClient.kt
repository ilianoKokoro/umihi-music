package ca.ilianokokoro.umihi.music.youtube.network

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePrivacy
import io.ktor.http.URLBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object YoutubeApiClient {
    suspend fun browse(browseId: String, auth: YoutubeAuth, fields: String? = null): String {
        return requestWithContext(
            url = Urls.Innertube.BROWSE,
            idName = "browseId",
            id = browseId,
            auth = auth,
            fields = fields,
        )
    }

    suspend fun requestContinuation(
        continuationToken: String,
        auth: YoutubeAuth,
        fields: String? = null,
    ): String {
        return requestWithContext(
            url = Urls.Innertube.BROWSE,
            idName = "continuation",
            id = continuationToken,
            auth = auth,
            fields = fields,
        )
    }

    suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: YoutubePrivacy,
        videoIds: List<String> = emptyList(),
        auth: YoutubeAuth,
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("title", title)
            put("description", description)
            put("privacyStatus", privacy.value)

            put(
                "videoIds",
                buildJsonArray {
                    videoIds.forEach { add(it) }
                }
            )
        }

        return requestWithBody(
            url = Urls.Innertube.Playlist.CREATE,
            body = body,
            auth = auth
        )
    }

    suspend fun deletePlaylist(
        playlistId: String,
        auth: YoutubeAuth
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val strippedPlaylistId = playlistId.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("playlistId", strippedPlaylistId)
        }

        return requestWithBody(
            url = Urls.Innertube.Playlist.DELETE,
            body = body,
            auth = auth
        )
    }

    suspend fun editPlaylist(
        playlistId: String,
        auth: YoutubeAuth,
        title: String? = null,
        description: String? = null,
        privacy: YoutubePrivacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val strippedPlaylistId = playlistId.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("playlistId", strippedPlaylistId)

            put(
                "actions",
                buildJsonArray {
                    title?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_NAME")
                                put("playlistName", it)
                            }
                        )
                    }
                    description?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_DESCRIPTION")
                                put("playlistDescription", it)
                            }
                        )
                    }
                    privacy?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                                put("playlistPrivacy", "PRIVACY_${it.value}")
                            }
                        )
                    }
                    videoIdsToAdd?.forEach { videoId ->
                        add(
                            buildJsonObject {
                                put("action", "ACTION_ADD_VIDEO")
                                put("addedVideoId", videoId)
                            }
                        )
                    }
                    videosToRemove?.forEach { (videoId, setVideoId) ->
                        add(
                            buildJsonObject {
                                put("action", "ACTION_REMOVE_VIDEO")
                                put("removedVideoId", videoId)
                                if (setVideoId != null) {
                                    put("setVideoId", setVideoId)
                                }
                            }
                        )
                    }
                }
            )
        }

        return requestWithBody(
            url = Urls.Innertube.Playlist.EDIT,
            body = body,
            auth = auth
        )
    }

    suspend fun getPlayerInfo(
        videoId: String,
        auth: YoutubeAuth? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        fields: String? = null,
        includePlaybackContext: Boolean = false,
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = "videoId",
            id = videoId,
            auth = auth,
            client = client,
            visitorData = visitorData,
        )

        val body = if (includePlaybackContext) {
            buildJsonObject {
                baseBody.forEach { (key, value) -> put(key, value) }
                put(
                    "playbackContext",
                    buildJsonObject {
                        put(
                            "adPlaybackContext",
                            buildJsonObject {
                                put("pyv", true)
                            }
                        )
                    }
                )
            }
        } else {
            baseBody
        }

        return requestWithBody(
            url = Urls.Innertube.PLAYER,
            body = body,
            auth = auth,
            client = client,
            visitorData = visitorData,
            fields = fields,
        )
    }

    suspend fun getMix(
        auth: YoutubeAuth,
        videoId: String? = null,
        playlistId: String? = null,
    ): String {
        require(videoId != null || playlistId != null) {
            "A videoId or a playlistId is required to start a mix"
        }

        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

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
        }

        return requestWithBody(
            url = Urls.Innertube.NEXT,
            body = body,
            auth = auth
        )
    }

    suspend fun getMixContinuation(continuation: String, auth: YoutubeAuth): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("continuation", continuation)
        }

        return requestWithBody(
            url = Urls.Innertube.NEXT,
            body = body,
            auth = auth
        )
    }

    suspend fun setLike(
        videoId: String,
        liked: Boolean,
        auth: YoutubeAuth
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "target",
                buildJsonObject {
                    put("videoId", videoId)
                }
            )
        }

        val url = if (liked) {
            Urls.Innertube.Like.LIKE
        } else {
            Urls.Innertube.Like.UNLIKE
        }

        return requestWithBody(
            url = url,
            body = body,
            auth = auth
        )
    }

    suspend fun removePlaylistFromLibrary(
        playlistId: String,
        auth: YoutubeAuth
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val strippedPlaylistId = playlistId.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "target",
                buildJsonObject {
                    put("playlistId", strippedPlaylistId)
                }
            )
        }

        return requestWithBody(
            url = Urls.Innertube.Like.UNLIKE,
            body = body,
            auth = auth
        )
    }

    suspend fun getAddToPlaylists(
        videoId: String,
        auth: YoutubeAuth
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(auth = auth)

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "videoIds",
                buildJsonArray {
                    add(videoId)
                }
            )
            put("excludeWatchLater", false)
        }

        return requestWithBody(
            url = Urls.Innertube.Playlist.GET_ADD_TO,
            body = body,
            auth = auth
        )
    }

    private suspend fun requestWithBody(
        url: String,
        body: JsonObject,
        auth: YoutubeAuth? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        fields: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val requestUrl = if (fields != null) {
            URLBuilder(url)
                .apply { parameters.append("fields", fields) }
                .buildString()
        } else {
            url
        }

        UmihiHttpClient.ktorClient
            .postYoutubeJson(
                urlString = requestUrl,
                body = body,
                auth = auth,
                client = client,
                visitorData = visitorData,
            )
            .bodyOrThrow()
    }

    private suspend fun requestWithContext(
        url: String,
        idName: String,
        id: String,
        auth: YoutubeAuth? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        fields: String? = null,
    ): String {
        val body = YoutubeAuthHelper.buildContextBody(
            idName = idName,
            id = id,
            auth = auth,
            client = client,
            visitorData = visitorData
        )

        return requestWithBody(
            url = url,
            body = body,
            auth = auth,
            client = client,
            visitorData = visitorData,
            fields = fields,
        )
    }
}
