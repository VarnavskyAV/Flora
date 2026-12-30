package com.alaka_ala.flora.data.profile.network.lan

import android.content.Context
import android.net.nsd.NsdManager
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.transfer.BackupLanManager
import com.alaka_ala.flora.domain.profile.transfer.BackupLanReceiveState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSendState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSource
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Android-реализация локального обмена. Один экземпляр живёт в
 * ProfileEnvironment: при повторном открытии профиля переиспользуются
 * NsdManager и OkHttp, а незавершённые сессии явно останавливает ViewModel.
 */
class AndroidBackupLanManager(context: Context) : BackupLanManager {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(NsdManager::class.java)
        ?: error("NsdManager is unavailable")
    private val sender = LanBackupSender(appContext, nsdManager)
    private val receiver = LanBackupReceiver(appContext, nsdManager)

    override val sendState: StateFlow<BackupLanSendState> = sender.state
    override val receiveState: StateFlow<BackupLanReceiveState> = receiver.state

    override fun startSending(export: ProfileExport) {
        if (receiver.state.value.active) receiver.stopReceiving()
        sender.start(export)
    }

    override fun stopSending() {
        sender.stop()
    }

    override fun startDiscovery() {
        if (sender.state.value != BackupLanSendState.Idle) sender.stop()
        receiver.startDiscovery()
    }

    override fun stopReceiving() {
        receiver.stopReceiving()
    }

    override suspend fun receive(
        source: BackupLanSource,
        code: String,
    ): BackupTransferResult<String> = receiver.receive(source, code)
}
