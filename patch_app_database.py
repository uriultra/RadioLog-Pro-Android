import re

with open('app/src/main/java/com/example/data/AppDatabase.kt', 'r') as f:
    content = f.read()

# Update version to 12
content = content.replace("version = 11", "version = 12")

# Add MIGRATION_11_12
target = """        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE qsos ADD COLUMN gridSquare TEXT NOT NULL DEFAULT ''")
            }
        }"""
replacement = """        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE qsos ADD COLUMN gridSquare TEXT NOT NULL DEFAULT ''")
            }
        }
        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN qrzApiKey TEXT NOT NULL DEFAULT ''")
            }
        }"""
content = content.replace(target, replacement)

# Add to migrations
target2 = ".addMigrations(MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)"
replacement2 = ".addMigrations(MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12)"
content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/data/AppDatabase.kt', 'w') as f:
    f.write(content)
