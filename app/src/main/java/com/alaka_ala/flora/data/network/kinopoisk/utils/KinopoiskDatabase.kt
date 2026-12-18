package com.alaka_ala.flora.data.network.kinopoisk.utils

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.alaka_ala.flora.data.network.kinopoisk.entities.CollectionEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.FactsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.ImageEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.MovieDetailsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SearchEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SearchFilterEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SequelsEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.SimilarEntity
import com.alaka_ala.flora.data.network.kinopoisk.entities.VideosEntity
import com.alaka_ala.flora.data.network.kinopoisk.interfaces.KinopoiskDao

@Database(
    entities = [
        MovieDetailsEntity::class,
        CollectionEntity::class,
        SearchEntity::class,
        SimilarEntity::class,
        SequelsEntity::class,
        FactsEntity::class,
        ImageEntity::class,
        SearchFilterEntity::class,
        VideosEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class KinopoiskDatabase : RoomDatabase() {

    abstract fun kinopoiskDao(): KinopoiskDao

    companion object {
        @Volatile
        private var INSTANCE: KinopoiskDatabase? = null

        fun getInstance(context: Context): KinopoiskDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KinopoiskDatabase::class.java,
                    "kinopoisk_cache.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}