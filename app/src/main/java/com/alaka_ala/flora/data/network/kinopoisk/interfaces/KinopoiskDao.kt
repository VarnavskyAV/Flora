package com.alaka_ala.flora.data.network.kinopoisk.interfaces

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.alaka_ala.flora.data.network.kinopoisk.entities.*

@Dao
interface KinopoiskDao {

    // ---- MovieDetails ----
    @Query("SELECT * FROM movie_details WHERE kinopoiskId = :id LIMIT 1")
    suspend fun getMovieDetails(id: Int): MovieDetailsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovieDetails(item: MovieDetailsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovieDetailsList(items: List<MovieDetailsEntity>)

    // ---- Collections ----
    @Query("SELECT * FROM collections WHERE cacheKey = :key LIMIT 1")
    suspend fun getCollection(key: String): CollectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(item: CollectionEntity)

    // ---- Search ----
    @Query("SELECT * FROM searches WHERE cacheKey = :key LIMIT 1")
    suspend fun getSearch(key: String): SearchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearch(item: SearchEntity)

    // ---- Search Filters (новый кэш) ----
    @Query("SELECT * FROM search_filters WHERE cacheKey = :key LIMIT 1")
    suspend fun getSearchFilter(key: String): SearchFilterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearchFilter(item: SearchFilterEntity)

    // ---- Similar ----
    @Query("SELECT * FROM similar WHERE kinopoiskId = :id LIMIT 1")
    suspend fun getSimilar(id: Int): SimilarEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSimilar(item: SimilarEntity)

    // ---- Sequels ----
    @Query("SELECT * FROM sequels WHERE kinopoiskId = :id LIMIT 1")
    suspend fun getSequels(id: Int): SequelsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSequels(item: SequelsEntity)

    // ---- Facts ----
    @Query("SELECT * FROM facts WHERE kinopoiskId = :id LIMIT 1")
    suspend fun getFacts(id: Int): FactsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFacts(item: FactsEntity)

    // ---- Images ----
    @Query("SELECT * FROM images WHERE cacheKey = :key LIMIT 1")
    suspend fun getImages(key: String): ImageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImages(item: ImageEntity)


    // ---- Video trailers ----
    @Query("SELECT * FROM video_trailers WHERE kinopoiskId = :kinopoiskId")
    suspend fun getVideoTrailers(kinopoiskId: Int): VideosEntity

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideoTrailers(items: VideosEntity)



    // ---- Очистка устаревших записей ----
    @Query("DELETE FROM movie_details WHERE lastUpdated < :threshold")
    suspend fun clearOldMovieDetails(threshold: Long)

    @Query("DELETE FROM collections WHERE cachedAt < :threshold")
    suspend fun clearOldCollections(threshold: Long)

    @Query("DELETE FROM searches WHERE cachedAt < :threshold")
    suspend fun clearOldSearches(threshold: Long)

    @Query("DELETE FROM search_filters WHERE cachedAt < :threshold")
    suspend fun clearOldSearchFilters(threshold: Long)

    @Query("DELETE FROM video_trailers WHERE cachedAt < :threshold")
    suspend fun clearOldVideoTrailers(threshold: Long)


}