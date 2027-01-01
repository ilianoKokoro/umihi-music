package ca.ilianokokoro.umihi.music.youtube.models

data class YoutubeAddToPlaylistOption(
    val playlistId: String,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val containsSong: Boolean = false,
)
