package ca.ilianokokoro.umihi.music.audio

import android.content.Context
import android.media.AudioDeviceInfo
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

@UnstableApi
class PreferredDeviceRenderersFactory(
    context: Context,
) : DefaultRenderersFactory(context) {

    lateinit var audioSink: DefaultAudioSink
        private set

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        audioSink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(
                enableAudioTrackPlaybackParams
            )
            .build()

        return audioSink
    }

    fun setPreferredDevice(device: AudioDeviceInfo?) {
        audioSink.setPreferredDevice(device)
    }
}