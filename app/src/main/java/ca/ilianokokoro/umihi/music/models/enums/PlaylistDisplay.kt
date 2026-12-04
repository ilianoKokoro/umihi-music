package ca.ilianokokoro.umihi.music.models.enums

enum class PlaylistDisplay {
    CARD,
    LIST;

    fun next(): PlaylistDisplay {
        return entries[(ordinal + 1) % entries.size]
    }
}
