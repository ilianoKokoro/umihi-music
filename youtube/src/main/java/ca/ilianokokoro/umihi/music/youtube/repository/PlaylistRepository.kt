package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAddToPlaylistOption
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePlaylist
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePrivacy
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.postInnertube
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.PlaylistParser
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class PlaylistRepository {

    suspend fun retrieveAll(auth: YoutubeAuth): List<YoutubePlaylist> {
        val playlists = mutableListOf<YoutubePlaylist>()

        suspend fun load(jsonString: String) {
            val page = PlaylistParser.parsePlaylistsPage(jsonString)
            playlists.addAll(page.playlists)
            for (continuationToken in page.continuations) {
                load(
                    requestContinuation(
                        continuationToken = continuationToken,
                        auth = auth,
                    )
                )
            }
        }

        load(
            browse(
                browseId = Urls.Browse.PLAYLIST_BROWSE_ID,
                auth = auth,
            )
        )

        return playlists.distinctBy {
            it.id.removePrefix("VL")
        }
    }

    suspend fun retrieveSongs(
        playlistId: String,
        auth: YoutubeAuth,
        onProgress: (Int) -> Unit = {}
    ): List<YoutubeTrack> {
        val contents = PlaylistParser.findPlaylistContents(
            browse(
                browseId = playlistId,
                auth = auth,
            )
        ) ?: return emptyList()

        val songs = mutableListOf<YoutubeTrack>()
        var currentContents: JsonArray? = contents

        while (currentContents != null) {
            val page = PlaylistParser.parseSongsPage(currentContents)
            page.songs.forEach { song ->
                songs.add(song)
                onProgress(songs.size)
            }

            currentContents = page.continuation?.let { continuationToken ->
                PlaylistParser.parseContinuationContents(
                    requestContinuation(
                        continuationToken = continuationToken,
                        auth = auth,
                    )
                )
            }
        }

        return songs
    }

    suspend fun create(
        title: String,
        description: String,
        privacy: YoutubePrivacy,
        auth: YoutubeAuth,
        videoIds: List<String> = emptyList()
    ): YoutubePlaylist? {
        val response = UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.Playlist.CREATE,
            auth = auth,
        ) {
            put("title", title)
            put("description", description)
            put("privacyStatus", privacy.value)

            put(
                "videoIds",
                buildJsonArray {
                    videoIds.forEach { add(it) }
                }
            )
        }.bodyAsText()

        return PlaylistParser.parseCreatedPlaylist(response)
    }

    suspend fun delete(
        playlistId: String,
        auth: YoutubeAuth
    ) {
        UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.Playlist.DELETE,
            auth = auth,
        ) {
            put("playlistId", playlistId.removePrefix("VL"))
        }.bodyAsText()
    }

    suspend fun removeFromLibrary(
        playlistId: String,
        auth: YoutubeAuth
    ) {
        UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.Like.UNLIKE,
            auth = auth,
        ) {
            put(
                "target",
                buildJsonObject {
                    put("playlistId", playlistId.removePrefix("VL"))
                }
            )
        }.bodyAsText()
    }

    suspend fun getAddToPlaylistOptions(
        videoId: String,
        auth: YoutubeAuth
    ): List<YoutubeAddToPlaylistOption> {
        val response = UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.Playlist.GET_ADD_TO,
            auth = auth,
        ) {
            put(
                "videoIds",
                buildJsonArray {
                    add(videoId)
                }
            )
            put("excludeWatchLater", false)
        }.bodyAsText()

        return PlaylistParser.parseAddToPlaylistOptions(response)
    }

    suspend fun findSetVideoId(
        playlistId: String,
        videoId: String,
        auth: YoutubeAuth
    ): String {
        val browseId = "VL${playlistId.removePrefix("VL")}"
        val songs = retrieveSongs(browseId, auth)
        return songs
            .firstOrNull { it.youtubeId == videoId }
            ?.setVideoId
            ?: throw IllegalStateException("Track not found in playlist $browseId")
    }

    suspend fun edit(
        playlistId: String,
        auth: YoutubeAuth,
        title: String? = null,
        description: String? = null,
        privacy: YoutubePrivacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ) {
        UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.Playlist.EDIT,
            auth = auth,
        ) {
            put("playlistId", playlistId.removePrefix("VL"))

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
        }.bodyAsText()
    }

    private suspend fun browse(browseId: String, auth: YoutubeAuth): String {
        return UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.BROWSE,
            auth = auth,
        ) {
            put("browseId", browseId)
        }.bodyAsText()
    }

    private suspend fun requestContinuation(
        continuationToken: String,
        auth: YoutubeAuth
    ): String {
        return UmihiHttpClient.ktorClient.postInnertube(
            urlString = Urls.Innertube.BROWSE,
            auth = auth,
        ) {
            put("continuation", continuationToken)
        }.bodyAsText()
    }
}
