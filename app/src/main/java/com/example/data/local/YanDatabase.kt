package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        SearchQueryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class YanDatabase : RoomDatabase() {
    abstract fun yanDao(): YanDao

    companion object {
        @Volatile
        private var INSTANCE: YanDatabase? = null

        fun getInstance(context: Context): YanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YanDatabase::class.java,
                    "yanhh3d_local.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
