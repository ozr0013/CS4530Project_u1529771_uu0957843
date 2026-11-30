package com.cs4530.drawingapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DrawingEntity::class], version = 3, exportSchema = false)
abstract class DrawingDatabase : RoomDatabase() {

    abstract fun drawingDao(): DrawingDao

    companion object {
        /** Phase 4: remember which cloud backup each local drawing belongs to. */
        /** Each account sees only its own drawings on a shared device. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drawings ADD COLUMN ownerUid TEXT")
                // Drawings already backed up belong to the account that backed them up.
                db.execSQL("UPDATE drawings SET ownerUid = cloudOwnerId WHERE cloudOwnerId IS NOT NULL")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE drawings ADD COLUMN cloudDocId TEXT")
                db.execSQL("ALTER TABLE drawings ADD COLUMN cloudOwnerId TEXT")
            }
        }

        @Volatile
        private var INSTANCE: DrawingDatabase? = null

        fun getDatabase(context: Context): DrawingDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    DrawingDatabase::class.java,
                    "drawing_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
