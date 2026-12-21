package com.example.data.repository

import com.example.data.local.*
import com.example.util.PersianCalendar
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.example.domain.ScheduleCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class DaroYarRepository(private val dao: DaroYarDao, private val db: RoomDatabase? = null) {
    private suspend fun <T> tx(block: suspend () -> T): T =
        if (db != null) db.withTransaction { block() } else block()

    val profiles: Flow<List<ProfileEntity>> = dao.observeProfiles()

    val vipState: Flow<VipStateEntity> = dao.observeVipState().map {
        it ?: VipStateEntity(id = 1, isVip = false)
    }

    fun observeMedicines(profileId: Long): Flow<List<MedicineWithTimes>> =
        dao.observeMedicinesForProfile(profileId)

    fun observeIntakeLogs(profileId: Long): Flow<List<IntakeLogEntity>> =
        dao.observeIntakeLogsForProfile(profileId)

    fun observeIntakeLogsForMedicine(medicineId: Long): Flow<List<IntakeLogEntity>> =
        dao.observeIntakeLogsForMedicine(medicineId)

    fun observeRevisionsForMedicine(medicineId: Long): Flow<List<IntakeLogRevisionEntity>> =
        dao.observeRevisionsForMedicine(medicineId)

    fun searchDrugCatalog(query: String): Flow<List<DrugCatalogEntry>> =
        dao.searchDrugCatalog(query.trim())

    fun observeHealthRecords(profileId: Long): Flow<List<HealthRecordEntity>> =
        dao.observeHealthRecords(profileId)

    fun observeFamilyMembers(profileId: Long): Flow<List<FamilyMemberEntity>> =
        dao.observeFamilyMembers(profileId)

    suspend fun getAllProfiles(): List<ProfileEntity> = dao.getAllProfiles()

    suspend fun getProfileById(id: Long): ProfileEntity? = dao.getProfileById(id)

    suspend fun ensureDefaultProfile(name: String): Long {
        val existing = dao.getAllProfiles()
        if (existing.isNotEmpty()) return existing.first().id
        return dao.insertProfile(ProfileEntity(name = name))
    }

    suspend fun saveProfile(profile: ProfileEntity): Long {
        return if (profile.id == 0L) {
            dao.insertProfile(profile)
        } else {
            dao.updateProfile(profile)
            profile.id
        }
    }

    suspend fun deleteProfile(profile: ProfileEntity) = dao.deleteProfile(profile)

    suspend fun getMedicineWithTimes(id: Long): MedicineWithTimes? = dao.getMedicineWithTimes(id)

    suspend fun getAllActiveMedicines(): List<MedicineWithTimes> = dao.getAllActiveMedicines()

    suspend fun countMedicinesForProfile(profileId: Long): Int =
        dao.countMedicinesForProfile(profileId)

    suspend fun saveMedicineWithTimes(
        medicine: MedicineEntity,
        times: List<Pair<Int, Int>>
    ): Long = tx {
        val rowId = dao.insertMedicine(medicine)
        val id = if (medicine.id > 0L) medicine.id else rowId
        dao.deleteTimesForMedicine(id)
        val entities = times.distinct().sortedWith(compareBy({ it.first }, { it.second }))
            .map { (h, m) -> MedicineTimeEntity(medicineId = id, hour = h, minute = m) }
        if (entities.isNotEmpty()) {
            dao.insertMedicineTimes(entities)
        }
        id
    }

    suspend fun setMedicineActive(id: Long, isActive: Boolean) =
        dao.setMedicineActive(id, isActive)

    suspend fun updateMedicineStock(id: Long, newStock: Double?) =
        dao.updateMedicineStock(id, newStock?.coerceAtLeast(0.0))

    suspend fun deleteMedicine(id: Long) = dao.deleteMedicineById(id)

    /**
     * Records or updates an intake log entry, automatically appending an audit revision
     * when modifying an existing status, and updating stock when transitioning to/from TAKEN.
     */
    suspend fun recordIntake(
        medicineId: Long,
        scheduledAt: Long,
        status: String,
        takenAt: Long? = System.currentTimeMillis(),
        note: String = "",
        revisionReason: String = ""
    ) = tx<Unit> {
        // The medicine may have been deleted while its notification was still visible.
        if (dao.getMedicineWithTimes(medicineId) == null) return@tx
        val existing = dao.findIntakeLog(medicineId, scheduledAt)
        val wasTaken = existing?.status == IntakeStatus.TAKEN || existing?.status == IntakeStatus.MANUAL
        val nowTaken = status == IntakeStatus.TAKEN || status == IntakeStatus.MANUAL

        val entity = IntakeLogEntity(
            id = existing?.id ?: 0,
            medicineId = medicineId,
            scheduledAt = scheduledAt,
            takenAt = if (nowTaken) takenAt else null,
            status = status,
            note = note.ifBlank { existing?.note ?: "" }
        )
        val logId = dao.insertIntakeLog(entity)

        // Append revision audit entry when status changes on an existing log
        if (existing != null && existing.status != status) {
            dao.insertIntakeRevision(
                IntakeLogRevisionEntity(
                    intakeLogId = if (logId > 0L) logId else existing.id,
                    medicineId = medicineId,
                    previousStatus = existing.status,
                    newStatus = status,
                    reason = revisionReason
                )
            )
        }

        // Automatically adjust stock quantity safely
        if (wasTaken != nowTaken) {
            val med = dao.getMedicineWithTimes(medicineId)?.medicine
            val currentStock = med?.stockQuantity
            if (currentStock != null) {
                val doseVal = ScheduleCalculator.parseDose(med.doseAmount)
                val updated = if (nowTaken) (currentStock - doseVal).coerceAtLeast(0.0) else currentStock + doseVal
                dao.updateMedicineStock(medicineId, updated)
            }
        }
    }

    suspend fun isDoseHandled(medicineId: Long, scheduledAt: Long): Boolean =
        dao.findIntakeLog(medicineId, scheduledAt)?.status in
            listOf(IntakeStatus.TAKEN, IntakeStatus.MANUAL, IntakeStatus.SKIPPED)

    suspend fun removeIntake(medicineId: Long, scheduledAt: Long, reason: String = "بازگردانی وضعیت") {
        val existing = dao.findIntakeLog(medicineId, scheduledAt)
        if (existing != null) {
            val wasTaken = existing.status == IntakeStatus.TAKEN || existing.status == IntakeStatus.MANUAL
            if (wasTaken) {
                val med = dao.getMedicineWithTimes(medicineId)?.medicine
                val currentStock = med?.stockQuantity
                if (currentStock != null) {
                    val doseVal = ScheduleCalculator.parseDose(med.doseAmount)
                    dao.updateMedicineStock(medicineId, currentStock + doseVal)
                }
            }
            dao.deleteIntakeLog(medicineId, scheduledAt)
        }
    }

    suspend fun importDrugCatalogEntries(entries: List<DrugCatalogEntry>) {
        if (entries.isNotEmpty()) dao.insertDrugCatalogEntries(entries)
    }

    suspend fun addHealthRecord(record: HealthRecordEntity): Long = dao.insertHealthRecord(record)

    suspend fun deleteHealthRecord(record: HealthRecordEntity) = dao.deleteHealthRecord(record)

    suspend fun addFamilyMember(member: FamilyMemberEntity): Long = dao.insertFamilyMember(member)

    suspend fun deleteFamilyMember(member: FamilyMemberEntity) = dao.deleteFamilyMember(member)

    suspend fun setVipState(isVip: Boolean, token: String? = null) {
        val current = dao.getVipState()
        dao.upsertVipState(
            VipStateEntity(
                id = 1,
                isVip = isVip,
                purchasedAt = if (isVip) (current?.purchasedAt ?: System.currentTimeMillis()) else null,
                purchaseToken = token ?: if (isVip) current?.purchaseToken else null,
                lastVerifiedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun exportIntakeLogsCsv(): String {
        val medsById = dao.getAllMedicinesWithTimes().associate { it.medicine.id to it.medicine }
        val sb = StringBuilder()
        // UTF-8 BOM for proper Persian rendering in Excel
        sb.append('\uFEFF')
        sb.appendLine("دارو,زمان برنامه‌ریزی‌شده (شمسی),زمان مصرف واقعی (شمسی),وضعیت,توضیحات")
        for (log in dao.getAllIntakeLogs()) {
            val medName = medsById[log.medicineId]?.name ?: "نامشخص"
            val schedStr = PersianCalendar.formatDateTime(log.scheduledAt)
            val takenStr = log.takenAt?.let { PersianCalendar.formatDateTime(it) } ?: "—"
            val statusStr = IntakeStatus.label(log.status)
            val cleanNote = log.note.replace("\"", "\"\"").replace("\n", " ")
            sb.appendLine("\"${medName.replace("\"", "\"\"")}\",\"$schedStr\",\"$takenStr\",\"$statusStr\",\"$cleanNote\"")
        }
        return sb.toString()
    }

    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val profilesArr = JSONArray()
        for (p in dao.getAllProfiles()) {
            profilesArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                if (p.birthYear != null) put("birthYear", p.birthYear)
                put("isSimpleMode", p.isSimpleMode)
                put("createdAt", p.createdAt)
            })
        }
        root.put("profiles", profilesArr)

        val medsArr = JSONArray()
        for (mt in dao.getAllMedicinesWithTimes()) {
            val m = mt.medicine
            val timesArr = JSONArray()
            mt.times.forEach { t ->
                timesArr.put(JSONObject().apply {
                    put("hour", t.hour)
                    put("minute", t.minute)
                })
            }
            medsArr.put(JSONObject().apply {
                put("id", m.id)
                put("profileId", m.profileId)
                put("name", m.name)
                put("brandName", m.brandName)
                put("activeIngredient", m.activeIngredient)
                put("category", m.category)
                put("routeOfAdministration", m.routeOfAdministration)
                put("form", m.form)
                put("doseAmount", m.doseAmount)
                put("doseUnit", m.doseUnit)
                put("mealRelation", m.mealRelation)
                put("durationType", m.durationType)
                if (m.durationDays != null) put("durationDays", m.durationDays)
                if (m.startDate != null) put("startDate", m.startDate)
                if (m.endDate != null) put("endDate", m.endDate)
                if (m.stockQuantity != null) put("stockQuantity", m.stockQuantity)
                if (m.lowStockThreshold != null) put("lowStockThreshold", m.lowStockThreshold)
                put("scheduleType", m.scheduleType)
                put("intervalHours", m.intervalHours)
                put("intervalDays", m.intervalDays)
                put("weeklyDaysMask", m.weeklyDaysMask)
                put("monthlyDays", m.monthlyDays)
                put("specificDates", m.specificDates)
                put("cycleOnDays", m.cycleOnDays)
                put("cycleOffDays", m.cycleOffDays)
                put("note", m.note)
                put("isActive", m.isActive)
                put("createdAt", m.createdAt)
                put("times", timesArr)
            })
        }
        root.put("medicines", medsArr)

        val logsArr = JSONArray()
        for (l in dao.getAllIntakeLogs()) {
            logsArr.put(JSONObject().apply {
                put("medicineId", l.medicineId)
                put("scheduledAt", l.scheduledAt)
                if (l.takenAt != null) put("takenAt", l.takenAt)
                put("status", l.status)
                put("note", l.note)
            })
        }
        root.put("intakeLogs", logsArr)

        val healthArr = JSONArray()
        for (h in dao.getAllHealthRecords()) {
            healthArr.put(JSONObject().apply {
                put("profileId", h.profileId)
                put("type", h.type)
                put("value1", h.value1)
                put("value2", h.value2)
                put("note", h.note)
                put("recordedAt", h.recordedAt)
            })
        }
        root.put("healthRecords", healthArr)

        val famArr = JSONArray()
        for (f in dao.getAllFamilyMembers()) {
            famArr.put(JSONObject().apply {
                put("profileId", f.profileId)
                put("name", f.name)
                put("contact", f.contact)
                put("role", f.role)
                put("linkedAt", f.linkedAt)
            })
        }
        root.put("familyMembers", famArr)

        return root.toString(2)
    }

    suspend fun importBackupJson(json: String): Result<Long> = runCatching { tx {
        val root = JSONObject(json)
        val profilesArr = root.getJSONArray("profiles")
        if (profilesArr.length() == 0) error("فایل پشتیبان خالی است")

        val profileIdMap = mutableMapOf<Long, Long>()
        val medIdMap = mutableMapOf<Long, Long>()

        dao.clearProfiles()
        var firstNewProfileId = 0L

        for (i in 0 until profilesArr.length()) {
            val obj = profilesArr.getJSONObject(i)
            val oldId = obj.getLong("id")
            val newId = dao.insertProfile(
                ProfileEntity(
                    name = obj.getString("name"),
                    birthYear = if (obj.has("birthYear")) obj.getInt("birthYear") else null,
                    isSimpleMode = obj.optBoolean("isSimpleMode", false),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
            profileIdMap[oldId] = newId
            if (firstNewProfileId == 0L) firstNewProfileId = newId
        }

        val medsArr = root.optJSONArray("medicines") ?: JSONArray()
        for (i in 0 until medsArr.length()) {
            val obj = medsArr.getJSONObject(i)
            val oldId = obj.getLong("id")
            val mappedProfileId = profileIdMap[obj.getLong("profileId")] ?: firstNewProfileId
            val newMedId = dao.insertMedicine(
                MedicineEntity(
                    profileId = mappedProfileId,
                    name = obj.getString("name"),
                    brandName = obj.optString("brandName", ""),
                    activeIngredient = obj.optString("activeIngredient", ""),
                    category = obj.optString("category", MedicineCategories.GENERAL),
                    routeOfAdministration = obj.optString("routeOfAdministration", AdministrationRoutes.ORAL),
                    form = obj.optString("form", MedicineForms.TABLET),
                    doseAmount = obj.optString("doseAmount", "1"),
                    doseUnit = obj.optString("doseUnit", "قرص"),
                    mealRelation = obj.optString("mealRelation", MealRelations.ANY),
                    durationType = obj.optString("durationType", DurationTypes.UNLIMITED),
                    durationDays = if (obj.has("durationDays")) obj.getInt("durationDays") else null,
                    startDate = if (obj.has("startDate")) obj.getLong("startDate") else null,
                    endDate = if (obj.has("endDate")) obj.getLong("endDate") else null,
                    stockQuantity = if (obj.has("stockQuantity")) obj.getDouble("stockQuantity") else null,
                    lowStockThreshold = if (obj.has("lowStockThreshold")) obj.getDouble("lowStockThreshold") else null,
                    scheduleType = obj.optString("scheduleType", ScheduleTypes.DAILY_FIXED),
                    intervalHours = obj.optInt("intervalHours", 8),
                    intervalDays = obj.optInt("intervalDays", 1),
                    weeklyDaysMask = obj.optInt("weeklyDaysMask", 127),
                    monthlyDays = obj.optString("monthlyDays", ""),
                    specificDates = obj.optString("specificDates", ""),
                    cycleOnDays = obj.optInt("cycleOnDays", 21),
                    cycleOffDays = obj.optInt("cycleOffDays", 7),
                    note = obj.optString("note", ""),
                    isActive = obj.optBoolean("isActive", true),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
            medIdMap[oldId] = newMedId
            val timesArr = obj.optJSONArray("times") ?: JSONArray()
            val times = mutableListOf<MedicineTimeEntity>()
            for (j in 0 until timesArr.length()) {
                val t = timesArr.getJSONObject(j)
                times.add(MedicineTimeEntity(medicineId = newMedId, hour = t.getInt("hour"), minute = t.getInt("minute")))
            }
            if (times.isNotEmpty()) dao.insertMedicineTimes(times)
        }

        val logsArr = root.optJSONArray("intakeLogs") ?: JSONArray()
        for (i in 0 until logsArr.length()) {
            val obj = logsArr.getJSONObject(i)
            val newMedId = medIdMap[obj.getLong("medicineId")] ?: continue
            dao.insertIntakeLog(
                IntakeLogEntity(
                    medicineId = newMedId,
                    scheduledAt = obj.getLong("scheduledAt"),
                    takenAt = if (obj.has("takenAt")) obj.getLong("takenAt") else null,
                    status = obj.optString("status", IntakeStatus.TAKEN),
                    note = obj.optString("note", "")
                )
            )
        }

        val healthArr = root.optJSONArray("healthRecords") ?: JSONArray()
        for (i in 0 until healthArr.length()) {
            val obj = healthArr.getJSONObject(i)
            val mappedProfileId = profileIdMap[obj.getLong("profileId")] ?: firstNewProfileId
            dao.insertHealthRecord(
                HealthRecordEntity(
                    profileId = mappedProfileId,
                    type = obj.getString("type"),
                    value1 = obj.optDouble("value1", 0.0),
                    value2 = obj.optDouble("value2", 0.0),
                    note = obj.optString("note", ""),
                    recordedAt = obj.optLong("recordedAt", System.currentTimeMillis())
                )
            )
        }

        val famArr = root.optJSONArray("familyMembers") ?: JSONArray()
        for (i in 0 until famArr.length()) {
            val obj = famArr.getJSONObject(i)
            val mappedProfileId = profileIdMap[obj.getLong("profileId")] ?: firstNewProfileId
            dao.insertFamilyMember(
                FamilyMemberEntity(
                    profileId = mappedProfileId,
                    name = obj.getString("name"),
                    contact = obj.getString("contact"),
                    role = obj.optString("role", FamilyRoles.VIEWER),
                    linkedAt = obj.optLong("linkedAt", System.currentTimeMillis())
                )
            )
        }

        firstNewProfileId
    } }
}
