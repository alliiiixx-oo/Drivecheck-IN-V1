package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [InspectionEntity::class, ChecklistTemplateEntity::class],
    version = 2,
    exportSchema = false
)
abstract class DrivecheckDatabase : RoomDatabase() {
    abstract fun inspectionDao(): InspectionDao
    abstract fun checklistTemplateDao(): ChecklistTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: DrivecheckDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `checklist_templates` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `carType` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `itemsJson` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): DrivecheckDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DrivecheckDatabase::class.java,
                    "drivecheck_in_offline.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
