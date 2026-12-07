package com.scienceed.limitevolume

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Decide qual limite aplicar. O Android sempre direciona a mídia para o fone
 * (com fio, USB ou Bluetooth) quando há um conectado, então basta verificar
 * se existe alguma saída desse tipo.
 */
object AudioRoute {

    private val headphoneTypes: Set<Int> by lazy {
        val s = mutableSetOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET
        )
        if (Build.VERSION.SDK_INT >= 28) s.add(AudioDeviceInfo.TYPE_HEARING_AID)
        if (Build.VERSION.SDK_INT >= 31) {
            s.add(AudioDeviceInfo.TYPE_BLE_HEADSET)
            s.add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
        if (Build.VERSION.SDK_INT >= 33) s.add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
        s
    }

    fun headphoneConnected(am: AudioManager): Boolean =
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headphoneTypes }

    /** Índice máximo permitido (floor, para nunca passar do percentual). */
    fun limitIndex(maxIndex: Int, pct: Int): Int =
        (maxIndex * pct / 100).coerceIn(0, maxIndex)
}
