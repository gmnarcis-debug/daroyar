package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DaroYarApp
import com.example.data.local.IntakeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MedicationAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? DaroYarApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val medicineId = intent.getLongExtra(NotificationHelper.EXTRA_MEDICINE_ID, -1L)
                val scheduledAt = intent.getLongExtra(NotificationHelper.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
                val notificationId = intent.getIntExtra("notification_id", -1)
                val settings = app.preferences.settingsFlow.first()

                when (intent.action) {
                    NotificationHelper.ACTION_MARK_TAKEN -> {
                        if (medicineId > 0) {
                            app.repository.recordIntake(
                                medicineId = medicineId,
                                scheduledAt = scheduledAt,
                                status = IntakeStatus.TAKEN,
                                takenAt = System.currentTimeMillis(),
                                revisionReason = "ثبت سریع از اعلان"
                            )
                        }
                        if (notificationId > 0) NotificationHelper.cancelNotification(context, notificationId)
                    }

                    NotificationHelper.ACTION_SNOOZE -> {
                        val name = intent.getStringExtra(NotificationHelper.EXTRA_MEDICINE_NAME) ?: "دارو"
                        val dose = intent.getStringExtra(NotificationHelper.EXTRA_DOSE_TEXT) ?: ""
                        val attempt = intent.getIntExtra(NotificationHelper.EXTRA_ATTEMPT, 1)
                        if (medicineId > 0) {
                            app.repository.recordIntake(
                                medicineId = medicineId,
                                scheduledAt = scheduledAt,
                                status = IntakeStatus.SNOOZED,
                                takenAt = null,
                                revisionReason = "تعویق از اعلان"
                            )
                            if (attempt < 2) {
                                ReminderScheduler.scheduleSnooze(
                                    context = context,
                                    medicineId = medicineId,
                                    medicineName = name,
                                    doseText = dose,
                                    originalScheduledAt = scheduledAt,
                                    nextAttempt = attempt + 1,
                                    delayMinutes = settings.snoozeMinutes
                                )
                            } else {
                                app.repository.recordIntake(
                                    medicineId = medicineId,
                                    scheduledAt = scheduledAt,
                                    status = IntakeStatus.MISSED,
                                    takenAt = null,
                                    note = "فراموش شده",
                                    revisionReason = "عدم پاسخ به یادآوری دوم"
                                )
                            }
                        }
                        if (notificationId > 0) NotificationHelper.cancelNotification(context, notificationId)
                    }

                    NotificationHelper.ACTION_FIRE_ALARM -> {
                        if (medicineId > 0) {
                            val medWithTimes = app.repository.getMedicineWithTimes(medicineId)
                            if (medWithTimes != null && medWithTimes.medicine.isActive) {
                                // Never remind about a dose already taken/skipped (double-dose risk).
                                val handled = app.repository.isDoseHandled(medicineId, scheduledAt)
                                val attempt = intent.getIntExtra(NotificationHelper.EXTRA_ATTEMPT, 1)
                                val doseText = "${medWithTimes.medicine.doseAmount} ${medWithTimes.medicine.doseUnit}"
                                if (!handled) NotificationHelper.showMedicationNotification(
                                    context = context,
                                    medicineId = medicineId,
                                    medicineName = medWithTimes.medicine.name,
                                    doseText = doseText,
                                    scheduledAt = scheduledAt,
                                    attempt = attempt,
                                    snoozeMinutes = settings.snoozeMinutes,
                                    soundEnabled = settings.soundEnabled,
                                    vibrationEnabled = settings.vibrationEnabled,
                                    alarmToneMode = settings.alarmToneMode
                                )
                                // Recompute and register upcoming alarms via centralized ScheduleCalculator
                                if (attempt == 1) {
                                    // Automatic second reminder if the first one gets no answer.
                                    // It is skipped above when the dose has been taken meanwhile.
                                    if (!handled) ReminderScheduler.scheduleSnooze(
                                        context = context,
                                        medicineId = medicineId,
                                        medicineName = medWithTimes.medicine.name,
                                        doseText = doseText,
                                        originalScheduledAt = scheduledAt,
                                        nextAttempt = 2,
                                        delayMinutes = settings.snoozeMinutes
                                    )
                                    ReminderScheduler.scheduleMedicineAlarms(context, medWithTimes)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("DaroYarAlarm", "Alarm handling failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
