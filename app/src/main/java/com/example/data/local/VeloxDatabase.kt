package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoEntity::class,
        FolderEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        BookmarkEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class VeloxDatabase : RoomDatabase() {
    abstract fun veloxDao(): VeloxDao

    companion object {
        @Volatile
        private var INSTANCE: VeloxDatabase? = null

        fun getInstance(context: Context): VeloxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloxDatabase::class.java,
                    "velox_player.db",
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}
