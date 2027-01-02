package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.SearchFilter
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.postInnertubeBody
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.SearchParser
import kotlinx.serialization.json.put

class SearchRepository {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<YoutubeTrack> {
        val body = UmihiHttpClient.ktorClient.postInnertubeBody(Urls.Innertube.Search.SEARCH) {
            put("query", query)
            filter?.params?.let { params ->
                put("params", params)
            }
        }

        return SearchParser.parseSearchResults(body)
    }

    suspend fun searchAutocomplete(query: String): List<String> {
        val body = UmihiHttpClient.ktorClient.postInnertubeBody(Urls.Innertube.Search.SUGGESTIONS) {
            put("input", query)
        }

        return SearchParser.parseAutocomplete(body)
    }
}
