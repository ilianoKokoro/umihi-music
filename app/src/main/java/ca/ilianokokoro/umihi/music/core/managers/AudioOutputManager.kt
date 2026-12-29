package ca.ilianokokoro.umihi.music.core.managers

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.getSystemService
import ca.ilianokokoro.umihi.music.extensions.getAudioOutputName
import ca.ilianokokoro.umihi.music.models.audio.AudioOutput
import ca.ilianokokoro.umihi.music.models.audio.typeOf

object AudioOutputManager {
    var audioManager: AudioManager? = null

    private fun getAudioManager(context: Context): AudioManager? {
        if (audioManager == null) {
            audioManager = context.applicationContext.getSystemService<AudioManager>()
        }

        return audioManager
    }


    fun getAudioDevice(context: Context, output: AudioOutput): AudioDeviceInfo? {
        val manager = getAudioManager(context) ?: return null

        return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.id.toString() == output.id }
    }


    fun getAudioOutputs(
        context: Context,
    ): List<AudioOutput> {
        val manager = getAudioManager(context) ?: return listOf()

        val activeDevice = getActiveDevice(context)
            ?: PlayerManager.getPreferredOutputDevice()
            ?: getProbableUsedDevice(context)


        return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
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

    private fun getActiveDevice(context: Context): AudioDeviceInfo? {
        val manager = getAudioManager(context) ?: return null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return manager.getAudioDevicesForAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            ).firstOrNull()
        }
        return null
    }

    private fun getProbableUsedDevice(context: Context): AudioDeviceInfo? {
        val manager = getAudioManager(context) ?: return null

        return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).maxByOrNull { device ->
            typeOf(device.type)?.priority ?: 0
        }
    }

}