package com.example.lightsensorapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.lightsensorapp.data.model.LightReading
import com.example.lightsensorapp.data.model.SessionEntity
import com.example.lightsensorapp.data.model.SpotReadingEntity

@Database(
    entities = [LightReading::class, SessionEntity::class, SpotReadingEntity::class],
    version = 5,
    exportSchema = false
)
abstract class LightDatabase : RoomDatabase() {
    abstract fun lightDao(): LightDao
    abstract fun sessionDao(): SessionDao
    abstract fun spotReadingDao(): SpotReadingDao

    companion object {
        @Volatile
        private var INSTANCE: LightDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE light_readings ADD COLUMN proximity_covered INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE light_readings ADD COLUMN pitch_deg REAL")
                db.execSQL("ALTER TABLE light_readings ADD COLUMN azimuth_deg REAL")
                db.execSQL("ALTER TABLE light_readings ADD COLUMN motion_score REAL")
                db.execSQL("ALTER TABLE light_readings ADD COLUMN battery_temp_c REAL")
                db.execSQL("ALTER TABLE light_readings ADD COLUMN environment_label TEXT NOT NULL DEFAULT 'Unknown'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recording_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `sample_count` INTEGER NOT NULL,
                        `min_lux` REAL,
                        `max_lux` REAL,
                        `avg_lux` REAL
                    )
                    """.trimIndent()
                )

                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO `recording_sessions` " +
                        "(`id`, `name`, `created_at`, `notes`, `sample_count`) " +
                        "VALUES (1, 'Default Session', $now, 'Legacy readings', 0)"
                )

                db.execSQL("ALTER TABLE `light_readings` ADD COLUMN `session_id` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `light_readings` ADD COLUMN `sample_interval_ms` INTEGER NOT NULL DEFAULT 1000")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_light_readings_session_id` ON `light_readings` (`session_id`)")

                // Backfill summary stats for the migrated Default Session.
                db.execSQL(
                    """
                    UPDATE `recording_sessions`
                    SET
                        `created_at` = COALESCE((SELECT MIN(`timestamp`) FROM `light_readings` WHERE `session_id` = 1), `created_at`),
                        `sample_count` = (SELECT COUNT(*) FROM `light_readings` WHERE `session_id` = 1),
                        `min_lux` = (SELECT MIN(`lux`) FROM `light_readings` WHERE `session_id` = 1),
                        `max_lux` = (SELECT MAX(`lux`) FROM `light_readings` WHERE `session_id` = 1),
                        `avg_lux` = (SELECT AVG(`lux`) FROM `light_readings` WHERE `session_id` = 1)
                    WHERE `id` = 1
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE light_readings ADD COLUMN bookmark_note TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `spot_readings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `spot_label` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `hour_of_day` INTEGER NOT NULL,
                        `calibrated_lux` REAL NOT NULL,
                        `azimuth_deg` REAL,
                        `pitch_deg` REAL,
                        `environment_label` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): LightDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LightDatabase::class.java,
                    "light_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
