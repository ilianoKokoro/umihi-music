package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAddToPlaylistOption
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePlaylist
import ca.ilianokokoro.umihi.music.youtube.models.YoutubePrivacy
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.YoutubeApiClient
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.PlaylistParser
import kotlinx.serialization.json.JsonArray

class PlaylistRepository {

    suspend fun retrieveAll(auth: YoutubeAuth): List<YoutubePlaylist> {
        val playlists = mutableListOf<YoutubePlaylist>()

        suspend fun load(jsonString: String) {
            val page = PlaylistParser.parsePlaylistsPage(jsonString)
            playlists.addAll(page.playlists)
            for (continuationToken in page.continuations) {
                load(
                    YoutubeApiClient.requestContinuation(
                        continuationToken = continuationToken,
                        auth = auth,
                    )
                )
            }
        }

        load(
            YoutubeApiClient.browse(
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
            YoutubeApiClient.browse(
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
                    YoutubeApiClient.requestContinuation(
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
        return PlaylistParser.parseCreatedPlaylist(
            YoutubeApiClient.createPlaylist(
                title = title,
                description = description,
                privacy = privacy,
                videoIds = videoIds,
                auth = auth
            )
        )
    }

    suspend fun delete(
        playlistId: String,
        auth: YoutubeAuth
    ) {
        YoutubeApiClient.deletePlaylist(
            playlistId = playlistId,
            auth = auth
        )
    }

    suspend fun removeFromLibrary(
        playlistId: String,
        auth: YoutubeAuth
    ) {
        YoutubeApiClient.removePlaylistFromLibrary(
            playlistId = playlistId,
            auth = auth
        )
    }

    suspend fun getAddToPlaylistOptions(
        videoId: String,
        auth: YoutubeAuth
    ): List<YoutubeAddToPlaylistOption> {
        return PlaylistParser.parseAddToPlaylistOptions(
            YoutubeApiClient.getAddToPlaylists(
                videoId = videoId,
                auth = auth
            )
        )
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
        YoutubeApiClient.editPlaylist(
            playlistId = playlistId,
            auth = auth,
            title = title,
            description = description,
            privacy = privacy,
            videoIdsToAdd = videoIdsToAdd,
            videosToRemove = videosToRemove,
        )
    }
}
