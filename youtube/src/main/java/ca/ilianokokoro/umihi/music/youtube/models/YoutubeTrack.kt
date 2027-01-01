package ca.ilianokokoro.umihi.music.youtube.models

data class YoutubeTrack(
    val youtubeId: String,
    val title: String,
    val artists: String,
    val duration: String = "",
    val thumbnailUrl: String? = null,
    val isExplicit: Boolean = false,
    val isLiked: Boolean? = null,
    val isAvailable: Boolean = true,
    val setVideoId: String? = null,
)
