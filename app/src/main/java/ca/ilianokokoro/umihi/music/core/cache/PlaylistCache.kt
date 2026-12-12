package ca.ilianokokoro.umihi.music.core.cache

import ca.ilianokokoro.umihi.music.models.Playlist

object PlaylistCache {

    private const val MAX_SONGS = 6000

    private const val INITIAL_SIZE = 16
    private const val LOAD_FACTOR = 0.75f
    private const val ACCESS_ORDER = true
    private val entries = LinkedHashMap<String, Playlist>(INITIAL_SIZE, LOAD_FACTOR, ACCESS_ORDER)
    private var cachedSongCount = 0

    @Synchronized
    fun get(playlistId: String): Playlist? {
        return entries[playlistId]
    }

    @Synchronized
    fun put(playlist: Playlist) {
        if (playlist.info.id.isBlank()) {
            return
        }
        val previous = entries.put(playlist.info.id, playlist)
        cachedSongCount += playlist.songs.size - (previous?.songs?.size ?: 0)
        evictOverBudget()
    }

    @Synchronized
    fun remove(playlistId: String) {
        val removed = entries.remove(playlistId)
        cachedSongCount -= removed?.songs?.size ?: 0
    }

    @Synchronized
    fun clear() {
        entries.clear()
        cachedSongCount = 0
    }

    private fun evictOverBudget() {
        while (cachedSongCount > MAX_SONGS && entries.size > 1) {
            val oldest = entries.entries.iterator()
            val entry = oldest.next()
            oldest.remove()
            cachedSongCount -= entry.value.songs.size
        }
    }
}
