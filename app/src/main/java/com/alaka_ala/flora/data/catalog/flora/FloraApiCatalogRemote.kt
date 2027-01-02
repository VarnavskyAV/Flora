package com.alaka_ala.flora.data.catalog.flora

import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.domain.catalog.FloraCatalogPage
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemote
import com.alaka_ala.flora.domain.catalog.FloraCatalogRemoteException
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.floralib.FloraApi
import com.alaka_ala.floralib.FloraApiException
import com.alaka_ala.floralib.FloraFilm
import com.alaka_ala.floralib.FloraFilmSort
import kotlinx.coroutines.CancellationException

/**
 * Публичные каталог и подборки Flora. Авторизация не требуется и не
 * используется: запросы идут без токена, поэтому вкладка работает и без
 * аккаунта, и после выхода из него.
 */
class FloraApiCatalogRemote(
    private val api: FloraApi,
) : FloraCatalogRemote {

    override suspend fun collections(): List<FloraCatalogCollection> {
        return try {
            api.collections.list().map { collection ->
                FloraCatalogCollection(
                    id = collection.id,
                    title = collection.title?.trim()?.takeIf { it.isNotEmpty() }
                        ?: collection.id,
                    description = collection.description?.trim()?.takeIf { it.isNotEmpty() },
                    films = collection.items
                        .sortedBy { it.position }
                        .mapNotNull { item -> item.film?.toCatalogFilm() },
                )
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            throw FloraCatalogRemoteException(error.statusCode, error.message, error)
        }
    }

    override suspend fun films(
        query: String?,
        filter: FloraFilmFilter,
        page: Int,
        limit: Int,
    ): FloraCatalogPage {
        return try {
            val response = api.films.list(
                q = query?.trim()?.takeIf { it.isNotEmpty() },
                type = when (filter) {
                    FloraFilmFilter.ALL -> null
                    // Backend хранит тип в нотации Кинопоиска: FILM / TV_SERIES.
                    FloraFilmFilter.MOVIE -> "FILM"
                    FloraFilmFilter.SERIES -> "TV_SERIES"
                },
                sort = FloraFilmSort.RATING_KINOPOISK,
                order = "desc",
                page = page.coerceAtLeast(1),
                limit = limit.coerceIn(1, 100),
            )
            FloraCatalogPage(
                items = response.items.map { it.toCatalogFilm() },
                page = response.page,
                pages = response.pages.coerceAtLeast(1),
                total = response.total,
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            throw FloraCatalogRemoteException(error.statusCode, error.message, error)
        }
    }

    private fun FloraFilm.toCatalogFilm(): FloraCatalogFilm {
        val title = nameRu ?: nameEn ?: nameOriginal ?: ""
        val idKinopoisk = kinopoiskId
            ?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }
            ?.toInt()
        val stableId = id?.takeIf { it.isNotBlank() }
            ?: idKinopoisk?.toString()
            ?: "flora-" + (title.ifBlank { "film" } + "|" + (year ?: 0)).hashCode()
        return FloraCatalogFilm(
            id = stableId,
            kinopoiskId = idKinopoisk,
            title = title,
            originalTitle = nameOriginal?.trim()?.takeIf { it.isNotEmpty() },
            year = year,
            rating = ratingKinopoisk,
            posterUrl = posterUrl?.takeIf { it.isNotBlank() },
            posterPreviewUrl = posterUrlPreview?.takeIf { it.isNotBlank() },
            description = description?.takeIf { it.isNotBlank() }
                ?: shortDescription?.takeIf { it.isNotBlank() },
            type = MediaTypes.normalize(type),
            genres = genres,
            countries = countries,
        )
    }
}
