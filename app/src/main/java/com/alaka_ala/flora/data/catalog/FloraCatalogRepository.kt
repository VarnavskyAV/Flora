package com.alaka_ala.flora.data.catalog

import android.content.Context
import com.alaka_ala.flora.data.catalog.flora.FloraApiCatalogRemote
import com.alaka_ala.flora.domain.catalog.FloraCatalogCache
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogError
import com.alaka_ala.flora.domain.catalog.FloraCatalogPage
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemote
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemoteException
import com.alaka_ala.flora.domain.catalog.FloraCatalogResult
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import com.alaka_ala.floralib.FloraApi
import com.alaka_ala.floralib.InMemoryTokenStore
import com.alaka_ala.floralib.createDefaultFloraHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/**
 * Репозиторий дополнительного каталога Flora.
 *
 * Правила:
 *  * сеть не блокирует UI — методы suspend, вызываются из viewModelScope;
 *  * ошибка Flora API не выходит наружу и не влияет на остальные разделы;
 *  * свежий кэш используется для мгновенного открытия вкладки, устаревший —
 *    как аварийный запас при недоступном сервере (offline = true);
 *  * кэшируются только подборки и обычные страницы каталога (без поиска и
 *    фильтра), чтобы не раздувать хранилище результатами запросов.
 */
class FloraCatalogRepository(
    private val remote: FloraCatalogRemote,
    private val cache: FloraCatalogCache,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun collections(forceRefresh: Boolean = false): FloraCatalogResult<List<FloraCatalogCollection>> {
        val cached = cache.readCollections()
        val now = clock()
        if (!forceRefresh && cached != null && isFresh(cached.savedAt, now, COLLECTIONS_TTL_MS)) {
            return FloraCatalogResult.Success(cached.items, fromCache = true)
        }
        return try {
            val items = remote.collections()
            cache.writeCollections(now, items)
            FloraCatalogResult.Success(items)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            if (cached != null) {
                FloraCatalogResult.Success(cached.items, fromCache = true, offline = true)
            } else {
                FloraCatalogResult.Failure(mapError(error))
            }
        }
    }

    suspend fun films(
        query: String,
        filter: FloraFilmFilter,
        page: Int,
        forceRefresh: Boolean = false,
    ): FloraCatalogResult<FloraCatalogPage> {
        val safePage = page.coerceAtLeast(1)
        val normalizedQuery = query.trim()
        val cacheable = normalizedQuery.isEmpty() && filter == FloraFilmFilter.ALL
        val cached = if (cacheable) cache.readPage(safePage) else null
        val now = clock()
        if (!forceRefresh && cached != null && isFresh(cached.savedAt, now, CATALOG_TTL_MS)) {
            return FloraCatalogResult.Success(cached.page, fromCache = true)
        }
        return try {
            val result = remote.films(
                query = normalizedQuery.takeIf { it.isNotEmpty() },
                filter = filter,
                page = safePage,
                limit = PAGE_SIZE,
            )
            if (cacheable) cache.writePage(safePage, now, result)
            FloraCatalogResult.Success(result)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            if (cached != null) {
                FloraCatalogResult.Success(cached.page, fromCache = true, offline = true)
            } else {
                FloraCatalogResult.Failure(mapError(error))
            }
        }
    }

    private fun isFresh(savedAt: Long, now: Long, ttl: Long): Boolean =
        now >= savedAt && now - savedAt <= ttl

    private fun mapError(error: Exception): FloraCatalogError {
        val statusCode = (error as? FloraCatalogRemoteException)?.statusCode ?: return FloraCatalogError.UNKNOWN
        return when {
            statusCode == 0 -> FloraCatalogError.NETWORK
            statusCode == 404 -> FloraCatalogError.NOT_FOUND
            statusCode == 429 || statusCode >= 500 -> FloraCatalogError.SERVER
            else -> FloraCatalogError.UNKNOWN
        }
    }

    companion object {
        const val PAGE_SIZE = 20
        const val COLLECTIONS_TTL_MS = 6L * 60L * 60L * 1000L
        const val CATALOG_TTL_MS = 30L * 60L * 1000L

        /** Создаёт репозиторий с публичным Flora API и дисковым кэшем. */
        fun create(context: Context): FloraCatalogRepository {
            val appContext = context.applicationContext
            val httpClient = createDefaultFloraHttpClient().newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .callTimeout(25, TimeUnit.SECONDS)
                .build()
            val api = FloraApi(
                baseUrl = FloraApi.DEFAULT_BASE_URL,
                tokenStore = InMemoryTokenStore(),
                httpClient = httpClient,
            )
            return FloraCatalogRepository(
                remote = FloraApiCatalogRemote(api),
                cache = SharedPreferencesFloraCatalogCache(appContext),
            )
        }
    }
}
