package ca.ilianokokoro.umihi.music.youtube.models

data class YoutubeMixPage(
    val songs: List<YoutubeTrack> = emptyList(),
    val continuation: String? = null,
)
