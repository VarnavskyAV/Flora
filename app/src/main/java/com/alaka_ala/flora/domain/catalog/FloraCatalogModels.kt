package com.alaka_ala.flora.domain.catalog

/**
 * Дополнительный каталог Flora. Не заменяет Kinopoisk-каталог: используется
 * только на отдельной вкладке и не влияет на главную, поиск и детали.
 */
data class FloraCatalogFilm(
    val id: String,
    val kinopoiskId: Int? = null,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val posterUrl: String? = null,
    val posterPreviewUrl: String? = null,
    val description: String? = null,
    /** Нормализованный тип: movie/series. */
    val type: String = "movie",
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
) {
    /** Для карточек предпочитаем лёгкий постер, как и в остальном приложении. */
    val cardPosterUrl: String?
        get() = posterPreviewUrl?.takeIf { it.isNotBlank() }
            ?: posterUrl?.takeIf { it.isNotBlank() }
}

data class FloraCatalogCollection(
    val id: String,
    val title: String,
    val description: String? = null,
    val films: List<FloraCatalogFilm> = emptyList(),
)

data class FloraCatalogPage(
    val items: List<FloraCatalogFilm> = emptyList(),
    val page: Int = 1,
    val pages: Int = 1,
    val total: Int = 0,
)

enum class FloraFilmFilter {
    ALL,
    MOVIE,
    SERIES,
}

enum class FloraCatalogError {
    NETWORK,
    SERVER,
    NOT_FOUND,
    UNKNOWN,
}

sealed interface FloraCatalogResult<out T> {
    data class Success<T>(
        val value: T,
        val fromCache: Boolean = false,
        val offline: Boolean = false,
    ) : FloraCatalogResult<T>

    data class Failure(val error: FloraCatalogError) : FloraCatalogResult<Nothing>
}

/** Абстракция над Flora API: репозиторий и тесты не зависят от FloraLib. */
interface FloraCatalogRemote {
    suspend fun collections(): List<FloraCatalogCollection>

    suspend fun films(
        query: String?,
        filter: FloraFilmFilter,
        page: Int,
        limit: Int,
    ): FloraCatalogPage
}

class FloraCatalogRemoteException(
    val statusCode: Int,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

data class CachedFloraCollections(
    val savedAt: Long,
    val items: List<FloraCatalogCollection>,
)

data class CachedFloraPage(
    val savedAt: Long,
    val page: FloraCatalogPage,
)

/** Кэш каталога. Технические данные, в профиль и экспорт не входят. */
interface FloraCatalogCache {
    fun readCollections(): CachedFloraCollections?

    fun writeCollections(savedAt: Long, items: List<FloraCatalogCollection>)

    fun readPage(page: Int): CachedFloraPage?

    fun writePage(page: Int, savedAt: Long, pageData: FloraCatalogPage)
}
