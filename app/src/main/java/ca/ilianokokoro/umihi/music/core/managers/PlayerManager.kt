package ca.ilianokokoro.umihi.music.core.managers

import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.audio.PlaybackService
import ca.ilianokokoro.umihi.music.core.ApiResult
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.helpers.LogHelper
import ca.ilianokokoro.umihi.music.data.datasources.SongDataSource
import ca.ilianokokoro.umihi.music.data.repositories.DatastoreRepository
import ca.ilianokokoro.umihi.music.data.repositories.PlaylistRepository
import ca.ilianokokoro.umihi.music.extensions.toSong
import ca.ilianokokoro.umihi.music.models.PlaybackAudioInfo
import ca.ilianokokoro.umihi.music.models.Playlist
import ca.ilianokokoro.umihi.music.models.PlaylistInfo
import ca.ilianokokoro.umihi.music.models.Song
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

object PlayerManager {
    @Volatile
    private var controllerFuture: ListenableFuture<MediaController>? = null

    @Volatile
    private var controller: MediaController? = null

    private val _controllerState = MutableStateFlow<MediaController?>(null)
    val controllerState: StateFlow<MediaController?> = _controllerState.asStateFlow()

    private val _currentSongId = MutableStateFlow<String?>(null)
    val currentSongId: StateFlow<String?> = _currentSongId.asStateFlow()

    private val _playerOpenRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val playerOpenRequests: SharedFlow<Unit> = _playerOpenRequests.asSharedFlow()

    fun requestPlayerOpen() {
        _playerOpenRequests.tryEmit(Unit)
    }

    private var listenerController: MediaController? = null
    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _currentSongId.value = mediaItem?.mediaId
            maybeLoadMoreMix()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            maybeLoadMoreMix()
        }
    }

    val currentController: MediaController?
        get() = controller?.takeIf { it.isConnected }

    private val isConnected: Boolean
        get() = controller?.isConnected == true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var sleepTimerJob: Job? = null
    private var sleepTimerEndOfSongListener: Player.Listener? = null

    private val _sleepTimerRemainingSeconds = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingSeconds: StateFlow<Long?> = _sleepTimerRemainingSeconds.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _audioInfo = MutableStateFlow(PlaybackAudioInfo())
    val audioInfo = _audioInfo.asStateFlow()

    private var playbackService: PlaybackService? = null

    private val _appVolume = MutableStateFlow(Constants.Player.Volume.DEFAULT_PERCENT)
    val appVolume: StateFlow<Int> = _appVolume.asStateFlow()

    private val _isMixActive = MutableStateFlow(false)
    val isMixActive: StateFlow<Boolean> = _isMixActive.asStateFlow()

    private val _isMixLoading = MutableStateFlow(false)
    val isMixLoading: StateFlow<Boolean> = _isMixLoading.asStateFlow()

    private val _isPreparingPlayback = MutableStateFlow(false)
    val isPreparingPlayback: StateFlow<Boolean> = _isPreparingPlayback.asStateFlow()

    private var preparePlaybackJob: Job? = null

    private var mixContinuationToken: String? = null
    private var appContext: Context? = null

    @Volatile
    private var datastoreRepository: DatastoreRepository? = null
    private val songDataSource = SongDataSource()

    fun registerPlaybackService(service: PlaybackService) {
        playbackService = service
    }

    fun unregisterPlaybackService() {
        playbackService = null
    }

    fun setInitialVolume(volume: Int) {
        _appVolume.value = volume
    }

    fun setAppVolume(volume: Int) {
        val clamped = volume.coerceIn(
            Constants.Player.Volume.MIN_PERCENT,
            Constants.Player.Volume.MAX_PERCENT
        )
        _appVolume.value = clamped
        playbackService?.applyAppVolume(clamped)

        val context = appContext ?: return

        scope.launch {
            datastore(context).save(
                DatastoreRepository.PreferenceKeys.APP_VOLUME,
                clamped
            )
        }
    }

    fun updatePlaybackInfo(info: PlaybackAudioInfo) {
        _audioInfo.value = info
    }

    @Synchronized
    fun connectController(context: Context) {
        val appContext = context.applicationContext
        this.appContext = appContext

        if (isConnected) {
            controller?.let { connectedController ->
                _controllerState.value = connectedController
                observePlayer(connectedController)
            }
            return
        }

        if (controllerFuture != null) {
            return
        }

        clearDeadController()

        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, PlaybackService::class.java)
        )

        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener(
            {
                try {
                    val built = future.get()

                    synchronized(this@PlayerManager) {
                        controller = built
                        _controllerState.value = built
                        observePlayer(built)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    clearDeadController()
                } finally {
                    synchronized(this@PlayerManager) {
                        controllerFuture = null
                    }
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    val playbackState: Int
        get() = currentController?.playbackState ?: Player.STATE_IDLE

    val isPlaying: Boolean
        get() = currentController?.isPlaying == true

    val repeatMode: Int
        get() = currentController?.repeatMode ?: Player.REPEAT_MODE_OFF

    fun seekToIndex(index: Int, positionMs: Long = C.TIME_UNSET) {
        currentController?.seekTo(index, positionMs)
    }

    fun skipToNext() {
        currentController?.run {
            seekToNextMediaItem()
            prepare()
        }
    }

    fun skipToPrevious() {
        currentController?.run {
            seekToPreviousMediaItem()
            prepare()
        }
    }

    fun cycleRepeatMode() {
        val controller = currentController ?: return

        val nextRepeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_OFF
        }

        controller.repeatMode = nextRepeatMode
    }

    fun playPlaylist(
        playlistInfo: PlaylistInfo,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        awaitFullPlaylist: (suspend () -> Playlist?)? = null,
    ) {
        preparePlaybackJob?.cancel()

        val job = scope.launch(start = CoroutineStart.LAZY) {
            _isPreparingPlayback.value = true
            try {
                val playlist = awaitFullPlaylist?.invoke()
                    ?: loadFullPlaylist(playlistInfo)
                    ?: error("Could not load playlist ${playlistInfo.id}")

                withContext(Dispatchers.Main.immediate) {
                    val songs = if (shuffle) {
                        playlist.songs.shuffled()
                    } else {
                        playlist.songs
                    }
                    startPlaylistQueue(playlist.copy(songs = songs), startIndex)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogHelper.printe(message = "Failed to load playlist for playback", exception = e)
                withContext(Dispatchers.Main.immediate) {
                    toast(R.string.playlist_load_failed, Toast.LENGTH_LONG)
                }
            } finally {
                if (preparePlaybackJob == coroutineContext[Job]) {
                    _isPreparingPlayback.value = false
                }
            }
        }

        preparePlaybackJob = job
        job.start()
    }

    private fun startPlaylistQueue(playlist: Playlist, startIndex: Int) {
        val controller = currentController ?: return
        val mediaItems = playlist.mediaItems

        if (mediaItems.isEmpty()) {
            return
        }

        controller.setMediaItems(
            mediaItems,
            startIndex.coerceIn(0, mediaItems.lastIndex),
            C.TIME_UNSET
        )

        controller.prepare()
        controller.play()
    }

    private suspend fun loadFullPlaylist(playlistInfo: PlaylistInfo): Playlist? {
        val context = appContext ?: return null

        return try {
            val settings = datastore(context).getSettings()
            val result = PlaylistRepository(context)
                .retrieveOne(Playlist(playlistInfo), settings)
                .first { it is ApiResult.Success || it is ApiResult.Error }

            (result as? ApiResult.Success)?.data
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LogHelper.printe(message = "Failed to load playlist", exception = e)
            null
        }
    }

    fun playQueue(
        mediaItems: List<MediaItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L
    ) {
        if (mediaItems.isEmpty()) {
            return
        }

        currentController?.run {
            setMediaItems(
                mediaItems,
                startIndex.coerceIn(0, mediaItems.lastIndex),
                startPositionMs
            )
            prepare()
            play()
        }
    }

    fun playSong(song: Song) {
        val controller = currentController ?: return

        controller.setMediaItem(song.mediaItem)
        controller.prepare()
        controller.play()
    }

    fun toggleMix() {
        if (_isMixActive.value) {
            disableMix()
            return
        }

        val currentSong = getCurrentSong() ?: return
        startMix(videoId = currentSong.youtubeId, replaceQueue = false)
    }

    private fun disableMix() {
        _isMixActive.value = false
        mixContinuationToken = null
    }

    fun playMix(song: Song) {
        startMix(videoId = song.youtubeId, seedSong = song, replaceQueue = true)
    }

    fun playPlaylistMix(playlistId: String) {
        startMix(playlistId = playlistId, replaceQueue = true)
    }

    private fun startMix(
        videoId: String? = null,
        playlistId: String? = null,
        seedSong: Song? = null,
        replaceQueue: Boolean,
    ) {
        if (_isMixLoading.value) {
            return
        }

        if (videoId == null && playlistId == null) {
            return
        }

        _isMixLoading.value = true

        scope.launch {
            try {
                val context = appContext ?: return@launch
                val settings = datastore(context).getSettings()
                check(!settings.offlineMode)

                val page = songDataSource.getMix(
                    settings = settings,
                    videoId = videoId,
                    playlistId = playlistId
                )
                check(page.songs.isNotEmpty())

                withContext(Dispatchers.Main.immediate) {
                    val controller = currentController ?: return@withContext

                    val mixItems = page.songs.asSequence()
                        .filterNot { it.youtubeId == videoId }
                        .distinctBy { it.youtubeId }
                        .map { it.mediaItem }
                        .toList()

                    if (replaceQueue) {
                        val resumePositionMs = if (
                            seedSong != null &&
                            seedSong.youtubeId == controller.currentMediaItem?.mediaId
                        ) {
                            controller.currentPosition
                        } else {
                            C.TIME_UNSET
                        }

                        controller.setMediaItems(
                            listOfNotNull(seedSong?.mediaItem) + mixItems,
                            0,
                            resumePositionMs
                        )
                        controller.prepare()
                        controller.play()
                    } else {
                        val queuedIds = (0 until controller.mediaItemCount)
                            .mapNotNull { controller.getMediaItemAt(it).mediaId }
                            .toHashSet()

                        val newItems = mixItems.filterNot { it.mediaId in queuedIds }
                        if (newItems.isNotEmpty()) {
                            controller.addMediaItems(controller.mediaItemCount, newItems)
                        }
                    }

                    mixContinuationToken = page.continuation
                    _isMixActive.value = true

                    toast(R.string.mix_started_toast, Toast.LENGTH_SHORT)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogHelper.printe(e.toString())
                withContext(Dispatchers.Main.immediate) {
                    toast(R.string.mix_failed, Toast.LENGTH_LONG)
                }
            } finally {
                _isMixLoading.value = false
            }

            // Runs after the loading flag is released, so the first continuation can start.
            withContext(Dispatchers.Main.immediate) {
                maybeLoadMoreMix()
            }
        }
    }

    private fun maybeLoadMoreMix() {
        if (!_isMixActive.value || _isMixLoading.value) {
            return
        }

        val continuation = mixContinuationToken ?: return
        val controller = currentController ?: return
        if (controller.mediaItemCount == 0) {
            return
        }

        val index = controller.currentMediaItemIndex

        if (index < 0) {
            return
        }

        val remaining = controller.mediaItemCount - 1 - index
        if (remaining <= Constants.Player.MIX_LOAD_MORE_THRESHOLD) {
            loadMoreMix(continuation)
        }
    }

    private fun loadMoreMix(continuation: String) {
        _isMixLoading.value = true

        scope.launch {
            try {
                val context = appContext ?: return@launch
                val settings = datastore(context).getSettings()
                if (settings.offlineMode) {
                    return@launch
                }

                val page = songDataSource.getMixContinuation(continuation, settings)

                withContext(Dispatchers.Main.immediate) {
                    if (!_isMixActive.value || mixContinuationToken != continuation) {
                        return@withContext
                    }

                    mixContinuationToken = page.continuation

                    val controller = currentController ?: return@withContext
                    val existingIds = (0 until controller.mediaItemCount)
                        .mapNotNull { controller.getMediaItemAt(it).mediaId }
                        .toHashSet()

                    val mixItems = page.songs.asSequence()
                        .filterNot { it.youtubeId in existingIds }
                        .distinctBy { it.youtubeId }
                        .map { it.mediaItem }
                        .toList()

                    if (mixItems.isNotEmpty()) {
                        controller.addMediaItems(controller.mediaItemCount, mixItems)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent: mix keeps playing; more songs load on next transition.
            } finally {
                _isMixLoading.value = false
            }
        }
    }

    private fun toast(messageRes: Int, duration: Int) {
        val context = appContext ?: return
        Toast.makeText(context, messageRes, duration).show()
    }

    private fun datastore(context: Context): DatastoreRepository {
        return datastoreRepository
            ?: DatastoreRepository(context.applicationContext).also { repository ->
                datastoreRepository = repository
            }
    }

    private fun observePlayer(controller: MediaController) {
        if (listenerController !== controller) {
            listenerController?.removeListener(playerListener)
            listenerController = controller
            controller.addListener(playerListener)
        }
        _currentSongId.value = controller.currentMediaItem?.mediaId
    }

    suspend fun getPlaybackPosition(): Pair<Float, Float>? {
        return withContext(Dispatchers.Main.immediate) {
            val controller = currentController ?: return@withContext null
            val positionMs = controller.currentPosition
            val durationMs = controller.duration
            if (positionMs <= 0 || durationMs <= 0) {
                return@withContext null
            }
            (positionMs / 1000f) to (durationMs / 1000f)
        }
    }

    fun addNext(song: Song) {
        val controller = currentController ?: return

        val insertIndex = if (controller.mediaItemCount == 0) {
            0
        } else {
            (controller.currentMediaItemIndex + 1)
                .coerceIn(0, controller.mediaItemCount)
        }

        controller.addMediaItem(insertIndex, song.mediaItem)

        toast(R.string.play_next_toast, Toast.LENGTH_SHORT)

        playIfFirstQueueItem()
    }

    fun addToQueue(song: Song) {
        val controller = currentController ?: return

        controller.addMediaItem(controller.mediaItemCount, song.mediaItem)

        toast(R.string.added_queue_toast, Toast.LENGTH_SHORT)

        playIfFirstQueueItem()
    }

    fun removeMediaItem(index: Int) {
        val controller = currentController ?: return

        if (index in 0 until controller.mediaItemCount) {
            controller.removeMediaItem(index)
        }
    }

    fun shuffleQueue() {
        val controller = currentController ?: return

        val currentIndex = controller.currentMediaItemIndex
        if (currentIndex < 0 || controller.mediaItemCount <= 1) {
            return
        }

        if (currentIndex != 0) {
            controller.moveMediaItem(currentIndex, 0)
        }

        val trailing = (1 until controller.mediaItemCount)
            .map(controller::getMediaItemAt)

        controller.removeMediaItems(1, controller.mediaItemCount)
        controller.addMediaItems(trailing.shuffled())

        toast(R.string.shuffled_queue_toast, Toast.LENGTH_SHORT)
    }

    fun clearQueue() {
        disableMix()

        currentController?.run {
            stop()
            clearMediaItems()
        }
    }

    @Synchronized
    fun getQueue(): List<Song> {
        val controller = currentController ?: return emptyList()

        return List(controller.mediaItemCount) { index ->
            controller.getMediaItemAt(index).toSong()
        }
    }

    @Synchronized
    fun getCurrentSong(): Song? {
        return currentController?.currentMediaItem?.toSong()
    }

    @Synchronized
    fun getCurrentIndex(): Int {
        return currentController?.currentMediaItemIndex ?: C.INDEX_UNSET
    }

    @OptIn(UnstableApi::class)
    fun setAudioOffloadEnabled(value: Boolean) {
        val controller = currentController ?: return

        val mode = if (value) {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
        } else {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        }

        controller.trackSelectionParameters =
            controller.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(
                    controller.trackSelectionParameters.audioOffloadPreferences
                        .buildUpon()
                        .setAudioOffloadMode(mode)
                        .build()
                )
                .build()
    }

    fun startSleepTimer(minutes: Int) {
        startSleepTimerRemaining(minutes * 60L)
    }

    fun startSleepTimerEndOfSong() {
        cancelSleepTimer()

        val controller = currentController ?: return

        val listener = object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int
            ) {
                if (
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
                ) {
                    controller.pause()
                    cancelSleepTimer()
                }
            }
        }

        controller.addListener(listener)
        sleepTimerEndOfSongListener = listener

        sleepTimerJob = scope.launch {
            while (isActive) {
                val remainingSeconds =
                    withContext(Dispatchers.Main.immediate) {
                        val durationMs = controller.duration
                        val positionMs = controller.currentPosition

                        if (
                            durationMs > 0
                        ) {
                            ((durationMs - positionMs) / 1000)
                                .coerceAtLeast(0)
                        } else {
                            -1L
                        }
                    }

                _sleepTimerRemainingSeconds.value = remainingSeconds

                delay(
                    if (remainingSeconds >= 0) {
                        250.milliseconds
                    } else {
                        1.seconds
                    }
                )
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        currentController?.setPlaybackSpeed(speed)
        _playbackSpeed.value = speed
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        sleepTimerEndOfSongListener?.let { listener ->
            currentController?.removeListener(listener)
        }
        sleepTimerEndOfSongListener = null
        _sleepTimerRemainingSeconds.value = null
    }

    private fun startSleepTimerRemaining(remainingSeconds: Long) {
        cancelSleepTimer()

        val deadline = Clock.System.now() + remainingSeconds.seconds

        sleepTimerJob = scope.launch {
            while (isActive) {
                val millisRemaining =
                    (deadline - Clock.System.now())
                        .inWholeMilliseconds
                        .coerceAtLeast(0)

                val remaining =
                    (millisRemaining + 999) / 1000

                _sleepTimerRemainingSeconds.value = remaining

                if (remaining <= 0) {
                    break
                }

                delay(250.milliseconds)
            }

            _sleepTimerRemainingSeconds.value = null

            withContext(Dispatchers.Main) {
                currentController?.pause()
            }
        }
    }

    private fun playIfFirstQueueItem() {
        val controller = currentController ?: return

        if (controller.mediaItemCount == 1) {
            controller.prepare()
            controller.play()
        }
    }

    @Synchronized
    private fun clearDeadController() {
        listenerController?.removeListener(playerListener)
        listenerController = null
        _currentSongId.value = null
        _isMixLoading.value = false
        _isPreparingPlayback.value = false
        mixContinuationToken = null
        _isMixActive.value = false
        controller = null
        _controllerState.value = null
    }
}
