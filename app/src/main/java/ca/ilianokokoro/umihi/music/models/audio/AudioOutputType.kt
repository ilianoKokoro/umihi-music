package ca.ilianokokoro.umihi.music.models.audio

import android.media.AudioDeviceInfo

enum class AudioOutputType(val priority: Int, vararg val types: Int) {
    BLUETOOTH(
        5,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_HEARING_AID,
    ),

    WIRED(
        4,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
    ),

    USB(
        3,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
    ),

    HDMI(
        2,
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI_EARC,
    ),

    OTHER(
        1,
        AudioDeviceInfo.TYPE_DOCK,
    ),

    DEVICE_SPEAKER(
        0,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    );

    companion object {
        private val typeMap = entries
            .flatMap { kind -> kind.types.map { it to kind } }
            .toMap()

        fun from(type: Int): AudioOutputType? = typeMap[type]
    }
}

fun typeOf(type: Int): AudioOutputType? = AudioOutputType.from(type)
