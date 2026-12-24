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
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlin.time.Duration

class InnertubeXExtractor : StreamExtractor {
    override val name = "InnertubeX"

    private val defaultHints = ContentHints(
        wantVideo = false,
    )

    // Keep up to date with
    // https://github.com/MetrolistGroup/innertubex/blob/main/src/commonMain/kotlin/com/metrolist/innertubex/extraction/strategy/PlaybackClientCatalog.kt
    private val ageRestrictedHints = listOf(
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "TVHTML5_DOWNGRADED",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "ANDROID_VR_NO_AUTH",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "ANDROID_VR_1_61_48",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "MWEB",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "MWEB_SABR",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "WEB_SABR",
        ),
        ContentHints(
            wantVideo = false,
            isAgeRestricted = true,
            playbackClientOverrideId = "TVHTML5_SAMSUNG",
        ),
    )

    private val httpClient = HttpClient(OkHttp) {
        engine {
            preconfigured = UmihiHttpClient.client
        }
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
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

    override suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration,
        settings: UmihiSettings?,
    ): String {
        syncAuthSession(settings)
        repeat(attempts) { attempt ->
            try {
                val audioUrl = resolveStream(id)

                if (audioUrl != null) {
                    printd("[InnerTubeX] Resolved stream for $id")
                    return audioUrl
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

    private suspend fun resolveStream(id: String): String? {
        try {
            val defaultStream = resolveStreamWithHint(id, defaultHints)
            if (defaultStream != null) {
                return defaultStream
            }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            printd("[InnerTubeX] Default extraction failed for $id: ${ex.message}. Trying age-restricted fallbacks...")
        }

        var lastFailure: Throwable? = null
        for (hints in ageRestrictedHints) {
            try {
                val fallbackStream = resolveStreamWithHint(id, hints)
                if (fallbackStream != null) {
                    return fallbackStream
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                lastFailure = ex
                printd(
                    "[InnerTubeX] Fallback hint (${hints.playbackClientOverrideId ?: "AUTO"}) failed for $id: ${ex.message}"
                )
            }
        }

        if (lastFailure != null) {
            throw lastFailure
        }

        return null
    }

    private suspend fun resolveStreamWithHint(
        id: String,
        hints: ContentHints = defaultHints,
    ): String? {
        val stream = extractor.extract(
            videoId = id,
            hints = hints,
            audioQuality = AudioQuality.HIGH,
        ) ?: return null
        return stream.audioUrl.takeIf { it.isNotBlank() && isYoutubeUrlValid(it) }
    }

    private fun syncAuthSession(settings: UmihiSettings?) {
        val currentSnapshot = innerTube.sessionSnapshot()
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

        if (currentSnapshot.cookie != rawCookie || currentSnapshot.dataSyncId != dataSyncId) {
            innerTube.replaceSession(
                cookie = rawCookie,
                visitorData = currentSnapshot.visitorData,
                dataSyncId = dataSyncId,
                authUser = "0", // TODO maybe use the actual user ?
                useLoginForBrowse = false,
                delegatedSessionId = currentSnapshot.delegatedSessionId,
            )

            printd(
                "[InnerTubeX] Auth session updated: " +
                        "hasCookies=${rawCookie != null}, " +
                        "hasSapCookieAuth=${innerTube.hasSapCookieAuth()}, " +
                        "hasDataSyncId=${dataSyncId != null}"
            )
        }
    }


}
