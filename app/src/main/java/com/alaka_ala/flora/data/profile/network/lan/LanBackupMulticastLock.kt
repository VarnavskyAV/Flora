package com.alaka_ala.flora.data.profile.network.lan

import android.content.Context
import android.net.wifi.WifiManager

/**
 * До T Extension 7 (в том числе на Android 12 и ниже) приложению нужен
 * Wi-Fi MulticastLock, чтобы получать mDNS-пакеты. Держим его только пока
 * открыт LAN-диалог и идёт поиск/анонс, затем сразу отпускаем.
 */
internal class LanBackupMulticastLock(context: Context) {
    private val wifiManager = context.applicationContext
        .getSystemService(WifiManager::class.java)
    private var lock: WifiManager.MulticastLock? = null

    fun acquire() {
        if (lock?.isHeld == true) return
        runCatching {
            val manager = wifiManager ?: return
            val created = manager.createMulticastLock(LOCK_TAG)
            created.setReferenceCounted(false)
            lock = created
            created.acquire()
        }.onFailure { release() }
    }

    fun release() {
        val current = lock
        lock = null
        if (current != null) {
            runCatching { current.release() }
        }
    }

    private companion object {
        const val LOCK_TAG = "flora:lan-backup"
    }
}
