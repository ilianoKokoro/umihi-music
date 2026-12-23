package ca.ilianokokoro.umihi.music.core.youtube.streams

import ca.ilianokokoro.umihi.music.models.UmihiSettings
import kotlin.time.Duration


interface StreamExtractor {
    val name: String
    suspend fun getStreamFromId(
        id: String,
        attempts: Int,
        attemptsDelay: Duration,
        settings: UmihiSettings? = null,
    ): String
}