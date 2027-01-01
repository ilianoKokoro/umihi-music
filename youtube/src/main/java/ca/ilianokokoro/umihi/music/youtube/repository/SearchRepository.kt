package ca.ilianokokoro.umihi.music.youtube.repository

import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.SearchFilter
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.bodyOrThrow
import ca.ilianokokoro.umihi.music.youtube.network.postInnertube
import ca.ilianokokoro.umihi.music.youtube.parsing.parsers.SearchParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.put

class SearchRepository(
    private val httpClient: UmihiHttpClient = UmihiHttpClient,
) {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<YoutubeTrack> = withContext(Dispatchers.IO) {
        val body = httpClient.ktorClient.postInnertube(Urls.Innertube.Search.SEARCH) {
            put("query", query)
            filter?.params?.let { params ->
                put("params", params)
            }
        }.bodyOrThrow()

        SearchParser.parseSearchResults(body)
    }

    suspend fun searchAutocomplete(query: String): List<String> = withContext(Dispatchers.IO) {
        val body = httpClient.ktorClient.postInnertube(Urls.Innertube.Search.SUGGESTIONS) {
            put("input", query)
        }.bodyOrThrow()

        SearchParser.parseAutocomplete(body)
    }
}
