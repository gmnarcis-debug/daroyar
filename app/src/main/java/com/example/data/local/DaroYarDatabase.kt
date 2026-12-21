package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProfileEntity::class,
        MedicineEntity::class,
        MedicineTimeEntity::class,
        IntakeLogEntity::class,
        IntakeLogRevisionEntity::class,
        DrugCatalogEntry::class,
        HealthRecordEntity::class,
        FamilyMemberEntity::class,
        VipStateEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DaroYarDatabase : RoomDatabase() {
    abstract fun dao(): DaroYarDao

    companion object {
        /**
         * Non-destructive migration from v1 to v2.
         * Preserves all existing profiles, medicines, schedules, intake logs, health records,
         * family members, and VIP state intact.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN brandName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medicines ADD COLUMN activeIngredient TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medicines ADD COLUMN category TEXT NOT NULL DEFAULT 'عمومی'")
                db.execSQL("ALTER TABLE medicines ADD COLUMN routeOfAdministration TEXT NOT NULL DEFAULT 'خوراکی'")
                db.execSQL("ALTER TABLE medicines ADD COLUMN startDate INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE medicines ADD COLUMN stockQuantity REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE medicines ADD COLUMN lowStockThreshold REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE medicines ADD COLUMN scheduleType TEXT NOT NULL DEFAULT 'DAILY_FIXED'")
                db.execSQL("ALTER TABLE medicines ADD COLUMN intervalHours INTEGER NOT NULL DEFAULT 8")
                db.execSQL("ALTER TABLE medicines ADD COLUMN intervalDays INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE medicines ADD COLUMN weeklyDaysMask INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE medicines ADD COLUMN monthlyDays TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medicines ADD COLUMN specificDates TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medicines ADD COLUMN cycleOnDays INTEGER NOT NULL DEFAULT 21")
                db.execSQL("ALTER TABLE medicines ADD COLUMN cycleOffDays INTEGER NOT NULL DEFAULT 7")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `intake_log_revisions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `intakeLogId` INTEGER NOT NULL,
                        `medicineId` INTEGER NOT NULL,
                        `previousStatus` TEXT NOT NULL,
                        `newStatus` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `changedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`intakeLogId`) REFERENCES `intake_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_intake_log_revisions_intakeLogId` ON `intake_log_revisions` (`intakeLogId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_intake_log_revisions_changedAt` ON `intake_log_revisions` (`changedAt`)")

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `drug_catalog` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `nameFa` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `brandName` TEXT NOT NULL,
                        `activeIngredient` TEXT NOT NULL,
                        `form` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `sourceName` TEXT NOT NULL,
                        `sourceVersion` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drug_catalog_nameFa` ON `drug_catalog` (`nameFa`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drug_catalog_nameEn` ON `drug_catalog` (`nameEn`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_drug_catalog_activeIngredient` ON `drug_catalog` (`activeIngredient`)")
            }
        }

        @Volatile
        private var INSTANCE: DaroYarDatabase? = null

        fun getInstance(context: Context): DaroYarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DaroYarDatabase::class.java,
                    "daroyar_database.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
