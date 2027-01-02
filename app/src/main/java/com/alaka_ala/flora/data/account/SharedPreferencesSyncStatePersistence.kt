package com.alaka_ala.flora.data.account

import android.content.SharedPreferences
import com.alaka_ala.flora.domain.account.PersistedSyncState
import com.alaka_ala.flora.domain.account.SyncStatePersistence
import com.google.gson.Gson

/**
 * Техническое состояние синхронизации (очередь и «тень» последнего успешного
 * снимка). Это не пользовательские данные: в экспорт профиля и LAN-бэкап оно
 * не входит, поэтому хранится отдельно от Room.
 *
 * Запись намеренно синхронная (commit) — состояние должно пережить убийство
 * процесса сразу после постановки операции в очередь.
 */
class SharedPreferencesSyncStatePersistence(
    private val prefs: SharedPreferences,
    private val gson: Gson = Gson(),
) : SyncStatePersistence {

    override fun load(): PersistedSyncState? {
        val raw = prefs.getString(KEY_SYNC_STATE, null) ?: return null
        return runCatching { gson.fromJson(raw, PersistedSyncState::class.java) }.getOrNull()
    }

    override fun save(state: PersistedSyncState) {
        prefs.edit().putString(KEY_SYNC_STATE, gson.toJson(state)).commit()
    }

    companion object {
        const val KEY_SYNC_STATE = "sync_state"
    }
}
