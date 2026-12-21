package com.example

import android.app.AlarmManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.ReminderScheduler
import com.example.data.local.*
import com.example.data.repository.DaroYarRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DaroYarIntegrationTest {
    private lateinit var context: Context
    private lateinit var db: DaroYarDatabase
    private lateinit var repo: DaroYarRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DaroYarDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = DaroYarRepository(db.dao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `repository saves edits medicine adjusts stock and writes revision audit log`() = runBlocking {
        val profileId = repo.ensureDefaultProfile("مادر عزیز")
        val medId = repo.saveMedicineWithTimes(
            MedicineEntity(
                profileId = profileId,
                name = "لوزارتان",
                brandName = "Losar",
                doseAmount = "1",
                doseUnit = "قرص",
                category = MedicineCategories.HEART_BP,
                stockQuantity = 10.0,
                lowStockThreshold = 3.0,
                scheduleType = ScheduleTypes.MULTIPLE_DAILY
            ),
            times = listOf(8 to 0, 20 to 0)
        )

        val saved = repo.getMedicineWithTimes(medId)
        assertNotNull(saved)
        assertEquals(2, saved!!.times.size)

        val schedAt = System.currentTimeMillis()
        // Mark taken -> stock decreases from 10 to 9
        repo.recordIntake(medId, schedAt, IntakeStatus.TAKEN)
        assertEquals(9.0, repo.getMedicineWithTimes(medId)!!.medicine.stockQuantity!!, 0.001)

        // Correct status to SKIPPED -> stock restores to 10 AND revision audit entry is written
        repo.recordIntake(medId, schedAt, IntakeStatus.SKIPPED, revisionReason = "اصلاح دستی")
        assertEquals(10.0, repo.getMedicineWithTimes(medId)!!.medicine.stockQuantity!!, 0.001)
        val revisions = repo.observeRevisionsForMedicine(medId).first()
        assertEquals(1, revisions.size)
        assertEquals(IntakeStatus.TAKEN, revisions.first().previousStatus)
        assertEquals(IntakeStatus.SKIPPED, revisions.first().newStatus)

        // Editing the medicine must keep its history.
        repo.saveMedicineWithTimes(saved.medicine.copy(name = "لوزارتان ۵۰"), listOf(8 to 0))
        assertEquals(1, repo.observeIntakeLogsForMedicine(medId).first().size)
        repo.recordIntake(medId, schedAt, IntakeStatus.TAKEN)
        assertEquals(2, repo.observeRevisionsForMedicine(medId).first().size)
    }

    @Test
    fun `backup json export and import round trip preserves v2 fields`() = runBlocking {
        val profileId = repo.ensureDefaultProfile("پدر")
        repo.saveMedicineWithTimes(
            MedicineEntity(
                profileId = profileId,
                name = "متفورمین",
                activeIngredient = "Metformin",
                category = MedicineCategories.DIABETES,
                scheduleType = ScheduleTypes.EVERY_N_HOURS,
                intervalHours = 12,
                stockQuantity = 20.0
            ),
            times = listOf(9 to 0)
        )
        val json = repo.exportBackupJson()
        assertTrue(json.contains("Metformin"))
        assertTrue(json.contains("EVERY_N_HOURS"))

        val importedProfile = repo.importBackupJson(json).getOrThrow()
        val meds = repo.observeMedicines(importedProfile).first()
        assertEquals(1, meds.size)
        assertEquals("Metformin", meds.first().medicine.activeIngredient)
        assertEquals(12, meds.first().medicine.intervalHours)
        assertEquals(20.0, meds.first().medicine.stockQuantity!!, 0.001)
    }

    @Test
    fun `csv export includes UTF-8 BOM and Persian headers`() = runBlocking {
        val profileId = repo.ensureDefaultProfile("تست")
        val medId = repo.saveMedicineWithTimes(
            MedicineEntity(profileId = profileId, name = "آسپرین"),
            listOf(8 to 0)
        )
        repo.recordIntake(medId, System.currentTimeMillis(), IntakeStatus.TAKEN)
        val csv = repo.exportIntakeLogsCsv()
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("آسپرین"))
        assertTrue(csv.contains("مصرف شده"))
    }

    @Test
    fun `alarm scheduler registers distinct alarms and cancels old alarms cleanly`() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAm = shadowOf(alarmManager)
        val futureStart = System.currentTimeMillis() + 3_600_000L

        val med1 = MedicineWithTimes(
            medicine = MedicineEntity(id = 10L, profileId = 1L, name = "داروی اول", startDate = futureStart),
            times = listOf(MedicineTimeEntity(medicineId = 10L, hour = 8, minute = 0))
        )
        val med2 = MedicineWithTimes(
            medicine = MedicineEntity(id = 20L, profileId = 1L, name = "داروی دوم", startDate = futureStart),
            times = listOf(MedicineTimeEntity(medicineId = 20L, hour = 8, minute = 0))
        )

        ReminderScheduler.scheduleMedicineAlarms(context, med1)
        val afterFirst = shadowAm.scheduledAlarms.size
        assertTrue("Expected scheduled alarms for med1", afterFirst > 0)

        ReminderScheduler.scheduleMedicineAlarms(context, med2)
        assertTrue("Two medicines at same hour must schedule independently", shadowAm.scheduledAlarms.size > afterFirst)

        ReminderScheduler.cancelMedicineAlarms(context, 10L)
        ReminderScheduler.cancelMedicineAlarms(context, 20L)
        assertEquals(0, shadowAm.scheduledAlarms.size)
    }

    @Test
    fun `migration 1 to 2 preserves existing v1 medicine rows`() {
        val dbName = "migration_test_v1.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.delete()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS profiles (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, birthYear INTEGER, photoUri TEXT, isSimpleMode INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS medicines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, profileId INTEGER NOT NULL, name TEXT NOT NULL, form TEXT NOT NULL, doseAmount TEXT NOT NULL, doseUnit TEXT NOT NULL, mealRelation TEXT NOT NULL, durationType TEXT NOT NULL, durationDays INTEGER, endDate INTEGER, note TEXT NOT NULL, photoUri TEXT, soundUri TEXT, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS intake_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicineId INTEGER NOT NULL, scheduledAt INTEGER NOT NULL, takenAt INTEGER, status TEXT NOT NULL, note TEXT NOT NULL)")
                    db.execSQL("INSERT INTO profiles (id, name, isSimpleMode, createdAt) VALUES (1, 'مادر', 0, 1000)")
                    db.execSQL("INSERT INTO medicines (id, profileId, name, form, doseAmount, doseUnit, mealRelation, durationType, note, isActive, createdAt) VALUES (1, 1, 'داروی قدیمی', 'قرص', '1', 'قرص', 'بعد از غذا', 'UNLIMITED', '', 1, 1000)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqliteDb = helper.writableDatabase
        DaroYarDatabase.MIGRATION_1_2.migrate(sqliteDb)

        val cursor = sqliteDb.query("SELECT name, scheduleType, category, weeklyDaysMask FROM medicines WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("داروی قدیمی", cursor.getString(0))
        assertEquals("DAILY_FIXED", cursor.getString(1))
        assertEquals("عمومی", cursor.getString(2))
        assertEquals(127, cursor.getInt(3))
        cursor.close()
        helper.close()
        dbFile.delete()
    }
}
