package ca.ilianokokoro.umihi.music.youtube

import ca.ilianokokoro.umihi.music.youtube.constants.Clients
import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeAuth
import ca.ilianokokoro.umihi.music.youtube.network.UmihiHttpClient
import ca.ilianokokoro.umihi.music.youtube.network.postPlayer
import ca.ilianokokoro.umihi.music.youtube.network.postYoutubeEmpty
import ca.ilianokokoro.umihi.music.youtube.parsing.getClientName
import ca.ilianokokoro.umihi.music.youtube.parsing.safeObject
import io.ktor.http.URLBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

object YoutubeStatsTracker {

    private data class PlaybackTrackingUrls(
        val playbackUrl: String?,
        val watchtimeUrl: String?,
        val clientName: String,
    )

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + exceptionHandler)

    @Volatile
    private var resolveJob: Job? = null

    @Volatile
    private var trackingJob: Job? = null

    fun stopPlaybackTracking() {
        resolveJob?.cancel()
        resolveJob = null
        trackingJob?.cancel()
        trackingJob = null
    }

    fun onPlaybackStarted(
        videoId: String,
        auth: YoutubeAuth,
        sendPlaybackData: Boolean,
        positionProvider: suspend () -> Pair<Float, Float>?,
    ) {
        stopPlaybackTracking()

        if (!sendPlaybackData || auth.cookies.isBlank()) {
            return
        }

        resolveJob = scope.launch {
            try {
                val trackingUrls = resolveTrackingUrls(videoId, auth) ?: run {
                    return@launch
                }

                if (!isActive) {
                    return@launch
                }

                val referrer = "${Urls.ORIGIN}/watch?v=$videoId"

                startPlaybackTracking(
                    playbackUrl = trackingUrls.playbackUrl!!,
                    watchtimeUrl = trackingUrls.watchtimeUrl!!,
                    clientName = trackingUrls.clientName,
                    auth = auth,
                    playlistId = null,
                    referrer = referrer,
                    positionProvider = positionProvider,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun resolveTrackingUrls(
        videoId: String,
        auth: YoutubeAuth,
    ): PlaybackTrackingUrls? {
        for (client in Clients.TRACKING_FALLBACK_ORDER) {
            val clientName = client.getClientName()

            val playerResponse = try {
                UmihiHttpClient.ktorClient.postPlayer(
                    videoId = videoId,
                    auth = auth,
                    client = client,
                    visitorData = null,
                    includePlaybackContext = true,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                continue
            }

            if (!currentCoroutineContext().isActive) {
                return null
            }

            val trackingUrls = extractTrackingUrls(playerResponse, clientName)
            if (trackingUrls.playbackUrl != null && trackingUrls.watchtimeUrl != null) {
                return trackingUrls
            }
        }

        return null
    }

    private fun startPlaybackTracking(
        playbackUrl: String,
        watchtimeUrl: String,
        clientName: String,
        auth: YoutubeAuth,
        playlistId: String?,
        referrer: String?,
        positionProvider: suspend () -> Pair<Float, Float>?,
    ) {
        stopPlaybackTracking()

        val cpn = generateCpn()

        scope.launch {
            sendInitPlayback(
                baseUrl = playbackUrl,
                cpn = cpn,
                clientName = clientName,
                auth = auth,
                playlistId = playlistId,
                referrer = referrer,
            )
        }

        trackingJob = scope.launch {
            var lastReportedPosition = 0f

            while (isActive) {
                delay(15_000L.milliseconds)

                val (posSec, durSec) = positionProvider() ?: continue

                if (posSec >= lastReportedPosition + 1.5f) {
                    val nextCheckpoint = posSec + 20f

                    if (nextCheckpoint < durSec) {
                        val st = lastReportedPosition.formatDecimal()
                        val et = posSec.formatDecimal()

                        sendWatchtimeUpdate(
                            baseUrl = watchtimeUrl,
                            cpn = cpn,
                            clientName = clientName,
                            st = st,
                            et = et,
                            auth = auth,
                            playlistId = playlistId,
                            referrer = referrer,
                        )

                        lastReportedPosition = posSec
                    } else {
                        sendWatchtimeComplete(
                            baseUrl = watchtimeUrl,
                            cpn = cpn,
                            clientName = clientName,
                            durationSeconds = durSec,
                            auth = auth,
                            playlistId = playlistId,
                            referrer = referrer,
                        )

                        stopPlaybackTracking()
                    }
                }
            }
        }
    }

    private fun extractTrackingUrls(
        jsonString: String,
        clientName: String,
    ): PlaybackTrackingUrls {
        return try {
            val root = Json.parseToJsonElement(jsonString).safeObject()
            val tracking = root?.get("playbackTracking")?.safeObject()

            if (tracking == null) {
                return PlaybackTrackingUrls(null, null, clientName)
            }

            val playback = tracking["videostatsPlaybackUrl"]
                ?.safeObject()
                ?.get("baseUrl")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }

            val watchtime = tracking["videostatsWatchtimeUrl"]
                ?.safeObject()
                ?.get("baseUrl")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }

            PlaybackTrackingUrls(playback, watchtime, clientName)
        } catch (_: Exception) {
            PlaybackTrackingUrls(null, null, clientName)
        }
    }

    private suspend fun sendInitPlayback(
        baseUrl: String,
        cpn: String,
        clientName: String,
        auth: YoutubeAuth,
        playlistId: String? = null,
        referrer: String? = null,
    ): Int? {
        if (auth.cookies.isBlank()) {
            return null
        }

        return withContext(Dispatchers.IO) {
            val url = buildUrl(
                baseUrl = baseUrl,
                cpn = cpn,
                clientName = clientName,
                playlistId = playlistId,
                referrer = referrer,
            ) ?: return@withContext null

            executeRequest(url, auth)
        }
    }

    private suspend fun sendWatchtimeUpdate(
        baseUrl: String,
        cpn: String,
        clientName: String,
        st: String,
        et: String,
        auth: YoutubeAuth,
        playlistId: String? = null,
        referrer: String? = null,
    ): Int? {
        if (auth.cookies.isBlank()) {
            return null
        }

        return withContext(Dispatchers.IO) {
            val url = buildUrl(
                baseUrl = baseUrl,
                cpn = cpn,
                clientName = clientName,
                playlistId = playlistId,
                referrer = referrer,
                st = st,
                et = et,
            ) ?: return@withContext null

            executeRequest(url, auth)
        }
    }

    private suspend fun sendWatchtimeComplete(
        baseUrl: String,
        cpn: String,
        clientName: String,
        durationSeconds: Float,
        auth: YoutubeAuth,
        playlistId: String? = null,
        referrer: String? = null,
    ): Int? {
        val durationStr = durationSeconds.formatDecimal()
        return sendWatchtimeUpdate(
            baseUrl = baseUrl,
            cpn = cpn,
            clientName = clientName,
            st = durationStr,
            et = durationStr,
            auth = auth,
            playlistId = playlistId,
            referrer = referrer,
        )
    }

    private fun buildUrl(
        baseUrl: String,
        cpn: String,
        clientName: String,
        playlistId: String?,
        referrer: String?,
        st: String? = null,
        et: String? = null,
    ): String? {

        return try {
            URLBuilder(baseUrl).apply {
                parameters.append("cpn", cpn)
                parameters.append("ver", "2")
                parameters.append("c", clientName)
                playlistId?.let { parameters.append("list", it) }
                referrer?.let { parameters.append("referrer", it) }
                st?.let { parameters.append("st", it) }
                et?.let { parameters.append("et", it) }
            }.buildString()
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun executeRequest(url: String, auth: YoutubeAuth): Int? {
        return try {
            UmihiHttpClient.ktorClient
                .postYoutubeEmpty(url, auth)
                .status
                .value
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun Float.formatDecimal(): String {
        val scaled = (this * 100).roundToLong()
        val sign = if (scaled < 0) {
            "-"
        } else {
            ""
        }
        val absolute = abs(scaled)
        val whole = absolute / 100
        val fraction = (absolute % 100).toInt()

        return "$sign$whole.${fraction.toString().padStart(2, '0')}"
    }

    private fun generateCpn(): String = buildString {
        repeat(16) {
            append(CPN_CHARS[Random.nextInt(CPN_CHARS.length)])
        }
    }

    private const val CPN_CHARS =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"
}
