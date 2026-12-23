package ca.ilianokokoro.umihi.music.core.youtube.streams.extractors

import ca.ilianokokoro.umihi.music.core.UmihiHttpClient
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printd
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.core.youtube.YoutubeDataExtractor.isYoutubeUrlValid
import ca.ilianokokoro.umihi.music.core.youtube.streams.StreamExtractor
import ca.ilianokokoro.umihi.music.models.UmihiSettings
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.time.Duration

class InnertubeXExtractor : StreamExtractor {
    override val name = "InnertubeX"

    private val httpClient = HttpClient(OkHttp) {
        engine {
            preconfigured = UmihiHttpClient.client
        }
    }

    private val innerTube = InnerTube(httpClient = httpClient)

    private val configStore = RemotePlayerConfigStore(
        httpClient = innerTube.httpClient,
        repository = PlayerConfigRepository.disabled(),
    )

    private val cipher = YouTubeCipherService(
        innerTube.httpClient,
        configStore
    )

    private val extractor = InnerTubeExtractor(
        configParser = YtConfigParserImpl(
            httpClient = innerTube.httpClient,
            innerTube = innerTube,
            remotePlayerConfigStore = configStore,
            cipherService = cipher
        ),
        cipherService = cipher,
        innerTube = innerTube,
    )

    private fun syncAuthSession(settings: UmihiSettings?) {
        val generationBefore = innerTube.sessionSnapshot().generation
        val cookies = settings?.cookies
        val rawCookie = if (cookies != null && cookies.isNotEmpty()) {
            cookies.toRawCookie()
        } else {
            null
        }
        val dataSyncId = if (rawCookie != null) {
            settings?.dataSyncId?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        innerTube.replaceSession(
            cookie = rawCookie,
            visitorData = innerTube.sessionSnapshot().visitorData,
            dataSyncId = dataSyncId,
            authUser = "0", // TODO maybe use the actual user ?
            useLoginForBrowse = false,
            delegatedSessionId = innerTube.sessionSnapshot().delegatedSessionId,
        )

        if (innerTube.sessionSnapshot().generation != generationBefore) {
            printd(
                "[InnerTubeX] Auth session updated: " +
                        "hasCookies=${rawCookie != null}, " +
                        "hasSapCookieAuth=${innerTube.hasSapCookieAuth()}, " +
                        "hasDataSyncId=${dataSyncId != null}"
            )
        }
    }

    override suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration,
        settings: UmihiSettings?,
    ): String {
        syncAuthSession(settings)
        repeat(attempts) { attempt ->
            try {
                val stream = extractor.extract(
                    videoId = id,
                    hints = ContentHints(wantVideo = false),
                    audioQuality = AudioQuality.HIGH,
                )

                if (stream != null) {
                    val audioUrl = stream.audioUrl

                    if (audioUrl.isNotBlank() && isYoutubeUrlValid(audioUrl)) {
                        printd("[InnerTubeX] Resolved stream for $id")
                        return audioUrl
                    }
                }

                throw Exception("Failed to resolve a valid audio stream")
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                printe(
                    "[InnerTubeX] Attempt ${attempt + 1}/$attempts failed for $id: ${ex.message}"
                )

                if (attempt < attempts - 1) {
                    delay(attemptsDelay)
                }
            }
        }

        throw Exception("[InnerTubeX] Failed to extract stream for $id after $attempts attempts")
    }
}
