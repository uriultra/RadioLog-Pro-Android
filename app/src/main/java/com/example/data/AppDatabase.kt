package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Qso::class, LogProfile::class, AppSettings::class], version = 19, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun qsoDao(): QsoDao
    abstract fun logProfileDao(): LogProfileDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN saveCurrentSession INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            }
        }

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE qsos ADD COLUMN gridSquare TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN qrzApiKey TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN hasAcceptedPrivacyPolicy INTEGER NOT NULL DEFAULT 0")
            }
        }
        val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE log_profiles ADD COLUMN qrzApiKey TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE log_profiles ADD COLUMN qrzSyncCallsign TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Normalize app_settings schema across main and Free Version v15 databases without losing data.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `app_settings_new` (`id` INTEGER NOT NULL, `qrzUsername` TEXT NOT NULL, `qrzPassword` TEXT NOT NULL, `qrzApiKey` TEXT NOT NULL, `qrzLogSyncEnabled` INTEGER NOT NULL, `currentLogProfileId` INTEGER NOT NULL, `themeMode` INTEGER NOT NULL, `primaryColor` INTEGER NOT NULL, `defaultMode` TEXT NOT NULL, `animationsEnabled` INTEGER NOT NULL, `saveCurrentSession` INTEGER NOT NULL, `hasAcceptedPrivacyPolicy` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `app_settings_new` (`id`, `qrzUsername`, `qrzPassword`, `qrzApiKey`, `qrzLogSyncEnabled`, `currentLogProfileId`, `themeMode`, `primaryColor`, `defaultMode`, `animationsEnabled`, `saveCurrentSession`, `hasAcceptedPrivacyPolicy`) SELECT `id`, `qrzUsername`, `qrzPassword`, `qrzApiKey`, `qrzLogSyncEnabled`, `currentLogProfileId`, `themeMode`, `primaryColor`, `defaultMode`, `animationsEnabled`, `saveCurrentSession`, `hasAcceptedPrivacyPolicy` FROM `app_settings`"
                )
                db.execSQL("DROP TABLE `app_settings`")
                db.execSQL("ALTER TABLE `app_settings_new` RENAME TO `app_settings`")
            }
        }
        val MIGRATION_16_17 = object : androidx.room.migration.Migration(16, 17) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE qsos ADD COLUMN mySig TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN mySigInfo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN sig TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN sigInfo TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN qrzSyncPending INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_17_18 = object : androidx.room.migration.Migration(17, 18) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN liquidGlassEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE qsos ADD COLUMN txPower TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN myRig TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE qsos ADD COLUMN myAntenna TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "logbook_database"
                )
                .addMigrations(MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
