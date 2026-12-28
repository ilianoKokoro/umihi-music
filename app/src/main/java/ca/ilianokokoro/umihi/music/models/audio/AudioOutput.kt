package ca.ilianokokoro.umihi.music.models.audio

data class AudioOutput(
    val id: String,
    val name: String,
    val type: AudioOutputType,
    val isActive: Boolean,
)