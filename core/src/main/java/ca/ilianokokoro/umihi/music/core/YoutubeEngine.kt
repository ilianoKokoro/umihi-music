package ca.ilianokokoro.umihi.music.core

import ca.ilianokokoro.umihi.music.core.models.CoreTrack
import ca.ilianokokoro.umihi.music.core.models.SearchFilter
import ca.ilianokokoro.umihi.music.core.repository.SearchRepository

class YoutubeEngine internal constructor(
    private val searchRepository: SearchRepository,
) {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<CoreTrack> {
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
