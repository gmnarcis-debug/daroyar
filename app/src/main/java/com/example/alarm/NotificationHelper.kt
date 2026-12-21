package com.example.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.util.toPersianDigits

object NotificationHelper {
    const val CHANNEL_REMINDER_ID = "daroyar_med_reminders"
    const val CHANNEL_REMINDER_ALARM_ID = "daroyar_med_reminders_alarm"
    const val CHANNEL_REMINDER_SILENT_ID = "daroyar_med_reminders_silent"

    const val EXTRA_MEDICINE_ID = "extra_medicine_id"
    const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"
    const val EXTRA_MEDICINE_NAME = "extra_medicine_name"
    const val EXTRA_DOSE_TEXT = "extra_dose_text"
    const val EXTRA_ATTEMPT = "extra_attempt"
    const val EXTRA_FROM_NOTIFICATION = "extra_from_notification"

    const val ACTION_FIRE_ALARM = "red.line.daro.ACTION_FIRE_ALARM"
    const val ACTION_MARK_TAKEN = "red.line.daro.ACTION_MARK_TAKEN"
    const val ACTION_SNOOZE = "red.line.daro.ACTION_SNOOZE"

    fun areNotificationsAllowed(context: Context): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            systemEnabled && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            systemEnabled
        }
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val notifSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: notifSound

            val notifAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val alarmAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val defaultChannel = NotificationChannel(
                CHANNEL_REMINDER_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400)
                setSound(notifSound, notifAttrs)
            }

            val loudAlarmChannel = NotificationChannel(
                CHANNEL_REMINDER_ALARM_ID,
                "${context.getString(R.string.notification_channel_name)} (زنگ بلند)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان با صدای زنگ هشدار بلند برای یادآوری دارو"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 250, 600, 250, 600)
                setSound(alarmSound, alarmAttrs)
            }

            val silentChannel = NotificationChannel(
                CHANNEL_REMINDER_SILENT_ID,
                "${context.getString(R.string.notification_channel_name)} (بی‌صدا)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                setSound(null, null)
                enableVibration(true)
            }

            manager.createNotificationChannel(defaultChannel)
            manager.createNotificationChannel(loudAlarmChannel)
            manager.createNotificationChannel(silentChannel)
        }
    }

    fun notificationIdFor(medicineId: Long, scheduledAt: Long): Int =
        kotlin.math.abs(((medicineId * 31_337L) xor (scheduledAt / 60_000L)).toInt())
            .let { if (it == 0) 1001 else it }

    fun showMedicationNotification(
        context: Context,
        medicineId: Long,
        medicineName: String,
        doseText: String,
        scheduledAt: Long,
        attempt: Int,
        snoozeMinutes: Int,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        alarmToneMode: String = "NOTIFICATION"
    ) {
        if (!areNotificationsAllowed(context)) return

        createChannels(context)
        val notificationId = notificationIdFor(medicineId, scheduledAt)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_FROM_NOTIFICATION, true)
            putExtra(EXTRA_MEDICINE_ID, medicineId)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val takenIntent = Intent(context, MedicationAlarmReceiver::class.java).apply {
            action = ACTION_MARK_TAKEN
            putExtra(EXTRA_MEDICINE_ID, medicineId)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra("notification_id", notificationId)
        }
        val takenPending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            takenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, MedicationAlarmReceiver::class.java).apply {
            action = ACTION_SNOOZE
            putExtra(EXTRA_MEDICINE_ID, medicineId)
            putExtra(EXTRA_MEDICINE_NAME, medicineName)
            putExtra(EXTRA_DOSE_TEXT, doseText)
            putExtra(EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(EXTRA_ATTEMPT, attempt)
            putExtra("notification_id", notificationId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (attempt >= 2) {
            "یادآوری دوم: وقت داروی $medicineName است"
        } else {
            "وقت داروی $medicineName است"
        }
        val body = if (attempt >= 2) {
            "مقدار: $doseText — لطفاً مصرف خود را ثبت کنید."
        } else {
            "مقدار مصرف: $doseText"
        }

        val channelId = when {
            !soundEnabled -> CHANNEL_REMINDER_SILENT_ID
            alarmToneMode == "ALARM" -> CHANNEL_REMINDER_ALARM_ID
            else -> CHANNEL_REMINDER_ID
        }

        val finalChannelId = if (vibrationEnabled) channelId else noVibrationChannel(context, channelId)

        val builder = NotificationCompat.Builder(context, finalChannelId)
            .setSmallIcon(R.drawable.ic_stat_medication)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "خوردم ✓", takenPending)

        // Only one follow-up reminder exists, so don't offer a snooze that would never ring.
        if (attempt < 2) {
            builder.addAction(0, "${snoozeMinutes.toPersianDigits()} دقیقه دیگر یادم بیار", snoozePending)
        }

        if (!vibrationEnabled) {
            builder.setVibrate(longArrayOf(0))
        }

        val notification = builder.build()
        // Keep ringing until the user opens the notification shade or answers.
        if (soundEnabled) notification.flags = notification.flags or android.app.Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    /** Android 8+ ignores per-notification vibration, so a separate channel is needed. */
    private fun noVibrationChannel(context: Context, baseId: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return baseId
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val base = manager.getNotificationChannel(baseId) ?: return baseId
        val id = baseId + "_novib"
        manager.createNotificationChannel(
            NotificationChannel(id, "${base.name} - بدون لرزش", NotificationManager.IMPORTANCE_HIGH).apply {
                description = base.description
                setSound(base.sound, base.audioAttributes)
                enableVibration(false)
            }
        )
        return id
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }
}
