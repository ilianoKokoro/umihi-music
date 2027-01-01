package ca.ilianokokoro.umihi.music.core.repository

import ca.ilianokokoro.umihi.music.core.constants.Urls
import ca.ilianokokoro.umihi.music.core.models.CoreTrack
import ca.ilianokokoro.umihi.music.core.models.SearchFilter
import ca.ilianokokoro.umihi.music.core.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.core.network.postInnertube
import ca.ilianokokoro.umihi.music.core.parsing.parser.SearchParser
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.put

class SearchRepository(
    private val httpClient: UmihiHttpClient = UmihiHttpClient,
) {

    suspend fun search(
        query: String,
        filter: SearchFilter? = null,
    ): List<CoreTrack> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.ktorClient.postInnertube(Urls.Innertube.Search.SEARCH) {
                put("query", query)
                filter?.params?.let { params ->
                    put("params", params)
                }
            }
            SearchParser.parseSearchResults(response.bodyAsText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun searchAutocomplete(query: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.ktorClient.postInnertube(Urls.Innertube.Search.SUGGESTIONS) {
                put("input", query)
            }
            SearchParser.parseAutocomplete(response.bodyAsText())
        } catch (_: Exception) {
            emptyList()
        }
    }
}
