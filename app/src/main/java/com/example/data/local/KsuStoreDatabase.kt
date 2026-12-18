package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RepositoryEntity::class,
        ModuleEntity::class,
        DownloadEntity::class,
        FavoriteEntity::class,
        RecentlyViewedEntity::class,
        TrackedInstalledEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KsuStoreDatabase : RoomDatabase() {
    abstract fun repositoryDao(): RepositoryDao
    abstract fun moduleDao(): ModuleDao
    abstract fun downloadDao(): DownloadDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao
    abstract fun trackedInstalledDao(): TrackedInstalledDao

    companion object {
        @Volatile
        private var INSTANCE: KsuStoreDatabase? = null

        fun getInstance(context: Context): KsuStoreDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KsuStoreDatabase::class.java,
                    "ksu_store.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
