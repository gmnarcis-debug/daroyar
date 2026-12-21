package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DaroYarDao {
    // Profiles
    @Query("SELECT * FROM profiles ORDER BY createdAt ASC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY createdAt ASC")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getProfileById(id: Long): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: ProfileEntity)

    // Medicines & times
    @Transaction
    @Query("SELECT * FROM medicines WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeMedicinesForProfile(profileId: Long): Flow<List<MedicineWithTimes>>

    @Transaction
    @Query("SELECT * FROM medicines WHERE isActive = 1")
    suspend fun getAllActiveMedicines(): List<MedicineWithTimes>

    @Transaction
    @Query("SELECT * FROM medicines ORDER BY createdAt ASC")
    suspend fun getAllMedicinesWithTimes(): List<MedicineWithTimes>

    @Transaction
    @Query("SELECT * FROM medicines WHERE id = :id")
    suspend fun getMedicineWithTimes(id: Long): MedicineWithTimes?

    @Upsert
    suspend fun insertMedicine(medicine: MedicineEntity): Long

    @Update
    suspend fun updateMedicine(medicine: MedicineEntity)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteMedicineById(id: Long)

    @Query("UPDATE medicines SET isActive = :isActive WHERE id = :id")
    suspend fun setMedicineActive(id: Long, isActive: Boolean)

    @Query("UPDATE medicines SET stockQuantity = :newStock WHERE id = :id")
    suspend fun updateMedicineStock(id: Long, newStock: Double?)

    @Query("SELECT COUNT(*) FROM medicines WHERE profileId = :profileId")
    suspend fun countMedicinesForProfile(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicineTimes(times: List<MedicineTimeEntity>)

    @Query("DELETE FROM medicine_times WHERE medicineId = :medicineId")
    suspend fun deleteTimesForMedicine(medicineId: Long)

    // Intake logs & audit revisions
    @Query("""
        SELECT il.* FROM intake_logs il
        INNER JOIN medicines m ON m.id = il.medicineId
        WHERE m.profileId = :profileId
        ORDER BY il.scheduledAt DESC
    """)
    fun observeIntakeLogsForProfile(profileId: Long): Flow<List<IntakeLogEntity>>

    @Query("SELECT * FROM intake_logs WHERE medicineId = :medicineId ORDER BY scheduledAt DESC")
    fun observeIntakeLogsForMedicine(medicineId: Long): Flow<List<IntakeLogEntity>>

    @Query("SELECT * FROM intake_logs ORDER BY scheduledAt DESC")
    suspend fun getAllIntakeLogs(): List<IntakeLogEntity>

    @Query("SELECT * FROM intake_logs WHERE medicineId = :medicineId AND scheduledAt = :scheduledAt LIMIT 1")
    suspend fun findIntakeLog(medicineId: Long, scheduledAt: Long): IntakeLogEntity?

    @Query("SELECT * FROM intake_logs WHERE id = :id LIMIT 1")
    suspend fun getIntakeLogById(id: Long): IntakeLogEntity?

    @Upsert
    suspend fun insertIntakeLog(log: IntakeLogEntity): Long

    @Query("DELETE FROM intake_logs WHERE medicineId = :medicineId AND scheduledAt = :scheduledAt")
    suspend fun deleteIntakeLog(medicineId: Long, scheduledAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntakeRevision(revision: IntakeLogRevisionEntity): Long

    @Query("SELECT * FROM intake_log_revisions WHERE medicineId = :medicineId ORDER BY changedAt DESC")
    fun observeRevisionsForMedicine(medicineId: Long): Flow<List<IntakeLogRevisionEntity>>

    @Query("SELECT * FROM intake_log_revisions ORDER BY changedAt DESC")
    suspend fun getAllIntakeRevisions(): List<IntakeLogRevisionEntity>

    // Verified Drug Reference Catalog (bilingual FA/EN search architecture)
    @Query("""
        SELECT * FROM drug_catalog
        WHERE (:query = '' OR nameFa LIKE '%' || :query || '%'
               OR nameEn LIKE '%' || :query || '%'
               OR brandName LIKE '%' || :query || '%'
               OR activeIngredient LIKE '%' || :query || '%')
        ORDER BY nameFa ASC
        LIMIT 100
    """)
    fun searchDrugCatalog(query: String): Flow<List<DrugCatalogEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrugCatalogEntries(entries: List<DrugCatalogEntry>)

    @Query("SELECT COUNT(*) FROM drug_catalog")
    suspend fun countDrugCatalogEntries(): Int

    // Health records
    @Query("SELECT * FROM health_records WHERE profileId = :profileId ORDER BY recordedAt DESC")
    fun observeHealthRecords(profileId: Long): Flow<List<HealthRecordEntity>>

    @Query("SELECT * FROM health_records ORDER BY recordedAt DESC")
    suspend fun getAllHealthRecords(): List<HealthRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealthRecord(record: HealthRecordEntity): Long

    @Delete
    suspend fun deleteHealthRecord(record: HealthRecordEntity)

    // Family members
    @Query("SELECT * FROM family_members WHERE profileId = :profileId ORDER BY linkedAt ASC")
    fun observeFamilyMembers(profileId: Long): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members ORDER BY linkedAt ASC")
    suspend fun getAllFamilyMembers(): List<FamilyMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFamilyMember(member: FamilyMemberEntity): Long

    @Delete
    suspend fun deleteFamilyMember(member: FamilyMemberEntity)

    // VIP State
    @Query("SELECT * FROM vip_state WHERE id = 1")
    fun observeVipState(): Flow<VipStateEntity?>

    @Query("SELECT * FROM vip_state WHERE id = 1")
    suspend fun getVipState(): VipStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVipState(state: VipStateEntity)

    // Restore helper
    @Query("DELETE FROM profiles")
    suspend fun clearProfiles()
}
