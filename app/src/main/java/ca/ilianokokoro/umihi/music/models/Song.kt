package ca.ilianokokoro.umihi.music.models

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import androidx.media3.common.HeartRating
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import ca.ilianokokoro.umihi.music.core.Constants
import ca.ilianokokoro.umihi.music.core.helpers.FileHelper.sanitizeFilename
import ca.ilianokokoro.umihi.music.core.helpers.UmihiHelper
import ca.ilianokokoro.umihi.music.youtube.constants.Urls
import ca.ilianokokoro.umihi.music.youtube.models.YoutubeTrack
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.uuid.Uuid

@Serializable
@Immutable
@OptIn(UnstableApi::class)
@Entity(tableName = Constants.Database.SONGS_TABLE)
data class Song(
    @PrimaryKey
    val youtubeId: String,
    val title: String = "",
    val artists: String = "",
    val duration: String = "",
    val thumbnailHref: String = "",
    val thumbnailPath: String? = null,
    val streamUrl: String? = null,
    val audioFilePath: String? = null,
    val uid: String = Uuid.random().toString(),
    val isExplicit: Boolean = false,
    val isLiked: Boolean? = null,
    val isAvailable: Boolean = true,
) {
    @Ignore
    var setVideoId: String? = null

    val mediaItem: MediaItem
        get() {
            val extras = Bundle()
            extras.putString(Constants.ExoPlayer.SongMetadata.DURATION, duration)
            extras.putString(Constants.ExoPlayer.SongMetadata.UID, Uuid.random().toString())
            extras.putBoolean(Constants.ExoPlayer.SongMetadata.PLAYABLE, isAvailable)
            if (isExplicit) {
                extras.putLong(
                    MediaConstants.EXTRAS_KEY_IS_EXPLICIT,
                    MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT
                )
            }
            val rating = isLiked?.let { HeartRating(it) } ?: HeartRating()

            extras.putLong(
                MediaConstants.EXTRAS_KEY_DOWNLOAD_STATUS,
                if (downloaded) {
                    MediaConstants.EXTRAS_VALUE_STATUS_DOWNLOADED
                } else {
                    MediaConstants.EXTRAS_VALUE_STATUS_NOT_DOWNLOADED
                }
            )

            return MediaItem.Builder()
                .setUri(youtubeUrl)
                .setMediaId(youtubeId)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(title)
                        .setArtist(artists)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setArtworkUri((thumbnailPath ?: thumbnailHref).toUri())
                        .setUserRating(rating)
                        .setExtras(extras)
                        .build()

                )
                .build()
        }


    val youtubeUrl: String
        get() = "${Urls.WATCH_PREFIX}${youtubeId}"
    val downloaded: Boolean
        get() = audioFilePath != null && thumbnailPath != null


    val isDownloadedOrUnavailable: Boolean
        get() = !isAvailable || downloaded


    val entryKey: String
        get() = setVideoId?.let { setVideoId -> "$youtubeId:$setVideoId" } ?: uid

    val fileName: String
        get() {
            val template = "$title - $artists [$youtubeId]"
            return template.sanitizeFilename()
        }

    fun getPlayableMediaItem(): MediaItem {
        val base = mediaItem
        val localThumbnailPath = thumbnailPath ?: return base

        return runCatching {
            val file = File(localThumbnailPath)
            if (!file.exists()) {
                return base
            }
            base.buildUpon()
                .setMediaMetadata(
                    base.mediaMetadata.buildUpon()
                        .setArtworkData(file.readBytes(), MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .build()
                )
                .build()
        }.getOrDefault(base)
    }


    suspend fun getThumbnailBitmap(): Bitmap? {
        val bytes = UmihiHelper.fetchArtworkBytes(thumbnailHref)
        return bytes?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)
        }
    }

    override fun equals(other: Any?): Boolean {
        return other is Song && this.hashCode() == other.hashCode()
    }

    override fun hashCode(): Int {
        return youtubeId.hashCode() + 31 * uid.hashCode()
    }

    fun isSameYoutubeSong(other: Song): Boolean {
        return this.youtubeId == other.youtubeId
    }

    val durationSeconds: Int?
        get() {
            val parts = duration.split(":").mapNotNull { it.toIntOrNull() }
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> null
            }
        }

    companion object {
        fun createFromYoutubeUrl(url: String): Song {
            return Song(youtubeId = url.removePrefix(Urls.WATCH_PREFIX))
        }

        fun fromYoutubeTrack(track: YoutubeTrack): Song {
            return Song(
                youtubeId = track.youtubeId,
                title = track.title,
                artists = track.artists,
                duration = track.duration,
                thumbnailHref = track.thumbnailUrl.orEmpty(),
                isExplicit = track.isExplicit,
                isLiked = track.isLiked,
                isAvailable = track.isAvailable,
            ).apply {
                setVideoId = track.setVideoId
            }
        }
    }

}


