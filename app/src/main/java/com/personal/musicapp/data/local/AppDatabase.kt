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
        PlayHistoryEntity::class,
        CustomDspPresetEntity::class,
        TrackMetadataOverrideEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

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

        /**
         * Preserves all Phase 1 & Phase 2 data (playlists, favorites, mood tags, check-ins,
         * and 50%-rule play history) while adding custom_dsp_presets and track_metadata_overrides.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_dsp_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `speed` REAL NOT NULL,
                        `pitch` REAL NOT NULL,
                        `linkSpeedPitch` INTEGER NOT NULL,
                        `reverbPreset` TEXT NOT NULL,
                        `eqEnabled` INTEGER NOT NULL,
                        `eqBandsSerialized` TEXT NOT NULL,
                        `audio8DEnabled` INTEGER NOT NULL,
                        `audio8DRotationHz` REAL NOT NULL,
                        `rainVolume` REAL NOT NULL,
                        `windVolume` REAL NOT NULL,
                        `fireplaceVolume` REAL NOT NULL,
                        `vinylVolume` REAL NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_metadata_overrides` (
                        `trackId` INTEGER NOT NULL,
                        `title` TEXT,
                        `artist` TEXT,
                        `album` TEXT,
                        `albumArtist` TEXT,
                        `composer` TEXT,
                        `genre` TEXT,
                        `lyricist` TEXT,
                        `trackNumber` TEXT,
                        `discNumber` TEXT,
                        `year` TEXT,
                        `comment` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`)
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
