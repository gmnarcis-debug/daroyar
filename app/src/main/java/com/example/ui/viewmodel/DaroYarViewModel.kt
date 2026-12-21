package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DaroYarApp
import com.example.alarm.NotificationHelper
import com.example.alarm.ReminderScheduler
import com.example.billing.BillingResult
import com.example.data.local.*
import com.example.domain.ScheduleCalculator
import com.example.util.PersianCalendar
import com.example.util.toPersianDigits
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

data class ScheduledDoseItem(
    val medicineWithTimes: MedicineWithTimes,
    val hour: Int,
    val minute: Int,
    val scheduledAtMillis: Long,
    val status: String, // TAKEN, MISSED, LATE, SNOOZED, SKIPPED, PENDING
    val takenAtMillis: Long?
)

data class AdherenceSummary(
    val totalScheduled: Int = 0,
    val totalTaken: Int = 0,
    val totalMissed: Int = 0,
    val adherencePercent: Int = 0,
    val mostForgottenName: String? = null
)

data class DaroYarUiState(
    val isLoading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val profiles: List<ProfileEntity> = emptyList(),
    val activeProfile: ProfileEntity? = null,
    val medicines: List<MedicineWithTimes> = emptyList(),
    val todayDoses: List<ScheduledDoseItem> = emptyList(),
    val nextUpcomingDose: ScheduledDoseItem? = null,
    val lowStockMedicines: List<MedicineWithTimes> = emptyList(),
    val intakeLogs: List<IntakeLogEntity> = emptyList(),
    val healthRecords: List<HealthRecordEntity> = emptyList(),
    val familyMembers: List<FamilyMemberEntity> = emptyList(),
    val vipState: VipStateEntity = VipStateEntity(),
    val weeklyAdherence: AdherenceSummary = AdherenceSummary(),
    val pendingNotificationDose: Pair<Long, Long>? = null
) {
    val isVip: Boolean get() = vipState.isVip
    val takenTodayCount: Int get() = todayDoses.count { it.status == "TAKEN" }
    val totalTodayCount: Int get() = todayDoses.size
}

class DaroYarViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DaroYarApp
    private val repo = app.repository
    private val prefs = app.preferences
    private val billing = app.billingManager

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _navigateToVip = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navigateToVip: SharedFlow<Unit> = _navigateToVip.asSharedFlow()

    private val _pendingNotificationDose = MutableStateFlow<Pair<Long, Long>?>(null)

    private val _vipPrice = MutableStateFlow<String?>(null)
    val vipPrice: StateFlow<String?> = _vipPrice.asStateFlow()
    private var billingJob: Job? = null
    private var saveJob: Job? = null

    // Refreshes "today" and late/pending states even when no data changes.
    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis() / 60_000L)
            delay(30_000L)
        }
    }.distinctUntilChanged()

    private val activeDataFlow = combine(
        prefs.settingsFlow,
        repo.profiles,
        repo.vipState,
        _pendingNotificationDose
    ) { settings, profiles, vip, notifDose ->
        Quadruple(settings, profiles, vip, notifDose)
    }.flatMapLatest { (settings, profiles, vip, notifDose) ->
        val activeProfile = profiles.firstOrNull { it.id == settings.activeProfileId } ?: profiles.firstOrNull()
        val profileId = activeProfile?.id ?: -1L
        if (profileId <= 0L) {
            flowOf(
                DaroYarUiState(
                    isLoading = false,
                    settings = settings,
                    profiles = profiles,
                    activeProfile = null,
                    vipState = vip,
                    pendingNotificationDose = notifDose
                )
            )
        } else {
            combine(
                repo.observeMedicines(profileId),
                repo.observeIntakeLogs(profileId),
                repo.observeHealthRecords(profileId),
                repo.observeFamilyMembers(profileId),
                minuteTicker
            ) { meds, logs, health, family, _ ->
                val todayDoses = buildTodayDoses(meds, logs)
                val nextUpcoming = computeNextUpcomingDose(meds, todayDoses)
                val lowStock = meds.filter { mt ->
                    val s = mt.medicine.stockQuantity
                    val th = mt.medicine.lowStockThreshold ?: 5.0
                    mt.medicine.isActive && s != null && s <= th
                }
                val weeklyAdherence = computeWeeklyAdherence(meds, logs)
                DaroYarUiState(
                    isLoading = false,
                    settings = settings,
                    profiles = profiles,
                    activeProfile = activeProfile,
                    medicines = meds,
                    todayDoses = todayDoses,
                    nextUpcomingDose = nextUpcoming,
                    lowStockMedicines = lowStock,
                    intakeLogs = logs,
                    healthRecords = health,
                    familyMembers = family,
                    vipState = vip,
                    weeklyAdherence = weeklyAdherence,
                    pendingNotificationDose = notifDose
                )
            }
        }
    }

    val uiState: StateFlow<DaroYarUiState> = activeDataFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DaroYarUiState()
    )

    fun observeMedicineLogs(medicineId: Long): Flow<List<IntakeLogEntity>> =
        repo.observeIntakeLogsForMedicine(medicineId)

    fun observeMedicineRevisions(medicineId: Long): Flow<List<IntakeLogRevisionEntity>> =
        repo.observeRevisionsForMedicine(medicineId)

    fun searchDrugCatalog(query: String): Flow<List<DrugCatalogEntry>> =
        repo.searchDrugCatalog(query)

    private fun buildTodayDoses(
        meds: List<MedicineWithTimes>,
        logs: List<IntakeLogEntity>
    ): List<ScheduledDoseItem> {
        val now = System.currentTimeMillis()
        val dayStart = PersianCalendar.startOfDayMillis(now)
        val dayEnd = dayStart + 86_400_000L
        val tz = TimeZone.getDefault()
        val todayLogs = logs.filter { it.scheduledAt in dayStart until dayEnd }

        val items = mutableListOf<ScheduledDoseItem>()
        for (mt in meds) {
            if (!mt.medicine.isActive) continue
            val occurrences = ScheduleCalculator.occurrencesForDay(mt, dayStart, tz)
            for (schedMillis in occurrences) {
                val cal = Calendar.getInstance(tz).apply { timeInMillis = schedMillis }
                val log = todayLogs.firstOrNull {
                    it.medicineId == mt.medicine.id && kotlin.math.abs(it.scheduledAt - schedMillis) < 90_000L
                }
                val status = when {
                    log?.status == IntakeStatus.TAKEN || log?.status == IntakeStatus.MANUAL -> "TAKEN"
                    log?.status == IntakeStatus.SKIPPED -> "SKIPPED"
                    log?.status == IntakeStatus.MISSED -> "MISSED"
                    log?.status == IntakeStatus.SNOOZED -> "SNOOZED"
                    now > schedMillis + (60 * 60_000L) -> "LATE"
                    else -> "PENDING"
                }
                items.add(
                    ScheduledDoseItem(
                        medicineWithTimes = mt,
                        hour = cal.get(Calendar.HOUR_OF_DAY),
                        minute = cal.get(Calendar.MINUTE),
                        scheduledAtMillis = schedMillis,
                        status = status,
                        takenAtMillis = log?.takenAt
                    )
                )
            }
        }
        return items.sortedBy { it.scheduledAtMillis }
    }

    private fun computeNextUpcomingDose(
        meds: List<MedicineWithTimes>,
        todayDoses: List<ScheduledDoseItem>
    ): ScheduledDoseItem? {
        val now = System.currentTimeMillis()
        val pendingToday = todayDoses.firstOrNull {
            it.status != "TAKEN" && it.status != "SKIPPED" && it.scheduledAtMillis >= now - 60 * 60_000L
        }
        if (pendingToday != null) return pendingToday

        val tz = TimeZone.getDefault()
        return meds.filter { it.medicine.isActive }
            .mapNotNull { mt ->
                ScheduleCalculator.computeNextOccurrence(mt, now, tz)?.let { nextTs ->
                    val cal = Calendar.getInstance(tz).apply { timeInMillis = nextTs }
                    ScheduledDoseItem(
                        medicineWithTimes = mt,
                        hour = cal.get(Calendar.HOUR_OF_DAY),
                        minute = cal.get(Calendar.MINUTE),
                        scheduledAtMillis = nextTs,
                        status = "PENDING",
                        takenAtMillis = null
                    )
                }
            }
            .minByOrNull { it.scheduledAtMillis }
    }

    private fun computeWeeklyAdherence(
        meds: List<MedicineWithTimes>,
        logs: List<IntakeLogEntity>
    ): AdherenceSummary {
        val now = System.currentTimeMillis()
        val todayStart = PersianCalendar.startOfDayMillis(now)
        val tz = TimeZone.getDefault()
        var totalScheduled = 0
        var totalTaken = 0
        var totalMissed = 0
        val missedPerMed = mutableMapOf<String, Int>()

        val activeMeds = meds.filter { it.medicine.isActive }
        for (dayOffset in 0 until 7) {
            val dStart = todayStart - (dayOffset * 86_400_000L)
            for (mt in activeMeds) {
                val occ = ScheduleCalculator.occurrencesForDay(mt, dStart, tz)
                for (schedMillis in occ) {
                    if (schedMillis > now) continue
                    totalScheduled++
                    val log = logs.firstOrNull {
                        it.medicineId == mt.medicine.id && kotlin.math.abs(it.scheduledAt - schedMillis) < 120_000L
                    }
                    if (log?.status == IntakeStatus.TAKEN || log?.status == IntakeStatus.MANUAL) {
                        totalTaken++
                    } else if (now > schedMillis + 60 * 60_000L) {
                        totalMissed++
                        missedPerMed[mt.medicine.name] = (missedPerMed[mt.medicine.name] ?: 0) + 1
                    }
                }
            }
        }

        val percent = if (totalScheduled == 0) 0 else ((totalTaken * 100f) / totalScheduled).toInt().coerceIn(0, 100)
        val mostForgotten = missedPerMed.maxByOrNull { it.value }?.key
        return AdherenceSummary(
            totalScheduled = totalScheduled,
            totalTaken = totalTaken,
            totalMissed = totalMissed,
            adherencePercent = percent,
            mostForgottenName = mostForgotten
        )
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _events.emit(msg) }
    }

    fun handleNotificationLaunch(medicineId: Long, scheduledAt: Long) {
        if (medicineId > 0) _pendingNotificationDose.value = medicineId to scheduledAt
    }

    fun clearPendingNotificationDose() {
        _pendingNotificationDose.value = null
    }

    fun completeOnboarding(role: String, profileName: String) {
        viewModelScope.launch {
            val cleanName = profileName.trim().ifEmpty {
                if (role == "FAMILY") "عزیز من" else "پروفایل من"
            }
            val profileId = repo.ensureDefaultProfile(cleanName)
            prefs.completeOnboarding(role, profileId)
            emitMessage("خوش آمدید! برنامه آماده استفاده است.")
        }
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch { prefs.setActiveProfileId(profileId) }
    }

    fun saveProfile(name: String, birthYear: Int?, existingId: Long = 0L) {
        viewModelScope.launch {
            val state = uiState.value
            if (existingId == 0L && !state.isVip && state.profiles.size >= FreeLimits.MAX_PROFILES) {
                emitMessage("در نسخه رایگان امکان ثبت ${FreeLimits.MAX_PROFILES.toPersianDigits()} پروفایل وجود دارد. برای پروفایل‌های بیشتر نسخه ویژه را فعال کنید.")
                _navigateToVip.emit(Unit)
                return@launch
            }
            val id = repo.saveProfile(ProfileEntity(id = existingId, name = name.trim(), birthYear = birthYear))
            if (existingId == 0L) prefs.setActiveProfileId(id)
            emitMessage("پروفایل ذخیره شد.")
        }
    }

    fun deleteProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            if (uiState.value.profiles.size <= 1) {
                emitMessage("حداقل یک پروفایل باید در برنامه باقی بماند.")
                return@launch
            }
            repo.deleteProfile(profile)
            repo.getAllProfiles().firstOrNull()?.let { prefs.setActiveProfileId(it.id) }
            emitMessage("پروفایل حذف شد.")
        }
    }

    fun canAddMedicine(): Boolean {
        val state = uiState.value
        return state.isVip || state.medicines.size < FreeLimits.MAX_MEDICINES
    }

    fun saveMedicineEntity(
        medicine: MedicineEntity,
        times: List<Pair<Int, Int>>,
        onSaved: () -> Unit
    ) {
        if (saveJob?.isActive == true) return // ignore double taps
        saveJob = viewModelScope.launch {
            val state = uiState.value
            val profileId = state.activeProfile?.id ?: repo.ensureDefaultProfile("پروفایل من")

            if (medicine.id == 0L && !state.isVip && state.medicines.size >= FreeLimits.MAX_MEDICINES) {
                emitMessage("در نسخه رایگان حداکثر ${FreeLimits.MAX_MEDICINES.toPersianDigits()} دارو قابل ثبت است.")
                _navigateToVip.emit(Unit)
                return@launch
            }

            // Cancel existing alarms BEFORE replacing times in Room
            if (medicine.id > 0L) {
                ReminderScheduler.cancelMedicineAlarms(app, medicine.id)
            }

            val endDate = if (medicine.endDate != null) {
                medicine.endDate
            } else if (medicine.durationType == DurationTypes.DAYS && medicine.durationDays != null && medicine.durationDays > 0) {
                val startBase = PersianCalendar.startOfDayMillis(medicine.startDate ?: System.currentTimeMillis())
                startBase + ((medicine.durationDays - 1) * 86_400_000L) + (23 * 3_600_000L + 59 * 60_000L)
            } else null

            val prepared = medicine.copy(
                profileId = profileId,
                name = medicine.name.trim(),
                brandName = medicine.brandName.trim(),
                activeIngredient = medicine.activeIngredient.trim(),
                doseAmount = medicine.doseAmount.trim().ifEmpty { "1" },
                doseUnit = medicine.doseUnit.trim().ifEmpty { MedicineForms.defaultUnit(medicine.form) },
                note = medicine.note.trim(),
                startDate = medicine.startDate ?: PersianCalendar.startOfDayMillis(System.currentTimeMillis()),
                endDate = endDate
            )

            val savedId = repo.saveMedicineWithTimes(prepared, times)
            val savedWithTimes = repo.getMedicineWithTimes(savedId)
            if (savedWithTimes != null && savedWithTimes.medicine.isActive) {
                ReminderScheduler.scheduleMedicineAlarms(app, savedWithTimes)
            }
            emitMessage("داروی «${prepared.name}» با موفقیت ذخیره شد.")
            onSaved()
        }
    }

    fun toggleMedicineActive(medWithTimes: MedicineWithTimes) {
        viewModelScope.launch {
            val newActive = !medWithTimes.medicine.isActive
            repo.setMedicineActive(medWithTimes.medicine.id, newActive)
            if (newActive) {
                val updated = medWithTimes.copy(medicine = medWithTimes.medicine.copy(isActive = true))
                ReminderScheduler.scheduleMedicineAlarms(app, updated)
                emitMessage("داروی «${medWithTimes.medicine.name}» فعال شد.")
            } else {
                ReminderScheduler.cancelMedicineAlarms(app, medWithTimes.medicine.id)
                emitMessage("داروی «${medWithTimes.medicine.name}» موقتاً متوقف شد.")
            }
        }
    }

    fun updateMedicineStock(medicineId: Long, newStock: Double?) {
        viewModelScope.launch {
            repo.updateMedicineStock(medicineId, newStock)
            emitMessage("موجودی دارو به‌روزرسانی شد.")
        }
    }

    fun deleteMedicine(medWithTimes: MedicineWithTimes) {
        viewModelScope.launch {
            ReminderScheduler.cancelMedicineAlarms(app, medWithTimes.medicine.id)
            repo.deleteMedicine(medWithTimes.medicine.id)
            emitMessage("دارو و یادآورهای آن حذف شد.")
        }
    }

    fun markDoseTaken(medicineId: Long, scheduledAt: Long, manual: Boolean = false, note: String = "") {
        viewModelScope.launch {
            repo.recordIntake(
                medicineId = medicineId,
                scheduledAt = scheduledAt,
                status = if (manual) IntakeStatus.MANUAL else IntakeStatus.TAKEN,
                takenAt = System.currentTimeMillis(),
                note = note,
                revisionReason = if (manual) "ثبت دستی" else "ثبت مصرف از برنامه"
            )
            NotificationHelper.cancelNotification(app, NotificationHelper.notificationIdFor(medicineId, scheduledAt))
            emitMessage("مصرف دارو ثبت شد ✓")
        }
    }

    fun updateDoseStatus(
        medicineId: Long,
        scheduledAt: Long,
        newStatus: String,
        reason: String
    ) {
        viewModelScope.launch {
            repo.recordIntake(
                medicineId = medicineId,
                scheduledAt = scheduledAt,
                status = newStatus,
                takenAt = if (newStatus == IntakeStatus.TAKEN || newStatus == IntakeStatus.MANUAL) System.currentTimeMillis() else null,
                revisionReason = reason.ifBlank { "ویرایش وضعیت توسط کاربر" }
            )
            emitMessage("وضعیت نوبت به «${IntakeStatus.label(newStatus)}» تغییر کرد و در تاریخچه ثبت شد.")
        }
    }

    fun undoDoseTaken(medicineId: Long, scheduledAt: Long) {
        viewModelScope.launch {
            repo.removeIntake(medicineId, scheduledAt)
            emitMessage("وضعیت دارو بازگردانی شد.")
        }
    }

    fun snoozeDose(dose: ScheduledDoseItem) {
        viewModelScope.launch {
            val minutes = uiState.value.settings.snoozeMinutes
            repo.recordIntake(
                medicineId = dose.medicineWithTimes.medicine.id,
                scheduledAt = dose.scheduledAtMillis,
                status = IntakeStatus.SNOOZED,
                takenAt = null,
                revisionReason = "تعویق توسط کاربر"
            )
            ReminderScheduler.scheduleSnooze(
                context = app,
                medicineId = dose.medicineWithTimes.medicine.id,
                medicineName = dose.medicineWithTimes.medicine.name,
                doseText = "${dose.medicineWithTimes.medicine.doseAmount} ${dose.medicineWithTimes.medicine.doseUnit}",
                originalScheduledAt = dose.scheduledAtMillis,
                nextAttempt = 2,
                delayMinutes = minutes
            )
            NotificationHelper.cancelNotification(
                app, NotificationHelper.notificationIdFor(dose.medicineWithTimes.medicine.id, dose.scheduledAtMillis)
            )
            emitMessage("${minutes.toPersianDigits()} دقیقه دیگر دوباره یادآوری می‌شود.")
        }
    }

    fun addHealthRecord(type: String, value1: Double, value2: Double, note: String) {
        viewModelScope.launch {
            val profileId = uiState.value.activeProfile?.id ?: repo.ensureDefaultProfile("پروفایل من")
            repo.addHealthRecord(
                HealthRecordEntity(
                    profileId = profileId,
                    type = type,
                    value1 = value1,
                    value2 = value2,
                    note = note.trim(),
                    recordedAt = System.currentTimeMillis()
                )
            )
            val warning = PersianCalendar.evaluateHealthWarning(type, value1, value2)
            emitMessage(warning ?: "اطلاعات سلامت با موفقیت ثبت شد.")
        }
    }

    fun deleteHealthRecord(record: HealthRecordEntity) {
        viewModelScope.launch {
            repo.deleteHealthRecord(record)
            emitMessage("رکورد حذف شد.")
        }
    }

    fun addFamilyMember(name: String, contact: String, role: String) {
        viewModelScope.launch {
            val state = uiState.value
            if (!state.isVip && state.familyMembers.size >= FreeLimits.MAX_FAMILY_MEMBERS) {
                emitMessage("در نسخه رایگان امکان افزودن ${FreeLimits.MAX_FAMILY_MEMBERS.toPersianDigits()} عضو خانواده وجود دارد.")
                _navigateToVip.emit(Unit)
                return@launch
            }
            val profileId = state.activeProfile?.id ?: repo.ensureDefaultProfile("پروفایل من")
            repo.addFamilyMember(
                FamilyMemberEntity(profileId = profileId, name = name.trim(), contact = contact.trim(), role = role)
            )
            emitMessage("عضو خانواده اضافه شد.")
        }
    }

    fun deleteFamilyMember(member: FamilyMemberEntity) {
        viewModelScope.launch {
            repo.deleteFamilyMember(member)
            emitMessage("عضو خانواده حذف شد.")
        }
    }

    fun setSimpleMode(enabled: Boolean) { viewModelScope.launch { prefs.setSimpleMode(enabled) } }
    fun setSoundEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setSoundEnabled(enabled) } }
    fun setVibrationEnabled(enabled: Boolean) { viewModelScope.launch { prefs.setVibrationEnabled(enabled) } }
    fun setAlarmToneMode(mode: String) { viewModelScope.launch { prefs.setAlarmToneMode(mode) } }
    fun setSnoozeMinutes(minutes: Int) { viewModelScope.launch { prefs.setSnoozeMinutes(minutes) } }
    fun setQuietHours(start: Int, end: Int) { viewModelScope.launch { prefs.setQuietHours(start, end) } }
    fun setDarkMode(enabled: Boolean) { viewModelScope.launch { prefs.setDarkMode(enabled) } }
    fun setFontScale(scale: Float) { viewModelScope.launch { prefs.setFontScale(scale) } }
    fun setAccentTheme(theme: String) { viewModelScope.launch { prefs.setAccentTheme(theme) } }

    fun purchaseVip(activity: Activity?) {
        billingJob?.cancel()
        billingJob = viewModelScope.launch {
            when (val result = billing.purchaseVipLifetime(activity)) {
                is BillingResult.Success -> {
                    repo.setVipState(true, result.purchaseToken)
                    emitMessage("نسخه ویژه فعال شد ✓")
                }
                BillingResult.Cancelled -> emitMessage("خرید لغو شد.")
                BillingResult.StoreNotInstalled -> emitMessage("برای خرید، کافه بازار باید روی گوشی نصب باشد.")
                is BillingResult.Error -> emitMessage(result.message)
                BillingResult.NotOwned, BillingResult.Refunded -> Unit
            }
        }
    }

    fun restoreVip() {
        billingJob?.cancel()
        billingJob = viewModelScope.launch { syncPurchase(silent = false) }
    }

    private suspend fun syncPurchase(silent: Boolean) {
        val message = when (val result = billing.restorePurchases()) {
            is BillingResult.Success -> {
                val wasVip = repo.vipState.first().isVip
                repo.setVipState(true, result.purchaseToken)
                if (silent && wasVip) null else "خرید قبلی شما بازیابی و فعال شد ✓"
            }
            BillingResult.Refunded -> {
                repo.setVipState(false)
                "مبلغ این خرید بازگشت داده شده و نسخه ویژه غیرفعال شد."
            }
            BillingResult.NotOwned -> "خریدی برای این حساب کافه بازار پیدا نشد."
            BillingResult.StoreNotInstalled -> "برای بازیابی خرید، کافه بازار باید روی گوشی نصب باشد."
            BillingResult.Cancelled -> "بازیابی لغو شد."
            is BillingResult.Error -> result.message
        }
        // Background checks only speak up when the VIP state actually changes.
        val changed = message != null && (!silent || message.startsWith("خرید قبلی") || message.startsWith("مبلغ"))
        if (changed) emitMessage(message!!)
    }

    fun loadVipPrice() {
        viewModelScope.launch { billing.getPriceText()?.takeIf { it.isNotBlank() }?.let { _vipPrice.value = it } }
    }

    init {
        billingJob = viewModelScope.launch { syncPurchase(silent = true) }
        // Restores reminders after a force-stop.
        viewModelScope.launch { ReminderScheduler.rescheduleAll(app, repo) }
    }

    suspend fun exportBackup(): String = repo.exportBackupJson()
    suspend fun exportLogsCsv(): String = repo.exportIntakeLogsCsv()

    fun importBackup(json: String) {
        viewModelScope.launch {
            val previous = repo.getAllActiveMedicines()
            repo.importBackupJson(json).onSuccess { newProfileId ->
                previous.forEach { ReminderScheduler.cancelMedicineAlarms(app, it.medicine.id) }
                prefs.setActiveProfileId(newProfileId)
                ReminderScheduler.rescheduleAll(app, repo)
                emitMessage("اطلاعات با موفقیت بازیابی شد.")
            }.onFailure {
                emitMessage("خطا در خواندن فایل پشتیبان. لطفاً فایل معتبر انتخاب کنید.")
            }
        }
    }

    fun rescheduleAllAlarms() {
        viewModelScope.launch {
            ReminderScheduler.rescheduleAll(app, repo)
            emitMessage("همه یادآورهای فعال مجدداً زمان‌بندی شدند.")
        }
    }

    fun buildFamilyDailyReportText(): String {
        val state = uiState.value
        val name = state.activeProfile?.name ?: "کاربر"
        val dateStr = PersianCalendar.formatFullDateWithWeekday()
        val taken = state.todayDoses.filter { it.status == "TAKEN" }
        val missed = state.todayDoses.filter { it.status != "TAKEN" }

        val sb = StringBuilder()
        sb.appendLine("گزارش دارویی سروقت — $name")
        sb.appendLine("تاریخ: $dateStr")
        sb.appendLine("وضعیت امروز: ${state.takenTodayCount.toPersianDigits()} از ${state.totalTodayCount.toPersianDigits()} نوبت مصرف شده")
        if (taken.isNotEmpty()) {
            sb.appendLine("\nمصرف‌شده:")
            taken.forEach {
                sb.appendLine("✓ ${it.medicineWithTimes.medicine.name} (${PersianCalendar.formatTime(it.hour, it.minute)})")
            }
        }
        if (missed.isNotEmpty()) {
            sb.appendLine("\nمصرف‌نشده / در انتظار:")
            missed.forEach {
                sb.appendLine("• ${it.medicineWithTimes.medicine.name} (${PersianCalendar.formatTime(it.hour, it.minute)})")
            }
        }
        return sb.toString().trim()
    }

    private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
