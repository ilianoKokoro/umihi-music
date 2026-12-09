package ca.ilianokokoro.umihi.music.core

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

object Constants {
    const val BETA_SUFFIX = "-beta"

    object Url {
        const val DISCORD_INVITE = "https://discord.gg/mSPeHS5cF6"

        object Github {
            const val REPO = "https://github.com/ilianoKokoro/umihi-music"

            object Beta {
                const val API =
                    "https://api.github.com/repos/ilianoKokoro/umihi-music/releases/tags/beta"
                const val DOWNLOAD =
                    "${REPO}/releases/download/beta/UmihiMusic.apk"
            }

            object Release {
                const val API =
                    "https://api.github.com/repos/ilianoKokoro/umihi-music/releases/latest"
                const val DOWNLOAD =
                    "${REPO}/releases/latest/download/UmihiMusic.apk"

            }
        }
    }

    object Downloads {
        const val MAX_CONCURRENT_DOWNLOADS = 8
        const val DIRECTORY = "downloads"
        const val THUMBNAILS_FOLDER = "thumbnails_downloads"
        const val AUDIO_FILES_FOLDER = "audio_files_downloads"
        const val DOWNLOADED_PLAYLIST_ID = "_downloaded_"

        const val UPDATE_APK = "update.apk"
    }

    object Locale {
        object Special {
            const val CODE = "eo"
            const val CLICK_QUANTITY = 25

        }
    }

    object Ui {
        object MiniPlayer {
            val HEIGHT = 70.dp
        }

        val SCROLLABLE_BOTTOM_PADDING = 300.dp
        const val WEAROS_MAX_IMAGE_SIZE = 720

        object Player {
            object SleepTimer {
                const val DEFAULT_VALUE = 20
                const val STEP_VALUE = 5
                const val STEP_AMOUNT = 40

            }
        }

        object SongItems {
            val IMAGE_SIZE = 60.dp
            val ITEM_HEIGHT = 74.dp
            val CORNER_RADIUS = RoundedCornerShape(16.dp)
            val TITLE_LINE_HEIGHT = 1.1.em
            val PADDING = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        }
    }

    object Animation {
        const val NAVIGATION_DURATION = 200
        const val IMAGE_FADE_DURATION = 200
    }

    object Auth {
        const val START_URL =
            "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Ddesktop%26hl%3Den%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F%26feature%3D__FEATURE__&hl=en"
        const val END_URL =
            "https://music.youtube.com/"
    }

    object Datastore {
        const val NAME = "umihi-mobile"
        const val COOKIES_KEY = "cookies"
        const val UPDATE_CHANNEL_KEY = "update-channel"
        const val DATA_SYNC_ID = "data-sync-id"
        const val USE_SPECIAL_LANGUAGE = "use-special-language"
        const val USE_AUDIO_OFFLOAD = "use-audio-offload"
        const val KEEP_SCREEN_ON = "keep-screen-on"
        const val AUTO_UPDATE = "auto-update"
        const val SEND_PLAYBACK_DATA = "send-playback-data"
        const val DOWNLOAD_ON_METERED = "download-on-metered"
        const val OFFLINE_MODE = "offline-mode"
        const val EXOPLAYER_CACHE_SIZE_KEY = "exoplayer-cache-size"
        const val THUMBNAIL_CACHE_SIZE_KEY = "thumbnail-cache-size"
        const val APP_VOLUME_KEY = "app-volume"
        const val THEME_MODE_KEY = "theme-mode"
        const val DOWNLOAD_LOCATION = "download-location"
        const val PLAYLIST_DISPLAY = "playlist-display"
        const val RECENT_SONGS = "recent-songs"
    }

    object RecentSongs {
        const val MAX_SIZE = 15
    }

    object Database {
        const val NAME = "umihi-music"
        const val VERSION = 15
        const val SONGS_TABLE = "songs"
        const val PLAYLISTS_TABLE = "playlists"
        const val VERSIONS_TABLE = "versions"
    }

    object ExoPlayer {
        val AUDIO_MIME_MAP = mapOf(
            // AAC
            "audio/mp4a-latm" to "aac",
            "audio/aac" to "aac",
            "audio/x-aac" to "aac",
            "audio/vnd.dolby.heaac.1" to "aac",
            "audio/vnd.dolby.heaac.2" to "aac",

            // MP3
            "audio/mpeg" to "mp3",

            // M4A / MP4 audio
            "audio/mp4" to "m4a",
            "audio/x-m4a" to "m4a",

            // FLAC
            "audio/flac" to "flac",
            "audio/x-flac" to "flac",

            // Opus
            "audio/opus" to "opus",

            // Ogg
            "audio/ogg" to "ogg",
            "audio/vorbis" to "ogg",

            // WAV / PCM
            "audio/wav" to "wav",
            "audio/x-wav" to "wav",
            "audio/vnd.wave" to "wav",
            "audio/raw" to "wav",

            // ALAC
            "audio/alac" to "alac",
            "audio/x-alac" to "alac",

            // Dolby
            "audio/ac3" to "ac3",
            "audio/eac3" to "eac3",
            "audio/eac3-joc" to "eac3",
            "audio/true-hd" to "thd",

            // DTS
            "audio/vnd.dts" to "dts",
            "audio/vnd.dts.hd" to "dtshd",

            // WebM
            "audio/webm" to "webm",

            // AMR
            "audio/amr" to "amr",
            "audio/amr-wb" to "awb",

            // 3GPP
            "audio/3gpp" to "3gp",
            "audio/3gpp2" to "3g2",

            // Windows Media Audio
            "audio/x-ms-wma" to "wma",

            // AIFF
            "audio/x-aiff" to "aif",

            // Misc legacy codecs
            "audio/evrc" to "evrc",
            "audio/qcelp" to "qcp",
            "audio/x-ima-adpcm" to "ima",
        )

        object Library {
            const val ROOT_ID = "root"
            const val PLAYLIST_ROOT = "root_playlist"
            const val PLAYLIST_PREFIX = "playlist:"
            const val PLAY_PLAYLIST_PREFIX = "action_play_playlist_"
            const val SHUFFLE_PLAYLIST_PREFIX = "action_shuffle_playlist_"
        }

        object SongMetadata {
            const val DURATION = "duration"
            const val UID = "uid"
            const val PLAYABLE = "playable"
        }
    }

    object Cache {
        object Audio {
            const val DIRECTORY = "umihi-music-exoplayer"
            const val DEFAULT_SIZE_MB = 500
            const val MIN_SIZE_MB = 100
            const val MAX_SIZE_MB = 2000
            const val STEP_MB = 100
        }

        object Thumbnail {
            const val DEFAULT_SIZE_MB = 60
            const val MIN_SIZE_MB = 20
            const val MAX_SIZE_MB = 500
            const val STEP_MB = 20
        }
    }

    object Player {
        const val PROGRESS_UPDATE_DELAY = 150
        const val IMAGE_TRANSITION_DELAY = 200
        const val LYRICS_TRANSITION_DURATION = 300
        const val PRELOAD_DURATION = 5_000_000L
        const val MIX_LOAD_MORE_THRESHOLD = 10
        val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

        object Tracking {
            const val WATCHTIME_INTERVAL_MS = 15_000L
            const val WATCHTIME_ADVANCE_SEC = 20f
            const val POSITION_TOLERANCE_SEC = 1.5f
        }

        object Volume {
            const val MIN_PERCENT = 0
            const val MAX_PERCENT = 200
            const val DEFAULT_PERCENT = 100
            const val BOOST_THRESHOLD = 100
            val PRESETS = listOf(0, 50, 100, 150, 200)
        }
    }

    object YoutubeApi {
        const val URL_REGEX =
            """https?://(www\.)?(youtube\.com|youtu\.be|music\.youtube\.com)/\S+"""
        const val RETRY_COUNT = 3
        const val RETRY_DELAY = 1000
        const val SOFT_TRIES_PER_CLIENT = 2
        const val HARD_TRIES_PER_CLIENT = 5
        const val YOUTUBE_URL_PREFIX = "https://www.youtube.com/watch?v="
        const val ORIGIN = "https://music.youtube.com"
        const val API_KEY = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"
        const val USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"

        object Browse {
            const val URL = "${ORIGIN}/youtubei/v1/browse?key=${API_KEY}&prettyPrint=false"
            const val PLAYLIST_BROWSE_ID = "FEmusic_liked_playlists"

            // Disabled as it was causing issues
//            object Fields {
//                const val PLAYLISTS =
//                    "contents.singleColumnBrowseResultsRenderer.tabs," +
//                    "contents.twoColumnBrowseResultsRenderer.tabs"
//
//                const val PLAYLISTS_CONTINUATION =
//                    "continuationContents.gridContinuation," +
//                    "continuationContents.musicLibraryContinuation"
//
//                const val SONGS =
//                    "contents.twoColumnBrowseResultsRenderer" +
//                        ".secondaryContents.sectionListRenderer.contents," +
//                    "contents.singleColumnBrowseResultsRenderer" +
//                        ".tabs.tabRenderer.content.sectionListRenderer.contents"
//
//                const val SONGS_CONTINUATION = "onResponseReceivedActions"
//            }
        }

        object Client {
            val WEB_REMIX = buildJsonObject {
                put("clientName", JsonPrimitive("WEB_REMIX"))
                put("clientVersion", JsonPrimitive("1.20261018.16.00"))
                put("xClientName", JsonPrimitive("67"))
                put("userAgent", JsonPrimitive(USER_AGENT))
                put("platform", JsonPrimitive("DESKTOP"))
            }

            val ANDROID = buildJsonObject {
                put("clientName", JsonPrimitive("ANDROID"))
                put("clientVersion", JsonPrimitive("20.10.38"))
                put("androidSdkVersion", JsonPrimitive(34))
                put("xClientName", JsonPrimitive("3"))
                put(
                    "userAgent",
                    JsonPrimitive("com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip")
                )
            }

            val VISION_OS = buildJsonObject {
                put("clientName", JsonPrimitive("VISIONOS"))
                put("clientVersion", JsonPrimitive("0.1"))
                put("xClientName", JsonPrimitive("101"))
                put(
                    "userAgent",
                    JsonPrimitive("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15")
                )
                put("osName", JsonPrimitive("visionOS"))
                put("osVersion", JsonPrimitive("1.3.21O771"))
                put("deviceMake", JsonPrimitive("Apple"))
                put("deviceModel", JsonPrimitive("RealityDevice14,1"))
                put("platform", JsonPrimitive("DESKTOP"))
            }

            val FALLBACK_ORDER = listOf(
                VISION_OS
            )

            val TRACKING_FALLBACK_ORDER = listOf(
                WEB_REMIX,
                ANDROID,
            )
        }

        object Create {
            const val URL = "${ORIGIN}/youtubei/v1/playlist/create?key=${API_KEY}&prettyPrint=false"
        }


        object Delete {
            const val URL = "${ORIGIN}/youtubei/v1/playlist/delete?key=${API_KEY}&prettyPrint=false"
        }

        object GetAddToPlaylist {
            const val URL =
                "${ORIGIN}/youtubei/v1/playlist/get_add_to_playlist?key=${API_KEY}&prettyPrint=false"
        }

        object Edit {
            const val URL =
                "${ORIGIN}/youtubei/v1/browse/edit_playlist?key=${API_KEY}&prettyPrint=false"
        }

        object PlayerInfo {
            const val URL =
                "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"


            // Disabled as it was causing issues
            //            object Fields {
//                const val SONG_INFO =
//                    "videoDetails.videoId,videoDetails.title,videoDetails.author,videoDetails.lengthSeconds," +
//                            "videoDetails.thumbnail.thumbnails,microformat.microformatDataRenderer.familySafe"
//
//                const val TRACKING =
//                    "playbackTracking.videostatsPlaybackUrl.baseUrl," +
//                            "playbackTracking.videostatsWatchtimeUrl.baseUrl"
//
//                const val STREAM =
//                    "responseContext.visitorData,playabilityStatus.status,playabilityStatus.reason," +
//                            "streamingData.adaptiveFormats.url,streamingData.adaptiveFormats.mimeType," +
//                            "streamingData.adaptiveFormats.bitrate"
//            }
        }

        object Like {
            const val LIKE_URL = "${ORIGIN}/youtubei/v1/like/like?prettyPrint=false"
            const val REMOVE_LIKE_URL = "${ORIGIN}/youtubei/v1/like/removelike?prettyPrint=false"
        }

        object Search {
            const val URL = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false"
            const val FILTER = "EgWKAQIIAWoSEAMQBBAQEAUQFRAKEAkQERAO"
        }

        object Next {
            const val URL = "${ORIGIN}/youtubei/v1/next?key=${API_KEY}&prettyPrint=false"
        }

        object SearchAutocomplete {
            const val URL =
                "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false"
        }

    }
}
