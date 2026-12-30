package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoritesRepositoryImpl(
    private val store: ProfileStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: ProfileLog = AndroidProfileLog,
) : FavoritesRepository {

    private val userId = LOCAL_USER_ID

    override fun observeFavorites(): Flow<List<FavoriteItem>> =
        store.favoriteItemDao.observeActive(userId).map { rows -> rows.map { it.toDomain() } }

    override fun observeIsFavorite(filmId: Int): Flow<Boolean> =
        store.favoriteItemDao.observeIsFavorite(userId, filmId)

    override suspend fun isFavorite(filmId: Int): Boolean =
        store.favoriteItemDao.isFavorite(userId, filmId)

    override suspend fun getByFilm(filmId: Int): FavoriteItem? =
        store.favoriteItemDao.getByFilm(userId, filmId)?.toDomain()

    override suspend fun addFavorite(item: FavoriteItem) {
        require(item.filmId > 0) { "filmId must be positive" }
        val normalized = item.copy(
            userId = userId,
            type = MediaTypes.normalize(item.type),
            title = item.title.trim().take(500),
            posterUrl = item.posterUrl?.trim()?.takeIf { it.isNotEmpty() },
            addedAt = if (item.addedAt > 0L) item.addedAt else now(),
            isFavorite = true,
            genres = item.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20),
        )
        store.favoriteItemDao.upsert(normalized.toEntity())
        log.action("favorite_added")
    }

    override suspend fun removeFavorite(filmId: Int, type: String?) {
        val timestamp = now()
        if (type == null) {
            store.favoriteItemDao.deactivateAllTypes(userId, filmId, timestamp)
        } else {
            store.favoriteItemDao.deactivate(userId, filmId, MediaTypes.normalize(type), timestamp)
        }
        log.action("favorite_removed")
    }

    override suspend fun clear() {
        store.favoriteItemDao.clearActive(userId, now())
        log.action("favorites_cleared")
    }
}
