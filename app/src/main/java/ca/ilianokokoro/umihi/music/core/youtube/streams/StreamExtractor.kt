package ca.ilianokokoro.umihi.music.core.youtube.streams

import kotlin.time.Duration


interface StreamExtractor {
    val name: String
    suspend fun getStreamFromId(
        id: String, attempts: Int, attemptsDelay: Duration
    ): String
}