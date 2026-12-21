package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.ui.viewmodel.ScheduledDoseItem
import com.example.util.PersianCalendar
import com.example.util.toPersianDigits
import java.util.Calendar

@Composable
fun TodayScreen(
    uiState: DaroYarUiState,
    onAddMedicine: () -> Unit,
    onMarkTaken: (ScheduledDoseItem) -> Unit,
    onUndoTaken: (ScheduledDoseItem) -> Unit,
    onSnooze: (ScheduledDoseItem) -> Unit,
    onOpenSeniorMode: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenVip: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val nowCal = remember { Calendar.getInstance() }
    val greeting = remember { PersianCalendar.greetingForHour(nowCal.get(Calendar.HOUR_OF_DAY)) }
    val todayDate = remember { PersianCalendar.formatFullDateWithWeekday() }
    val profileName = uiState.activeProfile?.name ?: "پروفایل من"

    val total = uiState.totalTodayCount
    val taken = uiState.takenTodayCount
    val fraction = if (total == 0) 0f else taken.toFloat() / total.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(600),
        label = "todayProgress"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddMedicine,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("add_medicine_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "افزودن دارو")
                Spacer(Modifier.width(8.dp))
                Text("افزودن دارو", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with active profile chip + Senior Mode + About
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = onOpenProfiles,
                        shape = RoundedCornerShape(50.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_switcher_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = profileName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "تغییر پروفایل",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(
                            onClick = onOpenSeniorMode,
                            modifier = Modifier.testTag("senior_mode_shortcut")
                        ) {
                            Icon(
                                Icons.Filled.AccessibilityNew,
                                contentDescription = "حالت ساده سالمند",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onOpenAbout,
                            modifier = Modifier.testTag("about_shortcut_button")
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = "درباره ما",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Hero Progress Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldPrimary, EmeraldDeep)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$greeting، $profileName",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = todayDate,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MintContainer.copy(alpha = 0.92f)
                            )
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = PureWhite.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (total == 0) {
                                        "هنوز دارویی برای امروز ثبت نشده"
                                    } else if (taken == total) {
                                        "آفرین! همه داروهای امروز مصرف شد ✓"
                                    } else {
                                        "${taken.toPersianDigits()} از ${total.toPersianDigits()} دارو خورده شد"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        // Animated Circular Ring
                        Box(
                            modifier = Modifier.size(86.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 9.dp.toPx()
                                drawArc(
                                    color = PureWhite.copy(alpha = 0.22f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = if (total > 0 && taken == total) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedFraction,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${(fraction * 100).toInt().toPersianDigits()}٪",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Free tier non-ad VIP house banner
            if (!uiState.isVip) {
                item {
                    VipHouseBanner(onClick = onOpenVip)
                }
            }

            // Next upcoming dose highlight
            uiState.nextUpcomingDose?.let { next ->
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth().testTag("next_dose_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = PureWhite, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "نوبت بعدی: ${next.medicineWithTimes.medicine.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${PersianCalendar.formatDateTime(next.scheduledAtMillis)} • ${next.medicineWithTimes.medicine.doseAmount.toPersianDigits()} ${next.medicineWithTimes.medicine.doseUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // Low-stock warning banner
            if (uiState.lowStockMedicines.isNotEmpty()) {
                item {
                    val names = uiState.lowStockMedicines.joinToString("، ") { it.medicine.name }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AmberContainer,
                        border = BorderStroke(1.dp, SaffronAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("low_stock_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = "کمبود موجودی", tint = SaffronAmber)
                            Text(
                                text = "هشدار کمبود موجودی: $names",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnAmberContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Quick Senior Mode Banner Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenSeniorMode,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, TakenGreen.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = OnTakenGreenContainer, modifier = Modifier.size(20.dp))
                            Text("حالت درشت سالمند", style = MaterialTheme.typography.labelLarge, color = OnTakenGreenContainer, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text("تقویم و تاریخچه", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "داروهای امروز",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    if (total > 0) {
                        Text(
                            text = "${total.toPersianDigits()} نوبت",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.todayDoses.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Medication,
                        title = "لیست داروهای امروز خالی است",
                        subtitle = "با زدن دکمه «افزودن دارو»، اولین داروی خود یا عزیزتان را همراه با ساعت‌های یادآوری ثبت کنید.",
                        actionLabel = "افزودن اولین دارو",
                        onAction = onAddMedicine
                    )
                }
            } else {
                items(
                    items = uiState.todayDoses,
                    key = { "${it.medicineWithTimes.medicine.id}_${it.hour}_${it.minute}" }
                ) { dose ->
                    TodayDoseCard(
                        dose = dose,
                        onMarkTaken = { onMarkTaken(dose) },
                        onUndoTaken = { onUndoTaken(dose) },
                        onSnooze = { onSnooze(dose) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                MedicalDisclaimerCard()
            }
        }
    }
}

@Composable
private fun TodayDoseCard(
    dose: ScheduledDoseItem,
    onMarkTaken: () -> Unit,
    onUndoTaken: () -> Unit,
    onSnooze: () -> Unit
) {
    val med = dose.medicineWithTimes.medicine
    val isTaken = dose.status == "TAKEN"
    val isLate = dose.status == "LATE" || dose.status == "MISSED"
    val isSnoozed = dose.status == "SNOOZED"

    val borderColor = when {
        isTaken -> TakenGreen.copy(alpha = 0.4f)
        isLate -> MissedRed.copy(alpha = 0.45f)
        isSnoozed -> SaffronAmber.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.outline
    }

    val (statusText, statusBg, statusFg, statusIcon) = when (dose.status) {
        "TAKEN" -> Quad("خورده شد", TakenGreenContainer, OnTakenGreenContainer, Icons.Filled.CheckCircle)
        "MISSED" -> Quad("نخورده", MissedRedContainer, OnMissedRedContainer, Icons.Filled.ErrorOutline)
        "LATE" -> Quad("دیر شده", MissedRedContainer, OnMissedRedContainer, Icons.Filled.Schedule)
        "SNOOZED" -> Quad("بعداً یادآوری", AmberContainer, OnAmberContainer, Icons.Outlined.Snooze)
        else -> Quad("در انتظار", PendingContainer, PendingSlate, Icons.Filled.AccessTime)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isTaken) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_dose_card_${med.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MedicineFormBadge(
                    form = med.form,
                    size = 50.dp,
                    containerColor = if (isTaken) TakenGreenContainer else MaterialTheme.colorScheme.primaryContainer,
                    iconTint = if (isTaken) TakenGreen else MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = med.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${med.doseAmount.toPersianDigits()} ${med.doseUnit} • ${med.mealRelation}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = PersianCalendar.formatTime(dose.hour, dose.minute),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = statusText,
                        backgroundColor = statusBg,
                        contentColor = statusFg,
                        icon = statusIcon
                    )
                }
            }

            if (med.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = med.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            if (isTaken) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (dose.takenAtMillis != null) {
                            "ثبت‌شده در ساعت ${PersianCalendar.formatTimeFromMillis(dose.takenAtMillis)}"
                        } else "مصرف ثبت شد",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnTakenGreenContainer
                    )
                    TextButton(onClick = onUndoTaken) {
                        Icon(Icons.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("لغو ثبت")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onMarkTaken,
                        modifier = Modifier
                            .weight(1.6f)
                            .heightIn(min = 52.dp)
                            .testTag("take_dose_button_${med.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TakenGreen,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("خوردم", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Outlined.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("بعداً", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
