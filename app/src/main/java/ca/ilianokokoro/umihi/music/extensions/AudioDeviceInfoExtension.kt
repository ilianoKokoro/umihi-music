package ca.ilianokokoro.umihi.music.extensions

import android.content.Context
import android.media.AudioDeviceInfo
import android.os.Build
import android.provider.Settings
import ca.ilianokokoro.umihi.music.R

fun AudioDeviceInfo.getAudioOutputName(context: Context): String {
    return if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            Settings.Global.getString(
                context.contentResolver,
                Settings.Global.DEVICE_NAME,
            )?.takeIf(String::isNotBlank)
                ?: Build.MODEL.takeIf(String::isNotBlank)
                ?: context.getString(R.string.audio_output_device_speaker)
        } else {
            Build.MODEL.takeIf(String::isNotBlank)
                ?: context.getString(R.string.audio_output_device_speaker)
        }
    } else {
        productName.toString()
            .takeIf(String::isNotBlank)
            ?: context.getString(R.string.audio_output_device_unknown)
    }
}

