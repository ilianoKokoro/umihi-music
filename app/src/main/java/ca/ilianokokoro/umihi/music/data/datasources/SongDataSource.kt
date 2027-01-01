package ca.ilianokokoro.umihi.music.data.datasources

import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import ca.ilianokokoro.umihi.music.models.toYoutubeAuth
import ca.ilianokokoro.umihi.music.models.youtube.MixPage
import ca.ilianokokoro.umihi.music.youtube.YoutubeEngine
import ca.ilianokokoro.umihi.music.youtube.models.SearchFilter

class SongDataSource(
    private val youtubeEngine: YoutubeEngine = YoutubeEngine.default,
) {
    suspend fun getSongInfo(songId: String): Song {
        return Song.fromYoutubeTrack(youtubeEngine.getSongInfo(songId))
    }

    suspend fun getMix(
        settings: UmihiSettings,
        videoId: String? = null,
        playlistId: String? = null,
    ): MixPage {
        val page = youtubeEngine.getMix(
            auth = settings.toYoutubeAuth(),
            videoId = videoId,
            playlistId = playlistId
        )
        return MixPage(
            songs = page.songs.map(Song::fromYoutubeTrack),
            continuation = page.continuation
        )
    }

    suspend fun getMixContinuation(
        continuation: String,
        settings: UmihiSettings
    ): MixPage {
        val page = youtubeEngine.getMixContinuation(
            continuation = continuation,
            auth = settings.toYoutubeAuth()
        )
        return MixPage(
            songs = page.songs.map(Song::fromYoutubeTrack),
            continuation = page.continuation
        )
    }

    suspend fun searchAutoComplete(query: String): List<String> {
        return youtubeEngine.searchAutocomplete(query)
    }

    suspend fun search(query: String): List<Song> {
        val tracks = youtubeEngine.search(query, SearchFilter.SONGS)
        return tracks.map(Song::fromYoutubeTrack)
    }
}
