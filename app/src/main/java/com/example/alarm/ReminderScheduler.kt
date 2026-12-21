package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.MedicineWithTimes
import com.example.data.repository.DaroYarRepository
import com.example.domain.ScheduleCalculator
import com.example.util.PersianCalendar
import java.util.TimeZone

/**
 * Centralized, testable alarm scheduler backed exclusively by [ScheduleCalculator].
 * Tracks scheduled request codes in SharedPreferences so old alarms are reliably cancelled
 * even when a medicine's schedule type or times change completely.
 */
object ReminderScheduler {
    private const val PREFS_NAME = "daroyar_alarm_registry"

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleMedicineAlarms(context: Context, medWithTimes: MedicineWithTimes) {
        // Always cancel previously registered alarms for this medicine first to avoid ghost/duplicate alerts
        cancelMedicineAlarms(context, medWithTimes.medicine.id)

        val med = medWithTimes.medicine
        if (!med.isActive) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val timeZone = TimeZone.getDefault()

        // Schedule the next upcoming occurrence (and up to next 3 occurrences within 48h to handle multi-daily/hourly reliably)
        val todayStart = PersianCalendar.startOfDayMillis(now)
        val candidates = mutableListOf<Long>()
        for (offset in 0..2) {
            val dayStart = todayStart + (offset * 86_400_000L)
            candidates.addAll(ScheduleCalculator.occurrencesForDay(medWithTimes, dayStart, timeZone))
        }
        val nextFuture = candidates.filter { it > now + 3_000L }.distinctBy { it / 60_000L }.sorted().take(4)

        val toSchedule = if (nextFuture.isNotEmpty()) {
            nextFuture
        } else {
            listOfNotNull(ScheduleCalculator.computeNextOccurrence(medWithTimes, now, timeZone))
        }

        val registeredCodes = mutableSetOf<String>()
        for (triggerAt in toSchedule) {
            val reqCode = ScheduleCalculator.alarmRequestCode(med.id, triggerAt)
            val intent = Intent(context, MedicationAlarmReceiver::class.java).apply {
                action = NotificationHelper.ACTION_FIRE_ALARM
                putExtra(NotificationHelper.EXTRA_MEDICINE_ID, med.id)
                putExtra(NotificationHelper.EXTRA_MEDICINE_NAME, med.name)
                putExtra(NotificationHelper.EXTRA_DOSE_TEXT, "${med.doseAmount} ${med.doseUnit}")
                putExtra(NotificationHelper.EXTRA_SCHEDULED_AT, triggerAt)
                putExtra(NotificationHelper.EXTRA_ATTEMPT, 1)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setExactSafe(alarmManager, triggerAt, pending)
            registeredCodes.add(reqCode.toString())
        }

        saveRegisteredCodes(context, med.id, registeredCodes)
    }

    fun scheduleSnooze(
        context: Context,
        medicineId: Long,
        medicineName: String,
        doseText: String,
        originalScheduledAt: Long,
        nextAttempt: Int,
        delayMinutes: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + (delayMinutes * 60_000L)
        val intent = Intent(context, MedicationAlarmReceiver::class.java).apply {
            action = NotificationHelper.ACTION_FIRE_ALARM
            putExtra(NotificationHelper.EXTRA_MEDICINE_ID, medicineId)
            putExtra(NotificationHelper.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(NotificationHelper.EXTRA_DOSE_TEXT, doseText)
            putExtra(NotificationHelper.EXTRA_SCHEDULED_AT, originalScheduledAt)
            putExtra(NotificationHelper.EXTRA_ATTEMPT, nextAttempt)
        }
        val reqCode = kotlin.math.abs(((medicineId * 31L + nextAttempt * 997L + (originalScheduledAt / 60_000L)) % 900_000L).toInt()) + 1_000_000
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactSafe(alarmManager, triggerAt, pending)
    }

    fun cancelMedicineAlarms(context: Context, medicineId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val saved = getRegisteredCodes(context, medicineId)
        for (codeStr in saved) {
            val code = codeStr.toIntOrNull() ?: continue
            val intent = Intent(context, MedicationAlarmReceiver::class.java).apply {
                action = NotificationHelper.ACTION_FIRE_ALARM
            }
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
        saveRegisteredCodes(context, medicineId, emptySet())
    }

    fun cancelMedicineAlarms(context: Context, medWithTimes: MedicineWithTimes) {
        cancelMedicineAlarms(context, medWithTimes.medicine.id)
    }

    suspend fun rescheduleAll(context: Context, repository: DaroYarRepository) {
        val active = repository.getAllActiveMedicines()
        active.forEach { scheduleMedicineAlarms(context, it) }
    }

    private fun saveRegisteredCodes(context: Context, medicineId: Long, codes: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (codes.isEmpty()) {
            prefs.edit().remove("med_$medicineId").apply()
        } else {
            prefs.edit().putStringSet("med_$medicineId", codes).apply()
        }
    }

    private fun getRegisteredCodes(context: Context, medicineId: Long): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("med_$medicineId", emptySet()) ?: emptySet()
    }

    private fun setExactSafe(alarmManager: AlarmManager, triggerAtMillis: Long, pending: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }
}
