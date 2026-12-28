package ca.ilianokokoro.umihi.music.extensions

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import ca.ilianokokoro.umihi.music.R
import ca.ilianokokoro.umihi.music.core.managers.PlayerManager
import ca.ilianokokoro.umihi.music.models.audio.AudioOutput
import ca.ilianokokoro.umihi.music.models.audio.typeOf

fun AudioDeviceInfo.getAudioOutputName(context: Context): String {
    return if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            Settings.Global.getString(
                context.contentResolver,
                Settings.Global.DEVICE_NAME
            )?.takeIf(String::isNotBlank) ?: Build.MODEL
        } else {
            Build.MODEL
        }
    } else {
        productName.toString()
            .takeIf(String::isNotBlank)
            ?: context.getString(R.string.audio_output_device_unknown)
    }
}

fun AudioManager.getAudioDevice(output: AudioOutput): AudioDeviceInfo? {
    return getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull { it.id.toString() == output.id }
}

fun AudioManager.getActiveDevice(): AudioDeviceInfo? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.getAudioDevicesForAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
            .firstOrNull()
    } else {
        null
    }
}


fun AudioManager.getAudioOutputs(
    context: Context,
): List<AudioOutput> {
    val activeDevice = this.getActiveDevice() ?: PlayerManager.getPreferredOutputDevice()

    return getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .mapNotNull { device ->
            val type = typeOf(device.type) ?: return@mapNotNull null

            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                device.address
            } else {
                ""
            }

            Triple(device, type, address.ifBlank { device.productName.toString() })
        }
        .distinctBy { (_, type, identifier) -> "$type|$identifier" }
        .map { (device, type) ->
            AudioOutput(
                id = device.id.toString(),
                name = device.getAudioOutputName(context),
                type = type,
                isActive = device.id == activeDevice?.id
            )
        }
}