package ca.ilianokokoro.umihi.music.youtube.models

data class YoutubeAuth(
    val cookies: String = "",
    val dataSyncId: String? = null,
) {
    val cookieMap: Map<String, String> by lazy {
        parseCookieMap(cookies)
    }
}

fun parseCookieMap(cookies: String): Map<String, String> {
    return cookies
        .split(";")
        .mapNotNull { entry ->
            val parts = entry.trim().split("=", limit = 2)
            if (parts.size == 2) {
                parts[0] to parts[1]
            } else {
                null
            }
        }
        .toMap()
}
