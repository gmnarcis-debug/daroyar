package com.example.ui.screens

import androidx.lifecycle.compose.LifecycleResumeEffect
import android.net.Uri
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.alarm.NotificationHelper
import com.example.alarm.ReminderScheduler
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.util.toPersianDigits
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: DaroYarUiState,
    onToggleSeniorMode: () -> Unit,
    onSetSound: (Boolean) -> Unit,
    onSetVibration: (Boolean) -> Unit,
    onSetAlarmToneMode: (String) -> Unit,
    onSetSnoozeMinutes: (Int) -> Unit,
    onSetQuietHours: (Int, Int) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetAccentTheme: (String) -> Unit,
    onRescheduleAll: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenVip: () -> Unit,
    onOpenAbout: () -> Unit,
    onExportBackup: suspend () -> String,
    onExportLogsCsv: suspend () -> String,
    onImportBackup: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.settings

    var notificationsAllowed by remember { mutableStateOf(NotificationHelper.areNotificationsAllowed(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context)) }
    // Re-check after returning from system settings.
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationHelper.areNotificationsAllowed(context)
        exactAlarmAllowed = ReminderScheduler.canScheduleExactAlarms(context)
        onPauseOrDispose { }
    }

    var showSnoozeDialog by remember { mutableStateOf(false) }
    var showQuietDialog by remember { mutableStateOf(false) }
    var showToneDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var showReliabilityDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onExportBackup()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    onMessage("فایل پشتیبان با موفقیت ذخیره شد.")
                } catch (_: Exception) {
                    onMessage("ذخیره فایل پشتیبان انجام نشد.")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = onExportLogsCsv()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    onMessage("گزارش سوابق مصرف (CSV) با موفقیت ذخیره شد.")
                } catch (_: Exception) {
                    onMessage("ذخیره فایل گزارش انجام نشد.")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    if (!json.isNullOrBlank()) onImportBackup(json)
                    else onMessage("فایل انتخاب‌شده خالی است.")
                } catch (_: Exception) {
                    onMessage("خواندن فایل پشتیبان ممکن نبود.")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "تنظیمات",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // VIP Card
        item {
            Surface(
                onClick = onOpenVip,
                shape = RoundedCornerShape(22.dp),
                color = if (uiState.isVip) TakenGreenContainer else AmberContainer,
                border = BorderStroke(1.dp, if (uiState.isVip) TakenGreen.copy(alpha = 0.4f) else SaffronAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("settings_vip_row")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        if (uiState.isVip) Icons.Filled.Verified else Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = if (uiState.isVip) TakenGreen else SaffronAmber,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.isVip) "نسخه ویژه فعال است ✓" else "نسخه ویژه برنامه",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.isVip) OnTakenGreenContainer else OnAmberContainer
                        )
                        Text(
                            text = if (uiState.isVip) "همه قابلیت‌های ویژه برای شما باز است" else "یک بار پرداخت، همیشه استفاده کن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.isVip) OnTakenGreenContainer.copy(alpha = 0.85f) else OnAmberContainer.copy(alpha = 0.85f)
                        )
                    }
                    Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = if (uiState.isVip) OnTakenGreenContainer else OnAmberContainer)
                }
            }
        }

        // Management Group
        item {
            SettingsGroup(title = "مدیریت و خانواده") {
                SettingsRow(
                    icon = Icons.Filled.AccessibilityNew,
                    title = "حالت ساده سالمند",
                    subtitle = "فونت درشت و دکمه‌های بزرگ برای استفاده آسان‌تر",
                    onClick = onToggleSeniorMode,
                    modifier = Modifier.testTag("settings_senior_mode_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Group,
                    title = "پروفایل‌ها",
                    subtitle = "پروفایل فعال: ${uiState.activeProfile?.name ?: "—"}",
                    onClick = onOpenProfiles,
                    modifier = Modifier.testTag("settings_profiles_row")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.FamilyRestroom,
                    title = "اعضای خانواده و گزارش",
                    subtitle = "${uiState.familyMembers.size.toPersianDigits()} عضو ثبت‌شده",
                    onClick = onOpenFamily,
                    modifier = Modifier.testTag("settings_family_row")
                )
            }
        }

        // Notifications & Diagnostics Group
        item {
            SettingsGroup(title = "اعلان‌ها، هشدار دقیق و سازگاری گوشی") {
                SettingsSwitchRow(Icons.Outlined.VolumeUp, "صدای اعلان", settings.soundEnabled, onSetSound)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsSwitchRow(Icons.Outlined.Vibration, "لرزش اعلان", settings.vibrationEnabled, onSetVibration)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.MusicNote,
                    title = "نوع صدای هشدار",
                    subtitle = if (settings.alarmToneMode == "ALARM") "زنگ هشدار بلند" else "صدای اعلان استاندارد",
                    onClick = { showToneDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Snooze,
                    title = "مدت تعویق (اسنوز)",
                    subtitle = "${settings.snoozeMinutes.toPersianDigits()} دقیقه",
                    onClick = { showSnoozeDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Bedtime,
                    title = "ساعت خاموشی",
                    subtitle = "از ${settings.quietStartHour.toPersianDigits()}:۰۰ تا ${settings.quietEndHour.toPersianDigits()}:۰۰",
                    onClick = { showQuietDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Alarm,
                    title = "وضعیت مجوزها و راهنمای دقت هشدار",
                    subtitle = "اعلان: ${if (notificationsAllowed) "فعال" else "غیرفعال"} • هشدار دقیق: ${if (exactAlarmAllowed) "مجاز" else "محدود"}",
                    onClick = { showReliabilityDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Refresh,
                    title = "بازنشانی تمام یادآورهای فعال",
                    subtitle = "زمان‌بندی مجدد در صورت تغییر ساعت یا بروزرسانی گوشی",
                    onClick = onRescheduleAll
                )
            }
        }

        // Appearance Customization Group
        item {
            SettingsGroup(title = "ظاهر، فونت و رنگ‌بندی") {
                SettingsSwitchRow(Icons.Outlined.DarkMode, "حالت تیره (شب)", settings.darkMode, onToggleDarkMode)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.TextFields,
                    title = "اندازه نوشته (فونت)",
                    subtitle = when {
                        settings.fontScale <= 0.92f -> "کوچک"
                        settings.fontScale >= 1.25f -> "خیلی بزرگ"
                        settings.fontScale >= 1.1f -> "بزرگ"
                        else -> "معمولی"
                    },
                    onClick = { showFontDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = "رنگ‌بندی برنامه",
                    subtitle = when (settings.accentTheme) {
                        "OCEAN" -> "آبی آرامش"
                        "VIOLET" -> "بنفش ملایم"
                        "WARM" -> "نارنجی گرم"
                        else -> "زمردی (پیش‌فرض)"
                    },
                    onClick = { showAccentDialog = true }
                )
            }
        }

        // Backup & Export Group
        item {
            SettingsGroup(title = "پشتیبان‌گیری و خروجی گزارش") {
                SettingsRow(
                    icon = Icons.Outlined.FileUpload,
                    title = "تهیه فایل پشتیبان کامل (JSON)",
                    subtitle = "ذخیره تمام داروها، پروفایل‌ها و سوابق در گوشی",
                    onClick = { exportLauncher.launch("daroyar_backup.json") }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.FileDownload,
                    title = "بازیابی از فایل پشتیبان",
                    subtitle = "وارد کردن فایل ذخیره‌شده قبلی",
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.TableChart,
                    title = "خروجی CSV از سوابق مصرف",
                    subtitle = "مناسب مشاهده در اکسل یا ارائه به پزشک",
                    onClick = { exportCsvLauncher.launch("daroyar_intake_logs.csv") }
                )
            }
        }

        // About Group
        item {
            SettingsGroup(title = "درباره برنامه") {
                SettingsRow(
                    icon = Icons.Outlined.Language,
                    title = "زبان برنامه",
                    subtitle = "فارسی (راست‌چین • تاریخ هجری شمسی)",
                    onClick = {}
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                SettingsRow(
                    icon = Icons.Outlined.Info,
                    title = "درباره ما و حریم خصوصی",
                    subtitle = "تیم نرم افزاری ردلاین سافت البرز • ثبت نظر",
                    onClick = onOpenAbout,
                    modifier = Modifier.testTag("settings_about_row")
                )
            }
        }

        item { MedicalDisclaimerCard() }
    }

    if (showToneDialog) {
        AlertDialog(
            onDismissRequest = { showToneDialog = false },
            title = { Text("انتخاب نوع صدای هشدار") },
            text = {
                Column {
                    listOf("NOTIFICATION" to "صدای اعلان استاندارد", "ALARM" to "زنگ هشدار بلند").forEach { (code, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetAlarmToneMode(code)
                                showToneDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.alarmToneMode == code, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showToneDialog = false }) { Text("بستن") } }
        )
    }

    if (showFontDialog) {
        val options = listOf(0.9f to "کوچک", 1.0f to "معمولی", 1.15f to "بزرگ", 1.3f to "خیلی بزرگ")
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            title = { Text("اندازه نوشته (علاوه بر تنظیمات گوشی)") },
            text = {
                Column {
                    options.forEach { (scale, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetFontScale(scale)
                                showFontDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = kotlin.math.abs(settings.fontScale - scale) < 0.05f, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFontDialog = false }) { Text("بستن") } }
        )
    }

    if (showAccentDialog) {
        val themes = listOf(
            Triple("EMERALD", "زمردی (پیش‌فرض)", Color(0xFF0B6E5E)),
            Triple("OCEAN", "آبی آرامش", Color(0xFF0369A1)),
            Triple("VIOLET", "بنفش ملایم", Color(0xFF6D28D9)),
            Triple("WARM", "نارنجی گرم", Color(0xFFC2410C))
        )
        AlertDialog(
            onDismissRequest = { showAccentDialog = false },
            title = { Text("انتخاب رنگ‌بندی") },
            text = {
                Column {
                    themes.forEach { (code, label, swatch) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetAccentTheme(code)
                                showAccentDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = settings.accentTheme == code, onClick = null)
                            Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(swatch))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAccentDialog = false }) { Text("بستن") } }
        )
    }

    if (showReliabilityDialog) {
        AlertDialog(
            onDismissRequest = { showReliabilityDialog = false },
            title = { Text("دقت یادآورها و محدودیت‌های اندروید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• مجوز اعلان (اندروید ۱۳+): ${if (notificationsAllowed) "فعال ✓" else "غیرفعال — لطفاً فعال کنید"}")
                    Text("• مجوز هشدار دقیق (AlarmManager): ${if (exactAlarmAllowed) "مجاز ✓" else "محدود — ممکن است با تأخیر نمایش داده شود"}")
                    Text(
                        "توجه مهم: در گوشی‌های مختلف (به‌ویژه شیائومی، سامسونگ و هواوی)، حالت‌های صرفه‌جویی باتری و بستن خودکار برنامه‌ها در پس‌زمینه می‌توانند زمان هشدار را با تأخیر مواجه کنند. به همین دلیل هیچ برنامه‌ای نمی‌تواند تحویل ۱۰۰٪ بدون تأخیر را تضمین کند، اما با غیرفعال‌سازی بهینه‌سازی باتری بهترین نتیجه را می‌گیرید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmAllowed) {
                        Button(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                                    )
                                } catch (_: Exception) {
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("تنظیم مجوز هشدار دقیق") }
                    }
                    if (!notificationsAllowed) {
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("فعال کردن مجوز اعلان") }
                    }
                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("باز کردن تنظیمات باتری") }
                }
            },
            confirmButton = { TextButton(onClick = { showReliabilityDialog = false }) { Text("متوجه شدم") } }
        )
    }

    if (showSnoozeDialog) {
        AlertDialog(
            onDismissRequest = { showSnoozeDialog = false },
            title = { Text("مدت یادآوری مجدد (اسنوز)") },
            text = {
                Column {
                    listOf(5, 10, 15).forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetSnoozeMinutes(m)
                                showSnoozeDialog = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.snoozeMinutes == m, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text("${m.toPersianDigits()} دقیقه")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSnoozeDialog = false }) { Text("بستن") } }
        )
    }

    if (showQuietDialog) {
        var start by remember { mutableIntStateOf(settings.quietStartHour) }
        var end by remember { mutableIntStateOf(settings.quietEndHour) }
        AlertDialog(
            onDismissRequest = { showQuietDialog = false },
            title = { Text("ساعت خاموشی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "اعلان‌های غیرضروری در این بازه ساکت می‌شوند، اما یادآور داروهای تنظیم‌شده شما همچنان فعال می‌ماند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("شروع:")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { start = if (start == 0) 23 else start - 1 }) { Icon(Icons.Filled.Remove, null) }
                            Text("${start.toPersianDigits()}:۰۰", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { start = (start + 1) % 24 }) { Icon(Icons.Filled.Add, null) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("پایان:")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { end = if (end == 0) 23 else end - 1 }) { Icon(Icons.Filled.Remove, null) }
                            Text("${end.toPersianDigits()}:۰۰", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { end = (end + 1) % 24 }) { Icon(Icons.Filled.Add, null) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetQuietHours(start, end)
                    showQuietDialog = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showQuietDialog = false }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = 58.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
