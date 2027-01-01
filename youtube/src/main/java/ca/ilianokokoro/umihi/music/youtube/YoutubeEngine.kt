package ca.ilianokokoro.umihi.music.youtube

import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.models.SearchFilter
import ca.ilianokokoro.umihi.music.youtube.repository.SearchRepository

class YoutubeEngine internal constructor(
    private val searchRepository: SearchRepository,
) {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<YoutubeTrack> {
        return searchRepository.search(query, filter)
    }

    suspend fun searchAutocomplete(query: String): List<String> {
        return searchRepository.searchAutocomplete(query)
    }

    companion object {
        val default: YoutubeEngine by lazy {
            YoutubeEngine(
                searchRepository = SearchRepository(),
            )
        }
    }
}
