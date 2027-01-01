package ca.ilianokokoro.umihi.music.core.models

data class CoreTrack(
    val youtubeId: String,
    val title: String,
    val artists: String,
    val duration: String = "",
    val thumbnailUrl: String? = null,
    val isExplicit: Boolean = false,
    val isLiked: Boolean = false,
    val isAvailable: Boolean = true,
    val setVideoId: String? = null,
)
