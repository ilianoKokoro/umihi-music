package ca.ilianokokoro.umihi.music.youtube.constants

object Urls {

    const val ORIGIN = "https://music.youtube.com"
    const val API_KEY = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"
    const val WATCH_PREFIX = "$ORIGIN/watch?v="
    const val URL_REGEX = """https?://(www\.)?(youtube\.com|youtu\.be|music\.youtube\.com)/\S+"""

    object Browse {
        const val PLAYLIST_BROWSE_ID = "FEmusic_liked_playlists"
    }

    object Innertube {

        private const val BASE = "$ORIGIN/youtubei/v1"

        const val BROWSE = "$BASE/browse?key=$API_KEY&prettyPrint=false"
        const val NEXT = "$BASE/next?key=$API_KEY&prettyPrint=false"
        const val PLAYER = "$BASE/player?prettyPrint=false"

        object Search {
            const val SEARCH = "$BASE/search?prettyPrint=false"
            const val SUGGESTIONS = "$BASE/music/get_search_suggestions?prettyPrint=false"
        }

        object Like {
            const val LIKE = "$BASE/like/like?prettyPrint=false"
            const val UNLIKE = "$BASE/like/removelike?prettyPrint=false"
        }

        object Playlist {
            const val CREATE = "$BASE/playlist/create?key=$API_KEY&prettyPrint=false"
            const val DELETE = "$BASE/playlist/delete?key=$API_KEY&prettyPrint=false"
            const val GET_ADD_TO = "$BASE/playlist/get_add_to_playlist?key=$API_KEY&prettyPrint=false"
            const val EDIT = "$BASE/browse/edit_playlist?key=$API_KEY&prettyPrint=false"
        }
    }
}
