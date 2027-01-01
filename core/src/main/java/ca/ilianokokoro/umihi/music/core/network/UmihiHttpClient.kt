package ca.ilianokokoro.umihi.music.core.network

import ca.ilianokokoro.umihi.music.core.constants.Urls
import ca.ilianokokoro.umihi.music.core.constants.UserAgents
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import kotlin.time.Duration.Companion.seconds

object UmihiHttpClient {

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15.seconds)
            .readTimeout(30.seconds)
            .writeTimeout(30.seconds)
            .callTimeout(45.seconds)
            .retryOnConnectionFailure(true)
            .build()
    }

    val ktorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                preconfigured = okHttpClient
            }
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        prettyPrint = false
                    }
                )
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 45_000
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 30_000
            }
            defaultRequest {
                header("User-Agent", UserAgents.DEFAULT_WEB)
                header("X-YouTube-Client-Name", "67")
                header("X-YouTube-Client-Version", "1.20261018.16.00")
                header("Origin", Urls.ORIGIN)
                header("Referer", "${Urls.ORIGIN}/")
            }
        }
    }
}
