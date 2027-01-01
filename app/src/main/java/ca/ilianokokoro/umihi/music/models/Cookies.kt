package ca.ilianokokoro.umihi.music.models

import androidx.compose.runtime.Immutable
import ca.ilianokokoro.umihi.music.youtube.models.parseCookieMap


@Immutable
data class Cookies(val raw: String = String()) {
    val data: Map<String, String> by lazy {
        parseCookieMap(raw)
    }


    fun isEmpty(): Boolean {
        return raw.isBlank()
    }

    fun isNotEmpty(): Boolean {
        return !isEmpty()
    }

    fun toRawCookie(): String = raw
}