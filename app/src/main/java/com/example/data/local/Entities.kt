package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val birthYear: Int? = null,
    val photoUri: String? = null,
    val isSimpleMode: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "medicines",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class MedicineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val form: String = MedicineForms.TABLET,
    val doseAmount: String = "1",
    val doseUnit: String = "قرص",
    val mealRelation: String = MealRelations.ANY,
    val durationType: String = DurationTypes.UNLIMITED,
    val durationDays: Int? = null,
    val endDate: Long? = null,
    val note: String = "",
    val photoUri: String? = null,
    val soundUri: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    // --- Added in DB v2 via safe MIGRATION_1_2 ---
    val brandName: String = "",
    val activeIngredient: String = "",
    val category: String = MedicineCategories.GENERAL,
    val routeOfAdministration: String = AdministrationRoutes.ORAL,
    val startDate: Long? = null,
    val stockQuantity: Double? = null,
    val lowStockThreshold: Double? = null,
    val scheduleType: String = ScheduleTypes.DAILY_FIXED,
    val intervalHours: Int = 8,
    val intervalDays: Int = 1,
    val weeklyDaysMask: Int = 127, // All 7 days (Sat..Fri)
    val monthlyDays: String = "",  // CSV Jalali day numbers, e.g. "1,15"
    val specificDates: String = "", // CSV Jalali keys, e.g. "1405-10-05,1405-10-12"
    val cycleOnDays: Int = 21,
    val cycleOffDays: Int = 7
)

@Entity(
    tableName = "medicine_times",
    foreignKeys = [
        ForeignKey(
            entity = MedicineEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("medicineId")]
)
data class MedicineTimeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val hour: Int,
    val minute: Int
)

@Entity(
    tableName = "intake_logs",
    foreignKeys = [
        ForeignKey(
            entity = MedicineEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("medicineId"), Index("scheduledAt")]
)
data class IntakeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicineId: Long,
    val scheduledAt: Long,
    val takenAt: Long? = null,
    val status: String = IntakeStatus.TAKEN,
    val note: String = ""
)

/**
 * Audit trail recording every manual correction/change to an intake log entry.
 */
@Entity(
    tableName = "intake_log_revisions",
    foreignKeys = [
        ForeignKey(
            entity = IntakeLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["intakeLogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("intakeLogId"), Index("changedAt")]
)
data class IntakeLogRevisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val intakeLogId: Long,
    val medicineId: Long,
    val previousStatus: String,
    val newStatus: String,
    val reason: String = "",
    val changedAt: Long = System.currentTimeMillis()
)

/**
 * Architecture for an updatable bilingual (Persian / English) drug reference catalog.
 * Only populate from verified authoritative sources (e.g. Iran FDA / official pharmacopoeia).
 */
@Entity(
    tableName = "drug_catalog",
    indices = [Index("nameFa"), Index("nameEn"), Index("activeIngredient")]
)
data class DrugCatalogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameFa: String,
    val nameEn: String,
    val brandName: String = "",
    val activeIngredient: String = "",
    val form: String = MedicineForms.TABLET,
    val category: String = MedicineCategories.GENERAL,
    val sourceName: String,
    val sourceVersion: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "health_records",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index("recordedAt")]
)
data class HealthRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val type: String = HealthTypes.BP,
    val value1: Double = 0.0,
    val value2: Double = 0.0,
    val note: String = "",
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "family_members",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class FamilyMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val contact: String,
    val role: String = FamilyRoles.VIEWER,
    val linkedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vip_state")
data class VipStateEntity(
    @PrimaryKey val id: Int = 1,
    val isVip: Boolean = false,
    val purchasedAt: Long? = null,
    val purchaseToken: String? = null,
    val lastVerifiedAt: Long? = null
)

data class MedicineWithTimes(
    @Embedded val medicine: MedicineEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "medicineId"
    )
    val times: List<MedicineTimeEntity>
)

object ScheduleTypes {
    const val DAILY_FIXED = "DAILY_FIXED"
    const val MULTIPLE_DAILY = "MULTIPLE_DAILY"
    const val EVERY_N_HOURS = "EVERY_N_HOURS"
    const val EVERY_N_DAYS = "EVERY_N_DAYS"
    const val ALTERNATE_DAYS = "ALTERNATE_DAYS"
    const val WEEKLY = "WEEKLY"
    const val MONTHLY = "MONTHLY"
    const val SPECIFIC_DATES = "SPECIFIC_DATES"
    const val CYCLIC = "CYCLIC"

    val all = listOf(
        DAILY_FIXED,
        MULTIPLE_DAILY,
        EVERY_N_HOURS,
        EVERY_N_DAYS,
        ALTERNATE_DAYS,
        WEEKLY,
        MONTHLY,
        SPECIFIC_DATES,
        CYCLIC
    )

    fun label(type: String): String = when (type) {
        DAILY_FIXED -> "هر روز"
        MULTIPLE_DAILY -> "چند بار در روز"
        EVERY_N_HOURS -> "هر چند ساعت"
        EVERY_N_DAYS -> "هر چند روز"
        ALTERNATE_DAYS -> "یک‌روزدرمیان"
        WEEKLY -> "هفتگی"
        MONTHLY -> "ماهانه (شمسی)"
        SPECIFIC_DATES -> "تاریخ‌های مشخص"
        CYCLIC -> "دوره‌ای (مصرف/استراحت)"
        else -> type
    }
}

object MedicineCategories {
    const val GENERAL = "عمومی"
    const val HEART_BP = "قلب و فشار خون"
    const val DIABETES = "قند و دیابت"
    const val SUPPLEMENT = "ویتامین و مکمل"
    const val PAIN = "مسکن و ضدالتهاب"
    const val DIGESTIVE = "گوارش"
    const val RESPIRATORY = "تنفسی"
    const val NEURO = "اعصاب و خواب"

    val all = listOf(GENERAL, HEART_BP, DIABETES, SUPPLEMENT, PAIN, DIGESTIVE, RESPIRATORY, NEURO)
}

object AdministrationRoutes {
    const val ORAL = "خوراکی"
    const val INJECTION = "تزریقی"
    const val TOPICAL = "موضعی"
    const val INHALED = "استنشاقی"
    const val EYE_EAR = "چشمی / گوشی"
    const val SUBLINGUAL = "زیرزبانی"

    val all = listOf(ORAL, INJECTION, TOPICAL, INHALED, EYE_EAR, SUBLINGUAL)
}

object MedicineForms {
    const val TABLET = "قرص"
    const val CAPSULE = "کپسول"
    const val SYRUP = "شربت"
    const val DROPS = "قطره"
    const val INJECTION = "آمپول"
    const val SPRAY = "اسپری"

    val all = listOf(TABLET, CAPSULE, SYRUP, DROPS, INJECTION, SPRAY)

    fun defaultUnit(form: String): String = when (form) {
        TABLET -> "قرص"
        CAPSULE -> "کپسول"
        SYRUP -> "میلی‌لیتر"
        DROPS -> "قطره"
        INJECTION -> "عدد"
        SPRAY -> "پاف"
        else -> "عدد"
    }
}

object MealRelations {
    const val BEFORE = "قبل از غذا"
    const val WITH = "همراه غذا"
    const val AFTER = "بعد از غذا"
    const val ANY = "فرقی ندارد"

    val all = listOf(BEFORE, WITH, AFTER, ANY)
}

object DurationTypes {
    const val UNLIMITED = "UNLIMITED"
    const val DAYS = "DAYS"
    const val UNTIL_DATE = "UNTIL_DATE"
}

object IntakeStatus {
    const val TAKEN = "TAKEN"
    const val MISSED = "MISSED"
    const val SKIPPED = "SKIPPED"
    const val SNOOZED = "SNOOZED"
    const val MANUAL = "MANUAL"

    fun label(status: String): String = when (status) {
        TAKEN, MANUAL -> "مصرف شده"
        MISSED -> "فراموش شده"
        SKIPPED -> "مصرف نشده"
        SNOOZED -> "به تعویق افتاده"
        else -> "در انتظار"
    }
}

object HealthTypes {
    const val BP = "BP"
    const val SUGAR = "SUGAR"
    const val WEIGHT = "WEIGHT"
    const val PULSE = "PULSE"
    const val NOTE = "NOTE"

    fun label(type: String): String = when (type) {
        BP -> "فشار خون"
        SUGAR -> "قند خون"
        WEIGHT -> "وزن"
        PULSE -> "نبض"
        NOTE -> "یادداشت"
        else -> type
    }

    fun unit(type: String): String = when (type) {
        BP -> "mmHg"
        SUGAR -> "mg/dL"
        WEIGHT -> "کیلوگرم"
        PULSE -> "در دقیقه"
        else -> ""
    }
}

object FamilyRoles {
    const val OWNER = "OWNER"
    const val VIEWER = "VIEWER"

    fun label(role: String): String = when (role) {
        OWNER -> "مالک (دسترسی کامل)"
        VIEWER -> "ناظر (مشاهده گزارش)"
        else -> role
    }
}

object FreeLimits {
    const val MAX_PROFILES = 1
    const val MAX_MEDICINES = 5
    const val MAX_FAMILY_MEMBERS = 1
    const val HISTORY_DAYS = 7
}
