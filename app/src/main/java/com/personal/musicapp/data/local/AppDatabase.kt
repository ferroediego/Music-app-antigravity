package com.personal.musicapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackMetaEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        MoodTagEntity::class,
        TrackMoodCrossRef::class,
        MoodCheckInEntity::class,
        PlayHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Preserves all Phase 1 user data (favorites, playlists, play history) while ensuring
         * both track_moods (with indices) and mood_checkins tables exist cleanly in v2.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_moods` (
                        `trackId` INTEGER NOT NULL,
                        `moodKey` TEXT NOT NULL,
                        `valence` REAL NOT NULL,
                        `arousal` REAL NOT NULL,
                        `taggedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`, `moodKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_moods_trackId` ON `track_moods` (`trackId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_track_moods_moodKey` ON `track_moods` (`moodKey`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mood_checkins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `valence` REAL NOT NULL,
                        `arousal` REAL NOT NULL,
                        `label` TEXT NOT NULL,
                        `note` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_music_app.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
