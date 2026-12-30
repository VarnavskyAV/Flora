package com.alaka_ala.flora.data.profile.local

import android.util.Log

/**
 * Логи содержат только название действия/кода ошибки и счётчики.
 * Никнейм, названия фильмов, запросы поиска, JSON и содержимое файлов не пишутся.
 */
interface ProfileLog {
    fun action(name: String, details: String? = null)
    fun error(name: String, throwable: Throwable? = null)
}

object AndroidProfileLog : ProfileLog {
    private const val TAG = "Flora.Profile"

    override fun action(name: String, details: String?) {
        if (details.isNullOrBlank()) Log.i(TAG, name) else Log.i(TAG, "$name $details")
    }

    override fun error(name: String, throwable: Throwable?) {
        Log.w(TAG, "$name error=${throwable?.javaClass?.simpleName ?: "unknown"}")
    }
}
