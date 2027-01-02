package com.alaka_ala.flora.data.catalog

import android.content.Context
import android.content.SharedPreferences
import com.alaka_ala.flora.domain.catalog.CachedFloraCollections
import com.alaka_ala.flora.domain.catalog.CachedFloraPage
import com.alaka_ala.flora.domain.catalog.FloraCatalogCache
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogPage
import com.google.gson.Gson

/**
 * Лёгкий кэш каталога Flora в приватных SharedPreferences. Он нужен только
 * вкладке Flora: если сервер недоступен, пользователь видит последний
 * загруженный каталог, а остальные разделы приложения работают как обычно.
 */
class SharedPreferencesFloraCatalogCache(
    context: Context,
    private val gson: Gson = Gson(),
) : FloraCatalogCache {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readCollections(): CachedFloraCollections? =
        read(KEY_COLLECTIONS, CachedFloraCollections::class.java)

    override fun writeCollections(savedAt: Long, items: List<FloraCatalogCollection>) {
        write(KEY_COLLECTIONS, CachedFloraCollections(savedAt = savedAt, items = items))
    }

    override fun readPage(page: Int): CachedFloraPage? =
        read(pageKey(page), CachedFloraPage::class.java)

    override fun writePage(page: Int, savedAt: Long, pageData: FloraCatalogPage) {
        write(pageKey(page), CachedFloraPage(savedAt = savedAt, page = pageData))
    }

    private fun <T> read(key: String, type: Class<T>): T? = runCatching {
        prefs.getString(key, null)?.let { gson.fromJson(it, type) }
    }.getOrNull()

    private fun write(key: String, value: Any) {
        runCatching {
            prefs.edit().putString(key, gson.toJson(value)).apply()
        }
    }

    private fun pageKey(page: Int): String = KEY_PAGE_PREFIX + page.coerceAtLeast(1)

    private companion object {
        const val PREFS_NAME = "flora_catalog_cache"
        const val KEY_COLLECTIONS = "collections_v1"
        const val KEY_PAGE_PREFIX = "page_v1_"
    }
}
