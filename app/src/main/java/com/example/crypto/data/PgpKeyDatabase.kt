package com.example.crypto.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PgpKeyEntity::class], version = 1, exportSchema = false)
abstract class PgpKeyDatabase : RoomDatabase() {
    abstract fun pgpKeyDao(): PgpKeyDao

    companion object {
        @Volatile
        private var INSTANCE: PgpKeyDatabase? = null

        fun getDatabase(context: Context): PgpKeyDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PgpKeyDatabase::class.java,
                    "pgp_key_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
