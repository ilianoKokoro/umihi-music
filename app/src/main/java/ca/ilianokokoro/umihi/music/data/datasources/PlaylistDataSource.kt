package ca.ilianokokoro.umihi.music.data.datasources

import ca.ilianokokoro.umihi.music.models.AddToPlaylistOption
import ca.ilianokokoro.umihi.music.models.Playlist
import ca.ilianokokoro.umihi.music.models.PlaylistInfo
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import ca.ilianokokoro.umihi.music.models.enums.Privacy
import ca.ilianokokoro.umihi.music.models.toYoutubeAuth
import ca.ilianokokoro.umihi.music.models.enums.toYoutubePrivacy
import ca.ilianokokoro.umihi.music.youtube.YoutubeEngine

class PlaylistDataSource(
    private val youtubeEngine: YoutubeEngine = YoutubeEngine.default,
) {
    suspend fun retrieveAll(settings: UmihiSettings): List<PlaylistInfo> {
        return youtubeEngine.retrievePlaylists(settings.toYoutubeAuth())
            .map(PlaylistInfo::fromYoutubePlaylist)
    }

    suspend fun retrieveOne(
        playlist: Playlist,
        settings: UmihiSettings,
        onProgress: (Int) -> Unit = {}
    ): Playlist {
        return playlist.copy(
            songs = youtubeEngine.retrievePlaylistSongs(
                playlistId = playlist.info.id,
                auth = settings.toYoutubeAuth(),
                onProgress = onProgress
            ).map(Song::fromYoutubeTrack)
        )
    }

    suspend fun create(
        title: String,
        description: String,
        privacy: Privacy,
        settings: UmihiSettings
    ): PlaylistInfo? {
        return youtubeEngine.createPlaylist(
            title = title,
            description = description,
            privacy = privacy.toYoutubePrivacy(),
            auth = settings.toYoutubeAuth()
        )?.let(PlaylistInfo::fromYoutubePlaylist)
    }

    suspend fun delete(
        playlist: PlaylistInfo,
        settings: UmihiSettings
    ) {
        youtubeEngine.deletePlaylist(
            playlistId = playlist.id,
            auth = settings.toYoutubeAuth()
        )
    }

    suspend fun removeFromLibrary(
        playlist: PlaylistInfo,
        settings: UmihiSettings
    ) {
        youtubeEngine.removePlaylistFromLibrary(
            playlistId = playlist.id,
            auth = settings.toYoutubeAuth()
        )
    }

    suspend fun retrieveAddToPlaylistOptions(
        videoId: String,
        settings: UmihiSettings
    ): List<AddToPlaylistOption> {
        return youtubeEngine.getAddToPlaylistOptions(
            videoId = videoId,
            auth = settings.toYoutubeAuth()
        ).map(AddToPlaylistOption::fromYoutubeOption)
    }

    suspend fun findSetVideoId(
        playlistId: String,
        videoId: String,
        settings: UmihiSettings
    ): String {
        return youtubeEngine.findSetVideoId(
            playlistId = playlistId,
            videoId = videoId,
            auth = settings.toYoutubeAuth()
        )
    }

    suspend fun edit(
        playlistId: String,
        settings: UmihiSettings,
        title: String? = null,
        description: String? = null,
        privacy: Privacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ) {
        youtubeEngine.editPlaylist(
            playlistId = playlistId,
            auth = settings.toYoutubeAuth(),
            title = title,
            description = description,
            privacy = privacy?.toYoutubePrivacy(),
            videoIdsToAdd = videoIdsToAdd,
            videosToRemove = videosToRemove,
        )
    }
}
