package dev.noloquideus.nothingplayer.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.noloquideus.nothingplayer.dna.AudioDnaDao
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaAnalysisTaskDao
import dev.noloquideus.nothingplayer.dna.AudioDnaAnalysisTaskEntity

@Database(entities = [TrackEntity::class, ArtistEntity::class, TrackArtistCrossRef::class, AudioDnaEntity::class, AudioDnaAnalysisTaskEntity::class, TrackAudioVariant::class, AlbumEntity::class, AlbumTrackEntity::class, ListeningDayEntity::class, ListeningSessionEntity::class, ListeningHourEntity::class], version = 23, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun artistDao(): ArtistDao
    abstract fun trackArtistDao(): TrackArtistDao
    abstract fun audioDnaDao(): AudioDnaDao
    abstract fun audioDnaAnalysisTaskDao(): AudioDnaAnalysisTaskDao
    abstract fun trackAudioVariantDao(): TrackAudioVariantDao
    abstract fun albumDao(): AlbumDao
    abstract fun listeningDayDao(): ListeningDayDao
    abstract fun listeningSessionDao(): ListeningSessionDao
    abstract fun listeningHourDao(): ListeningHourDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "nothing-player.db",
            ).addMigrations(*ALL_MIGRATIONS).build().also { instance = it }
        }

        /** The complete ordered migration set, also used by migration tests. */
        internal val ALL_MIGRATIONS: Array<Migration> by lazy { arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6,
            MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16,
            MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23,
        ) }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN lyrics TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tracks ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'DEVICE'")
                db.execSQL("ALTER TABLE tracks ADD COLUMN sourceUrl TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN localFilePath TEXT")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE tracks SET sortOrder = importedAt")
            }
        }
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS artists (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, normalizedName TEXT NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_artists_normalizedName ON artists(normalizedName)")
                db.execSQL("ALTER TABLE tracks ADD COLUMN artistId INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN audioHash TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN glyphMode TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN glyphIntensity REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN glyphEnabled INTEGER")
                db.execSQL("INSERT OR IGNORE INTO artists(name, normalizedName) SELECT artist, lower(trim(artist)) FROM tracks WHERE trim(artist) <> '' GROUP BY lower(trim(artist))")
                db.execSQL("UPDATE tracks SET artistId = (SELECT id FROM artists WHERE normalizedName = lower(trim(tracks.artist))) WHERE trim(artist) <> ''")
            }
        }
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS track_artists (trackUri TEXT NOT NULL, artistId INTEGER NOT NULL, PRIMARY KEY(trackUri, artistId), FOREIGN KEY(trackUri) REFERENCES tracks(uri) ON DELETE CASCADE, FOREIGN KEY(artistId) REFERENCES artists(id) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_track_artists_artistId ON track_artists(artistId)")
                db.execSQL("INSERT OR IGNORE INTO track_artists(trackUri, artistId) SELECT uri, artistId FROM tracks WHERE artistId IS NOT NULL")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN lyricsLrc TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tracks ADD COLUMN lyricsSource TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN lyricsUpdatedAt INTEGER")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN playCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN lastPlayedAt INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN totalPlayedMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tracks ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS audio_dna (trackUri TEXT NOT NULL PRIMARY KEY, sourceHash TEXT NOT NULL, analyzedAt INTEGER NOT NULL, bpm INTEGER NOT NULL, musicalKey TEXT NOT NULL, energy INTEGER NOT NULL, bass INTEGER NOT NULL, brightness INTEGER NOT NULL, warmth INTEGER NOT NULL, dynamic INTEGER NOT NULL, rhythmic INTEGER NOT NULL, atmospheric INTEGER NOT NULL, loudnessDbfs REAL NOT NULL, mood TEXT NOT NULL, waveform TEXT NOT NULL)")
            }
        }
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN activeAudioVariantId INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS track_audio_variants (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, trackUri TEXT NOT NULL, label TEXT NOT NULL, sourceType TEXT NOT NULL, sourceUrl TEXT, localFilePath TEXT, durationMs INTEGER NOT NULL, audioHash TEXT, addedAt INTEGER NOT NULL, FOREIGN KEY(trackUri) REFERENCES tracks(uri) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_track_audio_variants_trackUri ON track_audio_variants(trackUri)")
            }
        }
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN glyphCustomPresetId TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN eqEnabled INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN eqParametric INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN eqPreset TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN eqGains TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN crossfadeEnabled INTEGER")
                db.execSQL("ALTER TABLE tracks ADD COLUMN crossfadeDurationMs INTEGER")
            }
        }
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS albums (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS album_tracks (albumId INTEGER NOT NULL, trackUri TEXT NOT NULL, sortOrder INTEGER NOT NULL, glyphMode TEXT, glyphCustomPresetId TEXT, glyphIntensity REAL, eqEnabled INTEGER, eqParametric INTEGER, eqPreset TEXT, eqGains TEXT, crossfadeEnabled INTEGER, crossfadeDurationMs INTEGER, PRIMARY KEY(albumId, trackUri), FOREIGN KEY(albumId) REFERENCES albums(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(trackUri) REFERENCES tracks(uri) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_album_tracks_trackUri ON album_tracks(trackUri)")
            }
        }
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE albums ADD COLUMN artwork BLOB")
            }
        }
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS listening_days (day INTEGER NOT NULL, trackUri TEXT NOT NULL, title TEXT NOT NULL, artist TEXT NOT NULL, playedMs INTEGER NOT NULL, playCount INTEGER NOT NULL, PRIMARY KEY(day, trackUri))")
            }
        }
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_audioHash ON tracks(audioHash)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_sourceUrl ON tracks(sourceUrl)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_artistId ON tracks(artistId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_sortOrder ON tracks(sortOrder)")
            }
        }
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN waveformMedium TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN waveformFine TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN analysisVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN bpmConfidence REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN halfTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN doubleTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN keyConfidence REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN loudnessLufs REAL NOT NULL DEFAULT -70")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN truePeakDbtp REAL NOT NULL DEFAULT -70")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN crestFactorDb REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN loudnessRangeLu REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN energyNormalized INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN bassLow INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN bassMid INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN bassHigh INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN structureJson TEXT")
            }
        }
        internal val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN samplePeakDbfs REAL")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN spectralBandsJson TEXT")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN beatTimesJson TEXT")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN sampleRateHz INTEGER")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN channelCount INTEGER")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN analyzedDurationMs INTEGER")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN integratedLufsMeasured REAL")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN truePeakDbtpMeasured REAL")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN loudnessRangeLuMeasured REAL")
            }
        }
        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN progressSegmentStyle TEXT")
                db.execSQL("ALTER TABLE tracks ADD COLUMN progressBarStyle TEXT")
                db.execSQL("ALTER TABLE album_tracks ADD COLUMN progressSegmentStyle TEXT")
                db.execSQL("ALTER TABLE album_tracks ADD COLUMN progressBarStyle TEXT")
            }
        }
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN acousticness INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN danceability INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN instrumentalness INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN liveness INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN speechiness INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN valence INTEGER NOT NULL DEFAULT 0")
            }
        }
        internal val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS audio_dna_tasks (trackUri TEXT NOT NULL, sourceHash TEXT NOT NULL, mode TEXT NOT NULL, status TEXT NOT NULL, priority INTEGER NOT NULL, progress INTEGER NOT NULL, attempts INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, error TEXT, PRIMARY KEY(trackUri, sourceHash, mode))")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_dna_tasks_status ON audio_dna_tasks(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audio_dna_tasks_updatedAt ON audio_dna_tasks(updatedAt)")
            }
        }
        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE audio_dna ADD COLUMN dnaCategoryJson TEXT")
            }
        }
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS listening_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, startedAt INTEGER NOT NULL, weekday INTEGER NOT NULL, hourOfDay INTEGER NOT NULL, trackUri TEXT NOT NULL, title TEXT NOT NULL, artist TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listening_sessions_startedAt ON listening_sessions(startedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listening_sessions_trackUri ON listening_sessions(trackUri)")
            }
        }
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN deletedAt INTEGER")
            }
        }
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS listening_hours (day INTEGER NOT NULL, hour INTEGER NOT NULL, playedMs INTEGER NOT NULL, PRIMARY KEY(day, hour))")
            }
        }
    }
}
