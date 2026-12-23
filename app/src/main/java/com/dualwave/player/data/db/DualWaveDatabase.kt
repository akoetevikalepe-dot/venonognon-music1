package com.dualwave.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackMetaEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class
    ],
    version = 1,
    exportSchema = true
)
abstract class DualWaveDatabase : RoomDatabase() {

    abstract fun dualWaveDao(): DualWaveDao

    companion object {
        @Volatile
        private var INSTANCE: DualWaveDatabase? = null

        fun getInstance(context: Context): DualWaveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DualWaveDatabase::class.java,
                    "dualwave_player.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
