package com.futboltv.espn.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.futboltv.espn.data.local.dao.ChannelDao
import com.futboltv.espn.data.local.dao.FootballMatchDao
import com.futboltv.espn.data.local.dao.PlaylistDao
import com.futboltv.espn.data.local.dao.ServerConfigDao
import com.futboltv.espn.data.local.entities.ChannelEntity
import com.futboltv.espn.data.local.entities.FootballMatchEntity
import com.futboltv.espn.data.local.entities.PlaylistEntity
import com.futboltv.espn.data.local.entities.ServerConfigEntity

@Database(
    entities = [
        PlaylistEntity::class,
        ChannelEntity::class,
        FootballMatchEntity::class,
        ServerConfigEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun channelDao(): ChannelDao
    abstract fun footballMatchDao(): FootballMatchDao
    abstract fun serverConfigDao(): ServerConfigDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "espn_futbol_tv.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
