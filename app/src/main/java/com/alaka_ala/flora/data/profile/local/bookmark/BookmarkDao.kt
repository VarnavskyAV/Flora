package com.alaka_ala.flora.data.profile.local.bookmark

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE kinopoiskId = :id")
    suspend fun deleteBookmark(id: Int)

    @Query("DELETE FROM bookmarks WHERE isBookmarked = 1")
    suspend fun clearBookmarks()

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE kinopoiskId = :id AND isBookmarked = 1)")
    suspend fun isBookmarked(id: Int): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE kinopoiskId = :id AND isHistory = 1)")
    suspend fun isHistory(id: Int): Boolean

    @Query("SELECT * FROM bookmarks WHERE isBookmarked = 1 ORDER BY kinopoiskId DESC")
    fun getBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isHistory = 1 ORDER BY kinopoiskId DESC")
    fun getHistory(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE kinopoiskId = :id LIMIT 1")
    suspend fun getById(id: Int): BookmarkEntity?
}
