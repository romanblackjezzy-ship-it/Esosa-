package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatRoomEntity::class,
        RoomMessageEntity::class,
        StoryEntity::class,
        CallLogEntity::class,
        ChannelCommentEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class EsosaDatabase : RoomDatabase() {
    abstract fun esosaDao(): EsosaDao

    companion object {
        @Volatile
        private var INSTANCE: EsosaDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_rooms ADD COLUMN photoUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE room_messages ADD COLUMN senderPhotoUrl TEXT")
                db.execSQL("ALTER TABLE room_messages ADD COLUMN status TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): EsosaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EsosaDatabase::class.java,
                    "esosa_chat.db"
                )
                    .addMigrations(MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
