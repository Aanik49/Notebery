package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NoteEntity::class, FlashcardEntity::class],
    version = 2,
    exportSchema = false
)
abstract class NoteberryDatabase : RoomDatabase() {
    abstract fun dao(): NoteberryDao

    companion object {
        @Volatile
        private var INSTANCE: NoteberryDatabase? = null

        fun getInstance(context: Context): NoteberryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoteberryDatabase::class.java,
                    "noteberry_offline_v1.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
