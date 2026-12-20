package com.example.lightsensorapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.lightsensorapp.data.model.LightReading

@Database(entities = [LightReading::class], version = 2, exportSchema = false)
abstract class LightDatabase : RoomDatabase() {
    abstract fun lightDao(): LightDao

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

        fun getDatabase(context: Context): LightDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LightDatabase::class.java,
                    "light_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
