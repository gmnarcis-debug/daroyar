package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.domain.ScheduleCalculator
import com.example.ui.components.MedicineFormBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.util.PersianCalendar
import com.example.util.toEnglishDigits
import com.example.util.toPersianCleanString
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicineDetailScreen(
    medWithTimes: MedicineWithTimes?,
    logs: List<IntakeLogEntity>,
    revisions: List<IntakeLogRevisionEntity>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    onUpdateStock: (Double?) -> Unit,
    onCorrectStatus: (scheduledAt: Long, newStatus: String, reason: String) -> Unit
) {
    if (medWithTimes == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("جزئیات دارو") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "بازگشت")
                        }
                    }
                )
            }
        ) { p ->
            Box(Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("دارو یافت نشد.")
            }
        }
        return
    }

    val med = medWithTimes.medicine
    val nextDose = remember(medWithTimes) { ScheduleCalculator.computeNextOccurrence(medWithTimes) }
    val scheduleText = remember(medWithTimes) { ScheduleCalculator.scheduleSummaryText(medWithTimes) }
    val isLowStock = med.stockQuantity != null && med.stockQuantity <= (med.lowStockThreshold ?: 5.0)

    var showStockDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var logToEdit by remember { mutableStateOf<IntakeLogEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(med.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "ویرایش دارو", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف دارو", tint = MissedRed)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Summary Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (!med.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = med.photoUri,
                                    contentDescription = med.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                                )
                            } else {
                                MedicineFormBadge(form = med.form, size = 68.dp)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(med.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${med.doseAmount.toPersianDigits()} ${med.doseUnit} • ${med.form} • ${med.routeOfAdministration}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = if (med.isActive) "فعال" else "غیرفعال",
                                        backgroundColor = if (med.isActive) TakenGreenContainer else AmberContainer,
                                        contentColor = if (med.isActive) OnTakenGreenContainer else OnAmberContainer
                                    )
                                    StatusPill(
                                        text = med.category,
                                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (nextDose != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = TakenGreenContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = OnTakenGreenContainer)
                                    Text(
                                        text = "زمان نوبت بعدی: ${PersianCalendar.formatDateTime(nextDose)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = OnTakenGreenContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onToggleActive,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (med.isActive) "توقف موقت" else "فعال‌سازی مجدد")
                            }
                            Button(
                                onClick = onEdit,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("ویرایش اطلاعات")
                            }
                        }
                    }
                }
            }

            // Full Details Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("مشخصات کامل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DetailRow("برنامه زمانی", scheduleText)
                        DetailRow("زمان نسبت به غذا", med.mealRelation)
                        if (med.brandName.isNotBlank()) DetailRow("نام تجاری", med.brandName)
                        if (med.activeIngredient.isNotBlank()) DetailRow("ماده مؤثره", med.activeIngredient)
                        DetailRow(
                            "شروع دوره",
                            PersianCalendar.fromMillis(ScheduleCalculator.effectiveStartMillis(med)).formatLong()
                        )
                        ScheduleCalculator.effectiveEndMillis(med)?.let { end ->
                            DetailRow("پایان دوره", PersianCalendar.fromMillis(end).formatLong())
                        }
                        if (med.note.isNotBlank()) DetailRow("توضیحات", med.note)
                    }
                }
            }

            // Stock Management Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isLowStock) AmberContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isLowStock) SaffronAmber else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("موجودی دارو", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (med.stockQuantity != null) {
                                    "${med.stockQuantity.toPersianCleanString()} ${med.doseUnit}" +
                                        if (isLowStock) " — هشدار کمبود موجودی!" else ""
                                } else "موجودی ثبت نشده",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isLowStock) OnAmberContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = { showStockDialog = true }) {
                            Text("به‌روزرسانی موجودی")
                        }
                    }
                }
            }

            // Per-Medicine Intake History with Correction
            item {
                Text("تاریخچه مصرف این دارو", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (logs.isEmpty()) {
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "هنوز سابقه مصرفی برای این دارو ثبت نشده است.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(logs.take(30), key = { it.id }) { log ->
                    val statusColor = when (log.status) {
                        IntakeStatus.TAKEN, IntakeStatus.MANUAL -> TakenGreen
                        IntakeStatus.MISSED -> MissedRed
                        IntakeStatus.SNOOZED -> SaffronAmber
                        else -> PendingSlate
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth().clickable { logToEdit = log }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "برنامه: ${PersianCalendar.formatDateTime(log.scheduledAt)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (log.takenAt != null) {
                                    Text(
                                        "مصرف واقعی: ${PersianCalendar.formatDateTime(log.takenAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "برای اصلاح وضعیت لمس کنید",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = IntakeStatus.label(log.status),
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Revision Audit Log
            if (revisions.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("تاریخچه تغییرات وضعیت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                items(revisions.take(15), key = { it.id }) { rev ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "${IntakeStatus.label(rev.previousStatus)} ← ${IntakeStatus.label(rev.newStatus)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${PersianCalendar.formatDateTime(rev.changedAt)}" +
                                    if (rev.reason.isNotBlank()) " • ${rev.reason}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStockDialog) {
        var stockInput by remember { mutableStateOf(med.stockQuantity?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = { showStockDialog = false },
            title = { Text("به‌روزرسانی موجودی") },
            text = {
                OutlinedTextField(
                    value = stockInput,
                    onValueChange = { stockInput = it },
                    label = { Text("مقدار باقی‌مانده (${med.doseUnit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateStock(stockInput.toEnglishDigits().toDoubleOrNull())
                    showStockDialog = false
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showStockDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف دارو") },
            text = { Text("آیا مطمئن هستید که می‌خواهید «${med.name}» و سوابق آن را حذف کنید؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MissedRed)
                ) { Text("حذف شود", color = PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("انصراف") }
            }
        )
    }

    if (logToEdit != null) {
        val target = logToEdit!!
        var selectedStatus by remember(target) { mutableStateOf(target.status) }
        var reason by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { logToEdit = null },
            title = { Text("اصلاح وضعیت نوبت") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        IntakeStatus.TAKEN,
                        IntakeStatus.SKIPPED,
                        IntakeStatus.SNOOZED,
                        IntakeStatus.MISSED
                    ).forEach { st ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedStatus = st }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedStatus == st, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(IntakeStatus.label(st))
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("دلیل تغییر (اختیاری)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCorrectStatus(target.scheduledAt, selectedStatus, reason)
                    logToEdit = null
                }) { Text("ثبت تغییر") }
            },
            dismissButton = {
                TextButton(onClick = { logToEdit = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
