package com.alaka_ala.flora.data.network.kinopoisk

import com.alaka_ala.flora.data.network.kinopoisk.entities.CollectionEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.FactsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.ImageEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.MovieDetailsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SearchEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SearchFilterEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SequelsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SimilarEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.VideosEntity
import com.alaka_ala.flora.data.network.kinopoisk.interfaces.KinopoiskApi
import com.alaka_ala.flora.data.network.kinopoisk.interfaces.KinopoiskDao
import com.alaka_ala.flora.data.network.kinopoisk.models.*
import com.alaka_ala.flora.data.network.kinopoisk.utils.KinopoiskRetrofitClient
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class KinopoiskRepository(
    private val dao: KinopoiskDao,
    private val api: KinopoiskApi = KinopoiskRetrofitClient.api,
    private val gson: Gson = Gson()
) {
    companion object {
        // Время жизни кэша
        const val CACHE_TTL_MOVIE_DETAILS = 24 * 60 * 60 * 1000L        // 24 часа
        const val CACHE_TTL_COLLECTION = 6 * 60 * 60 * 1000L            // 6 часов
        const val CACHE_TTL_SEARCH = 30 * 60 * 1000L                    // 30 минут
        const val CACHE_TTL_FILTER_SEARCH = 24 * 60 * 60 * 1000L        // 24 часа
        const val CACHE_TTL_SIMILAR = 12 * 60 * 60 * 1000L              // 12 часов
        const val CACHE_TTL_SEQUELS = 24 * 60 * 60 * 1000L              // 24 часа
        const val CACHE_TTL_FACTS = 24 * 60 * 60 * 1000L                // 24 часа
        const val CACHE_TTL_IMAGES = 12 * 60 * 60 * 1000L               // 12 часов
        const val CACHE_TTL_VIDEO_TRAILERS = 12 * 60 * 60 * 1000L      // 12 часов
    }

    private fun isFresh(cachedAt: Long, ttl: Long) = System.currentTimeMillis() - cachedAt < ttl

    // ---------------- Movie Details ----------------

    suspend fun getMovieDetails(id: Int, forceRefresh: Boolean = false): MovieDetailsData? {
        val cached = dao.getMovieDetails(id)
        if (!forceRefresh && cached != null &&
            isFresh(cached.lastUpdated, CACHE_TTL_MOVIE_DETAILS)
        ) {
            return cached.toModel()
        }
        return try {
            val remote = api.getMovieDetails(id.toString())
            dao.insertMovieDetails(MovieDetailsEntity.fromModel(remote))
            remote
        } catch (e: Exception) {
            // fallback на кэш при ошибке сети
            cached?.toModel()
        }
    }

    // ---------------- Collections ----------------

    suspend fun getCollection(
        type: String,
        page: Int = 1,
        forceRefresh: Boolean = false
    ): CollectionApiResponse? {
        val key = "$type:$page"
        val cached = dao.getCollection(key)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_COLLECTION)) {
            // Собираем фильмы из кэша movie_details
            val movies = cached.movieIds.mapNotNull { id ->
                dao.getMovieDetails(id)?.toModel()
            }
            if (movies.size == cached.movieIds.size) {
                return cached.toModel(movies)
            }
        }
        return try {
            val remote = api.getCollections(typeCollection = type, page = page)
            val ids = remote.items.mapNotNull { it.kinopoiskId }
            // Сохраняем детали фильмов (упрощённо — по одному; для батча — см. batch-insert)
            val details = remote.items.mapNotNull {
                it.kinopoiskId?.let { id -> MovieDetailsEntity.fromModel(it) }
            }
            dao.insertMovieDetailsList(details)
            dao.insertCollection(
                CollectionEntity(
                    cacheKey = key,
                    type = type,
                    page = page,
                    total = remote.total,
                    totalPages = remote.totalPages,
                    movieIds = ids
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val movies = it.movieIds.mapNotNull { id -> dao.getMovieDetails(id)?.toModel() }
                it.toModel(movies)
            }
        }
    }

    // ---------------- Search ----------------

    suspend fun searchByKeyword(
        keyword: String,
        page: Int = 1,
        forceRefresh: Boolean = false
    ): SearchResponse? {
        val key = "$keyword:$page"
        val cached = dao.getSearch(key)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_SEARCH)) {
            val type = object : TypeToken<List<SearchResponseMovieItem>>() {}.type
            val films: List<SearchResponseMovieItem> = gson.fromJson(cached.filmsJson, type)
            return SearchResponse(
                keyword = cached.keyword,
                pagesCount = cached.pagesCount,
                searchFilmsCountResult = cached.searchFilmsCountResult,
                films = films
            )
        }
        return try {
            val remote = api.searchByKeyword(keyword = keyword, page = page)
            dao.insertSearch(
                SearchEntity(
                    cacheKey = key,
                    keyword = remote.keyword ?: keyword,
                    page = page,
                    pagesCount = remote.pagesCount ?: 0,
                    searchFilmsCountResult = remote.searchFilmsCountResult ?: 0,
                    filmsJson = gson.toJson(remote.films ?: emptyList<SearchResponseMovieItem>())
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val type = object : TypeToken<List<SearchResponseMovieItem>>() {}.type
                val films: List<SearchResponseMovieItem> = gson.fromJson(it.filmsJson, type)
                SearchResponse(
                    keyword = it.keyword,
                    pagesCount = it.pagesCount,
                    searchFilmsCountResult = it.searchFilmsCountResult,
                    films = films
                )
            }
        }
    }

    // ---------------- Similar ----------------

    suspend fun getSimilar(
        kinopoiskId: Int,
        forceRefresh: Boolean = false
    ): SimilarApiResponse? {
        val cached = dao.getSimilar(kinopoiskId)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_SIMILAR)) {
            val type = object : TypeToken<List<SimilarItem>>() {}.type
            val items: List<SimilarItem> = gson.fromJson(cached.itemsJson, type)
            return SimilarApiResponse(total = cached.total, items = items)
        }
        return try {
            val remote = api.getSimilar(kinopoiskId.toString())
            dao.insertSimilar(
                SimilarEntity(
                    kinopoiskId = kinopoiskId,
                    total = remote.total,
                    itemsJson = gson.toJson(remote.items)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val type = object : TypeToken<List<SimilarItem>>() {}.type
                val items: List<SimilarItem> = gson.fromJson(it.itemsJson, type)
                SimilarApiResponse(total = it.total, items = items)
            }
        }
    }

    // ---------------- Sequels ----------------

    suspend fun getSequelsAndPrequels(
        kinopoiskId: Int,
        forceRefresh: Boolean = false
    ): List<SequelsApiResponse>? {
        val cached = dao.getSequels(kinopoiskId)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_SEQUELS)) {
            val type = object : TypeToken<List<SequelsApiResponse>>() {}.type
            return gson.fromJson(cached.itemsJson, type)
        }
        return try {
            val remote = api.getSequelsAndPrequels(kinopoiskId.toString())
            dao.insertSequels(
                SequelsEntity(
                    kinopoiskId = kinopoiskId,
                    itemsJson = gson.toJson(remote)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val type = object : TypeToken<List<SequelsApiResponse>>() {}.type
                gson.fromJson(it.itemsJson, type)
            }
        }
    }

    // ---------------- Facts ----------------

    suspend fun getFacts(
        kinopoiskId: Int,
        forceRefresh: Boolean = false
    ): FactsApiResponse? {
        val cached = dao.getFacts(kinopoiskId)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_FACTS)) {
            val type = object : TypeToken<List<FactItem>>() {}.type
            val items: List<FactItem> = gson.fromJson(cached.itemsJson, type)
            return FactsApiResponse(total = cached.total, items = items)
        }
        return try {
            val remote = api.getFacts(kinopoiskId.toString())
            dao.insertFacts(
                FactsEntity(
                    kinopoiskId = kinopoiskId,
                    total = remote.total,
                    itemsJson = gson.toJson(remote.items)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val type = object : TypeToken<List<FactItem>>() {}.type
                val items: List<FactItem> = gson.fromJson(it.itemsJson, type)
                FactsApiResponse(total = it.total, items = items)
            }
        }
    }

    // ---------------- Images ----------------

    suspend fun getImages(
        kinopoiskId: Int,
        type: String = "POSTER",
        page: Int = 1,
        forceRefresh: Boolean = false
    ): ImageApiResponse? {
        val key = "$kinopoiskId:$type:$page"
        val cached = dao.getImages(key)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_IMAGES)) {
            val t = object : TypeToken<List<ImageItems>>() {}.type
            val items: List<ImageItems> = gson.fromJson(cached.itemsJson, t)
            return ImageApiResponse(total = cached.total, totalPages = cached.totalPages, items = items)
        }
        return try {
            val remote = api.getImages(kinopoiskId.toString(), page = page, type = type)
            dao.insertImages(
                ImageEntity(
                    cacheKey = key,
                    kinopoiskId = kinopoiskId,
                    type = type,
                    page = page,
                    total = remote.total,
                    totalPages = remote.totalPages,
                    itemsJson = gson.toJson(remote.items)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val t = object : TypeToken<List<ImageItems>>() {}.type
                val items: List<ImageItems> = gson.fromJson(it.itemsJson, t)
                ImageApiResponse(total = it.total, totalPages = it.totalPages, items = items)
            }
        }
    }


    // ---------------- Поиск по фильтру ----------------
    suspend fun searchByFilter(
        order: String = "RATING",
        type: String = "ALL",
        ratingFrom: Int = 0,
        ratingTo: Int = 10,
        yearFrom: Int = 1000,
        yearTo: Int = 3000,
        keyword: String? = null,
        page: Int = 1,
        forceRefresh: Boolean = false
    ): FilteredFilmsResponse? {
        val key = buildString {
            append(order).append('|')
            append(type).append('|')
            append(ratingFrom).append('|')
            append(ratingTo).append('|')
            append(yearFrom).append('|')
            append(yearTo).append('|')
            append(keyword ?: "").append('|')
            append(page)
        }

        val cached = dao.getSearchFilter(key)
        if (!forceRefresh && cached != null && isFresh(cached.cachedAt, CACHE_TTL_FILTER_SEARCH)) {
            val t = object : TypeToken<List<FilteredFilmItem>>() {}.type
            val items: List<FilteredFilmItem> = gson.fromJson(cached.itemsJson, t)
            return FilteredFilmsResponse(
                total = cached.total,
                totalPages = cached.totalPages,
                items = items
            )
        }

        return try {
            val remote = api.searchByFilter(
                order = order,
                type = type,
                ratingFrom = ratingFrom,
                ratingTo = ratingTo,
                yearFrom = yearFrom,
                yearTo = yearTo,
                keyword = keyword?.takeIf { it.isNotBlank() },
                page = page
            )
            dao.insertSearchFilter(
                SearchFilterEntity(
                    cacheKey = key,
                    order = order,
                    type = type,
                    ratingFrom = ratingFrom,
                    ratingTo = ratingTo,
                    yearFrom = yearFrom,
                    yearTo = yearTo,
                    keyword = keyword,
                    page = page,
                    total = remote.total,
                    totalPages = remote.totalPages,
                    itemsJson = gson.toJson(remote.items)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val t = object : TypeToken<List<FilteredFilmItem>>() {}.type
                val items: List<FilteredFilmItem> = gson.fromJson(it.itemsJson, t)
                FilteredFilmsResponse(
                    total = it.total,
                    totalPages = it.totalPages,
                    items = items
                )
            }
        }
    }


    // Поиск видео трейлеров тизеров и т.д.
    suspend fun getVideos(kinopoiskId: Int, forceRefresh: Boolean = false) : VideoApiResponse ? {
        val cached = dao.getVideoTrailers(kinopoiskId)
        if (!forceRefresh && isFresh(cached.cachedAt, CACHE_TTL_VIDEO_TRAILERS)) {
            val type = object : TypeToken<List<VideoItem>>() {}.type
            val items: List<VideoItem> = gson.fromJson(cached.itemsJson, type)
            return VideoApiResponse(items.size, items)
        }
        return try {
            val remote = api.getVideos(kinopoiskId.toString())
            dao.insertVideoTrailers(
                VideosEntity(
                    kinopoiskId = kinopoiskId,
                    total = remote.total,
                    itemsJson = gson.toJson(remote.items)
                )
            )
            remote
        } catch (e: Exception) {
            cached?.let {
                val type = object : TypeToken<List<VideoItem>>() {}.type
                val items: List<VideoItem> = gson.fromJson(cached.itemsJson, type)
                VideoApiResponse(items.size, items)
            }
        }
    }


    // ---------------- Очистка устаревшего кэша ----------------

    suspend fun cleanOldCache() {
        val now = System.currentTimeMillis()
        dao.clearOldMovieDetails(now - CACHE_TTL_MOVIE_DETAILS * 2)
        dao.clearOldCollections(now - CACHE_TTL_COLLECTION * 2)
        dao.clearOldSearches(now - CACHE_TTL_SEARCH * 2)
        dao.clearOldSearchFilters(now - CACHE_TTL_FILTER_SEARCH * 2)
        dao.clearOldVideoTrailers(now - CACHE_TTL_VIDEO_TRAILERS * 2)
    }




}