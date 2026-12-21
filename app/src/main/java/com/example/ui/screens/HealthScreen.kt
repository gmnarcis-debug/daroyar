package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.FreeLimits
import com.example.data.local.HealthRecordEntity
import com.example.data.local.HealthTypes
import com.example.data.local.IntakeStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.util.PersianCalendar
import com.example.util.toEnglishDigits
import com.example.util.toPersianCleanString
import com.example.util.toPersianDigits

@Composable
fun HealthScreen(
    uiState: DaroYarUiState,
    initialTab: Int = 0, // 0 = Health Log, 1 = History & Calendar
    onAddHealthRecord: (type: String, v1: Double, v2: Double, note: String) -> Unit,
    onDeleteHealthRecord: (HealthRecordEntity) -> Unit,
    onManualLogIntake: (medicineId: Long, scheduledAt: Long) -> Unit,
    onOpenVip: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showManualLogDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = PureWhite,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("add_health_record_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "ثبت شاخص سلامت")
                    Spacer(Modifier.width(8.dp))
                    Text("ثبت جدید", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            } else if (uiState.medicines.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showManualLogDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = PureWhite,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Filled.EditCalendar, contentDescription = "ثبت دستی")
                    Spacer(Modifier.width(8.dp))
                    Text("ثبت دستی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "سلامت و تاریخچه مصرف",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("دفترچه سلامت")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("تقویم و تاریخچه")
                    }
                }
            }

            if (selectedTab == 0) {
                HealthLogTabContent(
                    uiState = uiState,
                    onDeleteRecord = onDeleteHealthRecord,
                    onAddClick = { showAddDialog = true },
                    onOpenVip = onOpenVip
                )
            } else {
                HistoryCalendarTabContent(
                    uiState = uiState,
                    onOpenVip = onOpenVip
                )
            }
        }
    }

    if (showAddDialog) {
        AddHealthRecordDialog(
            onDismiss = { showAddDialog = false },
            onSave = { type, v1, v2, note ->
                onAddHealthRecord(type, v1, v2, note)
                showAddDialog = false
            }
        )
    }

    if (showManualLogDialog) {
        ManualIntakeDialog(
            uiState = uiState,
            onDismiss = { showManualLogDialog = false },
            onConfirm = { medId, schedAt ->
                onManualLogIntake(medId, schedAt)
                showManualLogDialog = false
            }
        )
    }
}

@Composable
private fun HealthLogTabContent(
    uiState: DaroYarUiState,
    onDeleteRecord: (HealthRecordEntity) -> Unit,
    onAddClick: () -> Unit,
    onOpenVip: () -> Unit
) {
    var chartType by remember { mutableStateOf(HealthTypes.BP) }
    val sevenDaysAgo = remember { System.currentTimeMillis() - (FreeLimits.HISTORY_DAYS * 86_400_000L) }
    val visibleRecords = remember(uiState.healthRecords, uiState.isVip) {
        if (uiState.isVip) uiState.healthRecords else uiState.healthRecords.filter { it.recordedAt >= sevenDaysAgo }
    }
    val chartData = remember(visibleRecords, chartType) {
        visibleRecords.filter { it.type == chartType }.sortedBy { it.recordedAt }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Trend Chart Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.isVip) "نمودار روند سلامت" else "روند ۷ روز اخیر",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!uiState.isVip) {
                            TextButton(onClick = onOpenVip) {
                                Text("نمودار کامل (ویژه)")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(HealthTypes.BP, HealthTypes.SUGAR, HealthTypes.WEIGHT, HealthTypes.PULSE).forEach { t ->
                            FilterChip(
                                selected = chartType == t,
                                onClick = { chartType = t },
                                label = { Text(HealthTypes.label(t), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (chartData.size < 2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "برای نمایش نمودار حداقل ۲ مقدار ${HealthTypes.label(chartType)} ثبت کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        SimpleTrendLineChart(
                            points = chartData.map { it.value1.toFloat() },
                            lineColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        )
                    }
                }
            }
        }

        if (visibleRecords.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.MonitorHeart,
                    title = "هنوز شاخص سلامتی ثبت نشده",
                    subtitle = "فشار خون، قند خون، وزن یا نبض را ثبت کنید تا روند سلامتی خود را پیگیری نمایید.",
                    actionLabel = "ثبت فشار یا قند خون",
                    onAction = onAddClick
                )
            }
        } else {
            items(visibleRecords, key = { it.id }) { rec ->
                HealthRecordCard(rec = rec, onDelete = { onDeleteRecord(rec) })
            }
        }

        item {
            MedicalDisclaimerCard()
        }
    }
}

@Composable
private fun SimpleTrendLineChart(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
        if (points.size < 2) return@Canvas
        val maxVal = (points.maxOrNull() ?: 1f)
        val minVal = (points.minOrNull() ?: 0f)
        val range = (maxVal - minVal).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1)

        // Subtle horizontal guide lines
        for (i in 0..2) {
            val y = size.height * (i / 2f)
            drawLine(
                color = Color.LightGray.copy(alpha = 0.35f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val path = Path()
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = (v - minVal) / range
            val y = size.height - (normalized * size.height)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = (v - minVal) / range
            val y = size.height - (normalized * size.height)
            drawCircle(color = PureWhite, radius = 6.dp.toPx(), center = Offset(x, y))
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun HealthRecordCard(rec: HealthRecordEntity, onDelete: () -> Unit) {
    val warning = remember(rec) { PersianCalendar.evaluateHealthWarning(rec.type, rec.value1, rec.value2) }
    val valueDisplay = when (rec.type) {
        HealthTypes.BP -> "${rec.value1.toPersianCleanString()} / ${rec.value2.toPersianCleanString()} ${HealthTypes.unit(rec.type)}"
        HealthTypes.NOTE -> "یادداشت روزانه"
        else -> "${rec.value1.toPersianCleanString()} ${HealthTypes.unit(rec.type)}"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (warning != null) SaffronAmber.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = HealthTypes.label(rec.type),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = valueDisplay,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = PersianCalendar.formatDateTime(rec.recordedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = MissedRed)
                }
            }
            if (rec.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(rec.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (warning != null) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = AmberContainer) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = SaffronAmber, modifier = Modifier.size(18.dp))
                        Text(warning, style = MaterialTheme.typography.bodySmall, color = OnAmberContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCalendarTabContent(
    uiState: DaroYarUiState,
    onOpenVip: () -> Unit
) {
    val today = remember { PersianCalendar.today() }
    var viewYear by remember { mutableIntStateOf(today.year) }
    var viewMonth by remember { mutableIntStateOf(today.month) }

    val daysInMonth = PersianCalendar.daysInJalaliMonth(viewYear, viewMonth)
    val firstWeekday = PersianCalendar.firstDayOfMonthWeekdayIndex(viewYear, viewMonth)

    val adh = uiState.weeklyAdherence

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Weekly Adherence Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "گزارش پایبندی ۷ روز اخیر",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnMintContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AdherenceStat("درصد پایبندی", "${adh.adherencePercent.toPersianDigits()}٪", EmeraldPrimary)
                        AdherenceStat("مصرف‌شده", adh.totalTaken.toPersianDigits(), TakenGreen)
                        AdherenceStat("فراموش‌شده", adh.totalMissed.toPersianDigits(), MissedRed)
                    }
                    if (!adh.mostForgottenName.isNullOrBlank()) {
                        Text(
                            text = "پرفراموش‌ترین دارو: ${adh.mostForgottenName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnMintContainer
                        )
                    }
                }
            }
        }

        // Jalali Monthly Calendar Grid
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            if (viewMonth == 1) { viewMonth = 12; viewYear-- } else viewMonth--
                        }) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "ماه قبل")
                        }
                        Text(
                            text = "${PersianCalendar.MONTH_NAMES[viewMonth - 1]} ${viewYear.toPersianDigits()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = {
                            if (viewMonth == 12) { viewMonth = 1; viewYear++ } else viewMonth++
                        }) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "ماه بعد")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Weekday headers (شنبه ... جمعه)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        PersianCalendar.WEEKDAY_SHORT.forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    val totalCells = firstWeekday + daysInMonth
                    val rows = (totalCells + 6) / 7
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - firstWeekday + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dayStart = PersianCalendar.jalaliDayStartMillis(viewYear, viewMonth, dayNum)
                                    val dayEnd = dayStart + 86_400_000L
                                    val logsForDay = uiState.intakeLogs.filter { it.scheduledAt in dayStart until dayEnd }
                                    val dotColor = when {
                                        logsForDay.any { it.status == IntakeStatus.MISSED } -> MissedRed
                                        logsForDay.any { it.status == IntakeStatus.TAKEN || it.status == IntakeStatus.MANUAL } -> TakenGreen
                                        else -> Color.LightGray.copy(alpha = 0.7f)
                                    }
                                    val isToday = viewYear == today.year && viewMonth == today.month && dayNum == today.day
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isToday) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                            .padding(vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = dayNum.toPersianDigits(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        LegendDot(TakenGreen, "خورده")
                        LegendDot(MissedRed, "نخورده")
                        LegendDot(Color.LightGray, "ثبت‌نشده")
                    }
                }
            }
        }

        if (!uiState.isVip) {
            item {
                Surface(
                    onClick = onOpenVip,
                    shape = RoundedCornerShape(16.dp),
                    color = AmberContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "در نسخه رایگان ۷ روز آخر نمایش داده می‌شود. برای تاریخچه کامل و نمودار، نسخه ویژه را فعال کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnAmberContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Recent intake logs list
        val sevenDaysAgo = System.currentTimeMillis() - (FreeLimits.HISTORY_DAYS * 86_400_000L)
        val visibleLogs = if (uiState.isVip) uiState.intakeLogs else uiState.intakeLogs.filter { it.scheduledAt >= sevenDaysAgo }
        items(visibleLogs.take(30), key = { it.id }) { log ->
            val medName = uiState.medicines.firstOrNull { it.medicine.id == log.medicineId }?.medicine?.name ?: "دارو"
            val isTaken = log.status == IntakeStatus.TAKEN || log.status == IntakeStatus.MANUAL
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(medName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = PersianCalendar.formatDateTime(log.takenAt ?: log.scheduledAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (isTaken) "خورده شد ✓" else IntakeStatus.label(log.status),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isTaken) TakenGreen else MissedRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AdherenceStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = OnMintContainer.copy(alpha = 0.85f))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AddHealthRecordDialog(
    onDismiss: () -> Unit,
    onSave: (type: String, v1: Double, v2: Double, note: String) -> Unit
) {
    var type by remember { mutableStateOf(HealthTypes.BP) }
    var val1 by remember { mutableStateOf("") }
    var val2 by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت شاخص سلامت", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(HealthTypes.BP, HealthTypes.SUGAR, HealthTypes.WEIGHT, HealthTypes.PULSE).forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(HealthTypes.label(t), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (type == HealthTypes.BP) {
                    OutlinedTextField(
                        value = val1,
                        onValueChange = { val1 = it },
                        label = { Text("فشار بالا (سیستولیک)") },
                        placeholder = { Text("مثلاً ۱۲۰") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = val2,
                        onValueChange = { val2 = it },
                        label = { Text("فشار پایین (دیاستولیک)") },
                        placeholder = { Text("مثلاً ۸۰") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                } else {
                    OutlinedTextField(
                        value = val1,
                        onValueChange = { val1 = it },
                        label = { Text("${HealthTypes.label(type)} (${HealthTypes.unit(type)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("یادداشت (اختیاری)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v1 = val1.toEnglishDigits().toDoubleOrNull() ?: 0.0
                    val v2 = val2.toEnglishDigits().toDoubleOrNull() ?: 0.0
                    if (v1 > 0.0) {
                        onSave(type, v1, v2, note)
                    }
                }
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun ManualIntakeDialog(
    uiState: DaroYarUiState,
    onDismiss: () -> Unit,
    onConfirm: (medicineId: Long, scheduledAt: Long) -> Unit
) {
    var selectedMed by remember { mutableStateOf(uiState.medicines.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت دستی مصرف دارو", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("کدام دارو را امروز مصرف کرده‌اید؟", style = MaterialTheme.typography.bodyMedium)
                uiState.medicines.forEach { m ->
                    val isSel = selectedMed?.medicine?.id == m.medicine.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMed = m }
                    ) {
                        Text(
                            text = m.medicine.name,
                            modifier = Modifier.padding(12.dp),
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedMed?.let {
                        // Prefer the earliest dose of today that isn't recorded yet.
                        val due = uiState.todayDoses.firstOrNull { d ->
                            d.medicineWithTimes.medicine.id == it.medicine.id && d.status != "TAKEN"
                        }
                        val firstTime = it.times.minByOrNull { t -> t.hour * 60 + t.minute }
                        val sched = if (due != null) {
                            due.scheduledAtMillis
                        } else if (firstTime != null && uiState.todayDoses.none { d -> d.medicineWithTimes.medicine.id == it.medicine.id }) {
                            PersianCalendar.scheduledMillisForDay(PersianCalendar.startOfDayMillis(), firstTime.hour, firstTime.minute)
                        } else System.currentTimeMillis() // extra, unscheduled dose
                        onConfirm(it.medicine.id, sched)
                    }
                }
            ) { Text("ثبت مصرف") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
