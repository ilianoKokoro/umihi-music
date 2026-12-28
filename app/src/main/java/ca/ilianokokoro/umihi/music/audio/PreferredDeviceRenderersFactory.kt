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

    private var preferredDevice: AudioDeviceInfo? = null
    var audioSink: DefaultAudioSink? = null
        private set

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        val sink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioOutputPlaybackParameters(
                enableAudioTrackPlaybackParams,
            )
            .build()

        preferredDevice?.let { sink.setPreferredDevice(it) }
        audioSink = sink
        return sink
    }

    fun setPreferredDevice(device: AudioDeviceInfo?) {
        preferredDevice = device
        audioSink?.setPreferredDevice(device)
    }
}
