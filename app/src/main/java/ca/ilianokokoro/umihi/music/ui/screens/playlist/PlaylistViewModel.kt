package ca.ilianokokoro.umihi.music.ui.screens.playlist


import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.work.WorkInfo
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.core.ApiResult
import ca.ilianokokoro.umihi.music.core.cache.PlaylistCache
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printd
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper.printe
import ca.ilianokokoro.umihi.music.core.managers.PlayerManager
import ca.ilianokokoro.umihi.music.data.database.AppDatabase
import ca.ilianokokoro.umihi.music.data.repositories.DatastoreRepository
import ca.ilianokokoro.umihi.music.data.repositories.DownloadRepository
import ca.ilianokokoro.umihi.music.data.repositories.PlaylistRepository
import ca.ilianokokoro.umihi.music.models.Playlist
import ca.ilianokokoro.umihi.music.models.PlaylistInfo
import ca.ilianokokoro.umihi.music.models.PlaylistType
import ca.ilianokokoro.umihi.music.models.Song
import ca.ilianokokoro.umihi.music.ui.navigation.viewmodels.SharedViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.Uuid

class PlaylistViewModel(
    private val playlistInfo: PlaylistInfo,
    private val sharedViewModel: SharedViewModel,
    private val application: Application
) :
    AndroidViewModel(application) {

    private val cachedPlaylist = PlaylistCache.get(playlistInfo.id)

    private val _uiState = MutableStateFlow(
        PlaylistState(
            screenState = cachedPlaylist?.let { cached ->
                ScreenState.Success(cached)
            } ?: ScreenState.Loading(playlistInfo),
            isFullyLoaded = cachedPlaylist != null
        )
    )
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var fullLoadCompletion: CompletableDeferred<Playlist?>? = null

    val isUserEditablePlaylist: Boolean
        get() = playlistInfo.type == PlaylistType.CREATED_BY_USER

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun showSearch() {
        _uiState.update { it.copy(showingSearch = true) }
    }

    fun hideSearch() {
        _uiState.update { it.copy(showingSearch = false, searchQuery = "") }
    }

    fun setOptionsExtended(extended: Boolean) {
        _uiState.update { it.copy(optionsExtended = extended) }
    }

    private val playlistRepository = PlaylistRepository(application)
    private val localPlaylistRepository = AppDatabase.getInstance(application).playlistRepository()
    private val datastoreRepository = DatastoreRepository(application)
    private val downloadRepository = DownloadRepository(application)

    init {
        observeSongDownloads()
        observeLoginState()
        startPlaylistLoad()
        viewModelScope.launch {
            // Waits for the first load so the download job has a playlist to look up.
            uiState.first { it.isFullyLoaded || it.screenState is ScreenState.Error }
            // downloadPlaylistIfNeeded() Disabled for now (TODO : just make it silent)
            observerDownloadJob()
        }
    }

    private fun observeLoginState() {
        viewModelScope.launch {
            datastoreRepository.cookies.collect { cookies ->
                _uiState.update { it.copy(isLoggedIn = cookies.isNotEmpty()) }
            }
        }
    }

    private fun observeSongDownloads() {
        viewModelScope.launch {
            localPlaylistRepository.observePlaylistById(playlistInfo.id).collect { localPlaylist ->
                if (localPlaylist == null || !_uiState.value.isFullyLoaded) {
                    return@collect
                }

                _uiState.update { currentState ->
                    val screenState = currentState.screenState
                    if (screenState is ScreenState.Success) {
                        currentState.copy(
                            screenState = screenState.copy(
                                playlist = updatePlaylistFrom(
                                    screenState.playlist,
                                    localPlaylist
                                )
                            )
                        )
                    } else {
                        currentState
                    }
                }
                (_uiState.value.screenState as? ScreenState.Success)?.playlist?.let(
                    PlaylistCache::put
                )
            }

        }
    }

    suspend fun observerDownloadJob() {
        val playlist = getPlaylist() ?: return
        val existingJobFlow = downloadRepository.getExistingJobFlow(playlist)

        existingJobFlow.collect { workInfos ->
            val workInfo = workInfos.firstOrNull() ?: return@collect

            _uiState.update {
                it.copy(
                    isDownloading =
                        workInfo.state == WorkInfo.State.ENQUEUED ||
                                workInfo.state == WorkInfo.State.RUNNING ||
                                workInfo.state == WorkInfo.State.BLOCKED
                )
            }

            when (workInfo.state) {
                WorkInfo.State.SUCCEEDED -> {
                    printd("Download finished for ${playlist.info.title}")
                }

                WorkInfo.State.FAILED,
                WorkInfo.State.CANCELLED -> {
                    printd("Download failed or cancelled for ${playlist.info.title}")
                }

                else -> {}
            }
        }
    }

    fun refreshPlaylistInfo() {
        startPlaylistLoad(refreshing = true)
    }

    fun getPlaylistInfo() {
        startPlaylistLoad()
    }

    private fun startPlaylistLoad(refreshing: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (refreshing) {
                _uiState.update { it.copy(isRefreshing = true) }
            }
            try {
                getPlaylistInfoAsync()
            } finally {
                if (refreshing) {
                    _uiState.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun playPlaylist(startingSong: Song? = null) {
        val playlist = getPlaylist() ?: return
        PlayerManager.playPlaylist(
            playlistInfo = playlist.info,
            startIndex = startingSong?.let { song -> playlist.songs.indexOf(song) } ?: 0,
            awaitFullPlaylist = { awaitLoadedPlaylist() }
        )
    }

    fun shufflePlaylist() {
        val playlist = getPlaylist() ?: return
        PlayerManager.playPlaylist(
            playlistInfo = playlist.info,
            shuffle = true,
            awaitFullPlaylist = { awaitLoadedPlaylist() }
        )
    }

    private suspend fun awaitLoadedPlaylist(): Playlist? {
        if (_uiState.value.isFullyLoaded) {
            return getPlaylist()
        }
        return fullLoadCompletion?.await()
    }

    override fun onCleared() {
        // Unblocks playback waiting on the load when the screen goes away.
        fullLoadCompletion?.complete(null)
        super.onCleared()
    }

    fun downloadPlaylist() {
        if (!_uiState.value.isFullyLoaded) {
            return
        }
        val playlist = getPlaylist() ?: return
        viewModelScope.launch {
            if (playlist.downloaded) {
                return@launch
            }

            val settings = datastoreRepository.getSettings()
            downloadRepository.downloadPlaylist(playlist, settings.downloadOnMetered)
        }
    }

    private fun downloadPlaylistIfNeeded() {
        viewModelScope.launch {
            val localPlaylist = localPlaylistRepository
                .getPlaylistById(playlistInfo.id)
                ?: return@launch
            if (localPlaylist.info.shouldBeDownloaded && localPlaylist.songs.any { !it.downloaded }) {
                downloadPlaylist()
            }
        }
    }

    fun deletePlaylist(onBack: () -> Unit) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                if (settings.cookies.isEmpty()) {
                    throw Exception(application.getString(R.string.failed_get_to_login_cookies))
                }

                playlistRepository.delete(playlistInfo, settings)
                    .collect { apiResult ->
                        _uiState.update { _ ->
                            _uiState.value.copy(
                                screenState = when (apiResult) {
                                    is ApiResult.Error -> {
                                        ScreenState.Error(Exception(application.getString(R.string.failed_delete_playlist)))
                                    }

                                    ApiResult.Loading -> ScreenState.Loading(playlistInfo)
                                    is ApiResult.Success -> {
                                        onBack()
                                        PlaylistCache.remove(playlistInfo.id)
                                        sharedViewModel.markPlaylistDeleted(
                                            playlistInfo
                                        )
                                        ScreenState.Success(Playlist(PlaylistInfo()))
                                    }
                                }
                            )
                        }
                    }

            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
                _uiState.update {
                    _uiState.value.copy(
                        screenState = ScreenState.Error(ex)
                    )
                }
            }
        }
    }

    fun deleteSongDownload(song: Song) {
        if (!song.downloaded || !_uiState.value.isFullyLoaded) {
            return
        }
        viewModelScope.launch {
            downloadRepository.deleteSong(song)
        }
    }

    fun removeFromLibrary(onBack: () -> Unit) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                if (settings.cookies.isEmpty()) {
                    throw Exception(application.getString(R.string.failed_get_to_login_cookies))
                }

                playlistRepository.removeFromLibrary(playlistInfo, settings)
                    .collect { apiResult ->
                        _uiState.update { _ ->
                            _uiState.value.copy(
                                screenState = when (apiResult) {
                                    is ApiResult.Error -> {
                                        ScreenState.Error(Exception(application.getString(R.string.failed_remove_from_library)))
                                    }

                                    ApiResult.Loading -> ScreenState.Loading(playlistInfo)
                                    is ApiResult.Success -> {
                                        onBack()
                                        PlaylistCache.remove(playlistInfo.id)
                                        sharedViewModel.markPlaylistDeleted(
                                            playlistInfo
                                        )
                                        ScreenState.Success(Playlist(PlaylistInfo()))
                                    }
                                }
                            )
                        }
                    }

            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
                _uiState.update {
                    _uiState.value.copy(
                        screenState = ScreenState.Error(ex)
                    )
                }
            }
        }
    }

    fun deleteLocalPlaylist(context: Context) {
        val playlist = getPlaylist() ?: return
        viewModelScope.launch {
            downloadRepository.deletePlaylist(context, playlist)
            startPlaylistLoad()
        }
    }

    fun unhidePlaylist() {
        val info = getCurrentPlaylistInfo() ?: return

        viewModelScope.launch {
            playlistRepository.unhidePlaylist(info).collect { result ->
                if (result is ApiResult.Success) {
                    sharedViewModel.requestPlaylistRefresh()
                    startPlaylistLoad()
                }
            }
        }
    }

    fun hidePlaylist(onBack: () -> Unit) {
        val info = getCurrentPlaylistInfo() ?: return

        viewModelScope.launch {
            playlistRepository.hidePlaylist(info).collect { result ->
                if (result is ApiResult.Success) {
                    onBack()
                    PlaylistCache.remove(info.id)
                    sharedViewModel.requestPlaylistRefresh()
                }
            }
        }
    }

    fun cancelDownload() {
        if (!uiState.value.isDownloading) {
            return
        }
        val playlist = getPlaylist() ?: return
        viewModelScope.launch {
            downloadRepository.cancelPlaylistDownload(playlist)
        }
    }


    fun downloadSong(song: Song) {
        if (!_uiState.value.isFullyLoaded || song.downloaded) {
            return
        }
        val playlist = getPlaylist() ?: return
        viewModelScope.launch {
            val settings = datastoreRepository.getSettings()
            downloadRepository.downloadSong(playlist, song, settings.downloadOnMetered)
        }
    }

    fun removeSongFromPlaylist(song: Song) {
        removeSongLocally(song)
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                if (settings.cookies.isEmpty()) {
                    throw Exception(application.getString(R.string.failed_get_to_login_cookies))
                }

                val result = playlistRepository.toggleSongInPlaylist(
                    playlistId = playlistInfo.id,
                    song = song,
                    settings = settings,
                    currentlyContains = true,
                ).firstOrNull { it is ApiResult.Success }

                if (result == null) {
                    throw Exception(application.getString(R.string.failed_remove_song_from_playlist))
                }

                sharedViewModel.requestPlaylistRefresh()
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
                _uiState.update { currentState ->
                    currentState.copy(screenState = ScreenState.Error(ex))
                }
            }
        }
    }

    private fun removeSongLocally(song: Song) {
        _uiState.update { currentState ->
            val screenState = currentState.screenState
            if (screenState is ScreenState.Success) {
                currentState.copy(
                    screenState = screenState.copy(
                        playlist = screenState.playlist.copy(
                            songs = screenState.playlist.songs.filterNot { it.uid == song.uid }
                        )
                    )
                )
            } else {
                currentState
            }
        }
        val currentState = _uiState.value
        if (currentState.isFullyLoaded) {
            (currentState.screenState as? ScreenState.Success)?.playlist?.let(PlaylistCache::put)
        }
    }

    private suspend fun getPlaylistInfoAsync() {
        val completion = CompletableDeferred<Playlist?>()
        fullLoadCompletion = completion

        try {
            val settings = datastoreRepository.getSettings()

            _uiState.update { currentState ->
                currentState.copy(
                    isLoggedIn = settings.cookies.isNotEmpty()
                )
            }

            playlistRepository.retrieveOne(
                playlist = Playlist(playlistInfo),
                settings = settings,
                onPage = ::onSongsPageLoaded
            ).collect { apiResult ->
                _uiState.update { currentState ->
                    val hasCompleteSongs = currentState.isFullyLoaded
                    currentState.copy(
                        isFullyLoaded = apiResult is ApiResult.Success || currentState.isFullyLoaded,
                        loadedSongsCount = when (apiResult) {
                            is ApiResult.Error -> currentState.loadedSongsCount
                            ApiResult.Loading -> 0
                            is ApiResult.Success -> apiResult.data.songs.size
                        },
                        screenState = when (apiResult) {
                            is ApiResult.Error -> {
                                if (hasCompleteSongs) {
                                    currentState.screenState
                                } else {
                                    ScreenState.Error(apiResult.exception)
                                }
                            }

                            ApiResult.Loading -> {
                                if (hasCompleteSongs) {
                                    currentState.screenState
                                } else {
                                    ScreenState.Loading(playlistInfo)
                                }
                            }

                            is ApiResult.Success -> {
                                ScreenState.Success(
                                    playlist = apiResult.data
                                )
                            }
                        }
                    )
                }
                when (apiResult) {
                    is ApiResult.Success -> {
                        completion.complete(apiResult.data)
                        PlaylistCache.put(apiResult.data)
                    }

                    is ApiResult.Error -> completion.complete(null)
                    ApiResult.Loading -> {}
                }
            }
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            printe(message = ex.toString(), exception = ex)
            _uiState.update {
                if (it.isFullyLoaded) {
                    it
                } else {
                    it.copy(screenState = ScreenState.Error(ex))
                }
            }
        } finally {
            completion.complete(null)
        }
    }

    private fun onSongsPageLoaded(page: Playlist) {
        _uiState.update { currentState ->
            currentState.copy(
                isFullyLoaded = false,
                loadedSongsCount = page.songs.size,
                screenState = ScreenState.Success(playlist = page)
            )
        }
    }

    private fun updatePlaylistFrom(oldPlaylist: Playlist, updatedPlaylist: Playlist?): Playlist {
        if (updatedPlaylist == null) {
            return oldPlaylist
        }
        val localMap = updatedPlaylist.songs.associateBy { it.youtubeId }
        val mergedSongs = oldPlaylist.songs.map { remoteSong ->
            localMap[remoteSong.youtubeId]?.let { localSong ->
                val merged = remoteSong.copy(
                    audioFilePath = localSong.audioFilePath,
                    thumbnailPath = localSong.thumbnailPath
                )
                if (merged.audioFilePath == remoteSong.audioFilePath &&
                    merged.thumbnailPath == remoteSong.thumbnailPath
                ) {
                    remoteSong
                } else {
                    merged.copy(uid = Uuid.random().toString())
                }
            } ?: remoteSong
        }
        return oldPlaylist.copy(songs = mergedSongs)
    }

    private fun getPlaylist(): Playlist? {
        val screenState = _uiState.value.screenState
        if (screenState !is ScreenState.Success) {
            return null
        }
        return screenState.playlist
    }

    private fun getCurrentPlaylistInfo(): PlaylistInfo? {
        return when (val screenState = _uiState.value.screenState) {
            is ScreenState.Success -> screenState.playlist.info
            is ScreenState.Loading -> screenState.playlistInfo
            is ScreenState.Error -> null
        }
    }

    companion object {
        fun Factory(
            playlistInfo: PlaylistInfo,
            sharedViewModel: SharedViewModel,
            application: Application
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    PlaylistViewModel(playlistInfo, sharedViewModel, application)
                }
            }
    }
}