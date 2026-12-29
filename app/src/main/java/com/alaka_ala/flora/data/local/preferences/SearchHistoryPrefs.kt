package com.alaka_ala.flora.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "search_history_prefs"
)

/**
 * История поисковых запросов. Хранится одной строкой: запросы разделены
 * переводом строки, сами запросы нормализуются до одной строки.
 */
class SearchHistoryPrefs(private val context: Context) {

    private val keyQueries = stringPreferencesKey("recent_queries")

    val history: Flow<List<String>> = context.searchHistoryDataStore.data.map { prefs ->
        decode(prefs[keyQueries].orEmpty())
    }

    suspend fun add(query: String) {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return

        context.searchHistoryDataStore.edit { prefs ->
            val current = decode(prefs[keyQueries].orEmpty())
            val updated = (listOf(normalized) + current.filterNot {
                it.equals(normalized, ignoreCase = true)
            }).take(MAX_ITEMS)
            prefs[keyQueries] = encode(updated)
        }
    }

    suspend fun remove(query: String) {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return

        context.searchHistoryDataStore.edit { prefs ->
            val updated = decode(prefs[keyQueries].orEmpty()).filterNot {
                it.equals(normalized, ignoreCase = true)
            }
            if (updated.isEmpty()) {
                prefs.remove(keyQueries)
            } else {
                prefs[keyQueries] = encode(updated)
            }
        }
    }

    suspend fun clear() {
        context.searchHistoryDataStore.edit { prefs ->
            prefs.remove(keyQueries)
        }
    }

    private fun normalize(query: String): String =
        query.trim().replace(WHITESPACE, " ")

    private fun encode(queries: List<String>): String = queries.joinToString("\n")

    private fun decode(raw: String): List<String> =
        raw.split('\n')
            .map(::normalize)
            .filter { it.isNotEmpty() }
            .take(MAX_ITEMS)

    companion object {
        const val MAX_ITEMS = 10
        private val WHITESPACE = Regex("\\s+")
    }
}
