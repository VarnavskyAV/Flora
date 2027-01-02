package com.alaka_ala.flora.data.catalog

import com.alaka_ala.flora.domain.catalog.CachedFloraCollections
import com.alaka_ala.flora.domain.catalog.CachedFloraPage
import com.alaka_ala.flora.domain.catalog.FloraCatalogCache
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogError
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.domain.catalog.FloraCatalogPage
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemote
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemoteException
import com.alaka_ala.flora.domain.catalog.FloraCatalogResult
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloraCatalogRepositoryTest {

    private class FakeRemote : FloraCatalogRemote {
        var collectionsCalls = 0
        var filmsCalls = 0
        var collectionsHandler: () -> List<FloraCatalogCollection> = { emptyList() }
        var filmsHandler: (String?, FloraFilmFilter, Int, Int) -> FloraCatalogPage =
            { _, _, _, _ -> FloraCatalogPage() }

        override suspend fun collections(): List<FloraCatalogCollection> {
            collectionsCalls++
            return collectionsHandler()
        }

        override suspend fun films(
            query: String?,
            filter: FloraFilmFilter,
            page: Int,
            limit: Int,
        ): FloraCatalogPage {
            filmsCalls++
            return filmsHandler(query, filter, page, limit)
        }
    }

    private class FakeCache : FloraCatalogCache {
        var collections: CachedFloraCollections? = null
        val pages = mutableMapOf<Int, CachedFloraPage>()

        override fun readCollections(): CachedFloraCollections? = collections

        override fun writeCollections(savedAt: Long, items: List<FloraCatalogCollection>) {
            collections = CachedFloraCollections(savedAt, items)
        }

        override fun readPage(page: Int): CachedFloraPage? = pages[page]

        override fun writePage(page: Int, savedAt: Long, pageData: FloraCatalogPage) {
            pages[page] = CachedFloraPage(savedAt, pageData)
        }
    }

    private val film = FloraCatalogFilm(
        id = "film-1",
        kinopoiskId = 666,
        title = "Тестовый фильм",
        year = 2026,
        rating = 8.1,
    )
    private val collection = FloraCatalogCollection(
        id = "collection-1",
        title = "Подборка",
        films = listOf(film),
    )

    @Test
    fun collections_areCachedAndFreshCacheSkipsNetwork() = runBlocking {
        var now = 1_000_000L
        val remote = FakeRemote().apply { collectionsHandler = { listOf(collection) } }
        val cache = FakeCache()
        val repository = FloraCatalogRepository(remote, cache) { now }

        val first = repository.collections()
        assertTrue(first is FloraCatalogResult.Success)
        first as FloraCatalogResult.Success
        assertEquals(listOf(collection), first.value)
        assertFalse(first.fromCache)
        assertEquals(1, remote.collectionsCalls)
        assertEquals(listOf(collection), cache.collections?.items)

        val second = repository.collections()
        second as FloraCatalogResult.Success
        assertTrue(second.fromCache)
        assertEquals(1, remote.collectionsCalls)

        // После TTL снова идём в сеть.
        now += FloraCatalogRepository.COLLECTIONS_TTL_MS + 1
        repository.collections()
        assertEquals(2, remote.collectionsCalls)
    }

    @Test
    fun collections_networkFailureFallsBackToStaleCache() = runBlocking {
        var now = 1_000_000L
        val remote = FakeRemote().apply { collectionsHandler = { listOf(collection) } }
        val cache = FakeCache()
        val repository = FloraCatalogRepository(remote, cache) { now }
        repository.collections()

        now += FloraCatalogRepository.COLLECTIONS_TTL_MS + 1
        remote.collectionsHandler = { throw FloraCatalogRemoteException(0, "offline") }
        val result = repository.collections(forceRefresh = true)

        result as FloraCatalogResult.Success
        assertEquals(listOf(collection), result.value)
        assertTrue(result.fromCache)
        assertTrue(result.offline)
    }

    @Test
    fun collections_networkFailureWithoutCache_returnsNetworkError() = runBlocking {
        val remote = FakeRemote().apply {
            collectionsHandler = { throw FloraCatalogRemoteException(0, "offline") }
        }
        val repository = FloraCatalogRepository(remote, FakeCache()) { 1_000_000L }

        val result = repository.collections()

        assertTrue(result is FloraCatalogResult.Failure)
        assertEquals(FloraCatalogError.NETWORK, (result as FloraCatalogResult.Failure).error)
    }

    @Test
    fun catalog_defaultPageIsCached_searchAndFiltersBypassCache() = runBlocking {
        var now = 1_000_000L
        var lastQuery: String? = "unset"
        var lastFilter: FloraFilmFilter? = null
        var lastLimit = 0
        val page = FloraCatalogPage(items = listOf(film), page = 1, pages = 2, total = 21)
        val remote = FakeRemote().apply {
            filmsHandler = { query, filter, _, limit ->
                lastQuery = query
                lastFilter = filter
                lastLimit = limit
                page
            }
        }
        val cache = FakeCache()
        val repository = FloraCatalogRepository(remote, cache) { now }

        repository.films("", FloraFilmFilter.ALL, 1)
        val second = repository.films("", FloraFilmFilter.ALL, 1)
        second as FloraCatalogResult.Success
        assertTrue(second.fromCache)
        assertEquals(1, remote.filmsCalls)
        assertEquals(20, lastLimit)
        assertTrue(cache.pages.containsKey(1))

        repository.films("матрица", FloraFilmFilter.ALL, 1)
        assertEquals(2, remote.filmsCalls)
        assertEquals("матрица", lastQuery)

        repository.films("", FloraFilmFilter.MOVIE, 1)
        assertEquals(3, remote.filmsCalls)
        assertEquals(FloraFilmFilter.MOVIE, lastFilter)
        // Поисковые запросы и фильтры не должны перезаписывать обычную страницу.
        assertFalse(cache.pages.containsKey(2))
        now += 1
    }

    @Test
    fun catalog_networkFailureFallsBackToCacheOnlyForDefaultPage() = runBlocking {
        var now = 1_000_000L
        val page = FloraCatalogPage(items = listOf(film), page = 1, pages = 1, total = 1)
        val remote = FakeRemote().apply { filmsHandler = { _, _, _, _ -> page } }
        val cache = FakeCache()
        val repository = FloraCatalogRepository(remote, cache) { now }
        repository.films("", FloraFilmFilter.ALL, 1)

        now += FloraCatalogRepository.CATALOG_TTL_MS + 1
        remote.filmsHandler = { _, _, _, _ -> throw FloraCatalogRemoteException(0, "offline") }

        val cached = repository.films("", FloraFilmFilter.ALL, 1, forceRefresh = true)
        cached as FloraCatalogResult.Success
        assertEquals(listOf(film), cached.value.items)
        assertTrue(cached.fromCache)
        assertTrue(cached.offline)

        val search = repository.films("матрица", FloraFilmFilter.ALL, 1)
        assertTrue(search is FloraCatalogResult.Failure)
        assertEquals(FloraCatalogError.NETWORK, (search as FloraCatalogResult.Failure).error)
    }

    @Test
    fun remoteHttpErrors_mapToServerOrNotFound() = runBlocking {
        val serverError = FloraCatalogRepository(
            FakeRemote().apply {
                filmsHandler = { _, _, _, _ -> throw FloraCatalogRemoteException(503, "down") }
            },
            FakeCache(),
        ) { 1_000_000L }.films("", FloraFilmFilter.ALL, 1)
        assertEquals(
            FloraCatalogError.SERVER,
            (serverError as FloraCatalogResult.Failure).error,
        )

        val notFound = FloraCatalogRepository(
            FakeRemote().apply {
                collectionsHandler = { throw FloraCatalogRemoteException(404, "missing") }
            },
            FakeCache(),
        ) { 1_000_000L }.collections()
        assertEquals(
            FloraCatalogError.NOT_FOUND,
            (notFound as FloraCatalogResult.Failure).error,
        )
    }
}
