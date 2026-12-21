package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.FreeLimits
import com.example.data.local.MedicineCategories
import com.example.data.local.MedicineWithTimes
import com.example.domain.ScheduleCalculator
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MedicineFormBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.util.PersianCalendar
import com.example.util.toPersianCleanString
import com.example.util.toPersianDigits

@Composable
fun MedicinesScreen(
    uiState: DaroYarUiState,
    onAddMedicine: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onEditMedicine: (Long) -> Unit,
    onToggleActive: (MedicineWithTimes) -> Unit,
    onDeleteMedicine: (MedicineWithTimes) -> Unit,
    onOpenVip: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL, ACTIVE, PAUSED, COMPLETED
    var categoryFilter by remember { mutableStateOf("همه") }
    var deleteCandidate by remember { mutableStateOf<MedicineWithTimes?>(null) }

    val nowMillis = remember(uiState.medicines) { System.currentTimeMillis() }

    val filtered = remember(uiState.medicines, searchQuery, statusFilter, categoryFilter, nowMillis) {
        val q = searchQuery.trim().lowercase()
        uiState.medicines.filter { mt ->
            val m = mt.medicine
            val completed = ScheduleCalculator.isCourseCompleted(m, nowMillis)
            val matchesStatus = when (statusFilter) {
                "ACTIVE" -> m.isActive && !completed
                "PAUSED" -> !m.isActive && !completed
                "COMPLETED" -> completed
                else -> true
            }
            val matchesCategory = categoryFilter == "همه" || m.category == categoryFilter
            val matchesSearch = q.isEmpty() ||
                m.name.lowercase().contains(q) ||
                m.brandName.lowercase().contains(q) ||
                m.activeIngredient.lowercase().contains(q) ||
                m.category.lowercase().contains(q)
            matchesStatus && matchesCategory && matchesSearch
        }
    }

    val reachedLimit = !uiState.isVip && uiState.medicines.size >= FreeLimits.MAX_MEDICINES

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (reachedLimit) onOpenVip() else onAddMedicine() },
                containerColor = if (reachedLimit) SaffronAmber else MaterialTheme.colorScheme.primary,
                contentColor = PureWhite,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.testTag("medicines_add_fab")
            ) {
                Icon(
                    if (reachedLimit) Icons.Filled.WorkspacePremium else Icons.Filled.Add,
                    contentDescription = "افزودن دارو"
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (reachedLimit) "ارتقا به ویژه" else "افزودن دارو",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "لیست داروها",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (uiState.isVip) {
                            "${uiState.medicines.size.toPersianDigits()} دارو (نسخه ویژه نامحدود)"
                        } else {
                            "${uiState.medicines.size.toPersianDigits()} از ${FreeLimits.MAX_MEDICINES.toPersianDigits()} دارو (نسخه رایگان)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Search box
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("جستجو در نام، برند، ماده مؤثره یا دسته...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "جستجو") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "پاک کردن")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medicines_search_input")
                )
            }

            if (reachedLimit) {
                item {
                    Surface(
                        onClick = onOpenVip,
                        shape = RoundedCornerShape(18.dp),
                        color = AmberContainer,
                        border = BorderStroke(1.dp, SaffronAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = SaffronAmber)
                            Text(
                                text = "به سقف ۵ داروی نسخه رایگان رسیده‌اید. برای ثبت داروهای نامحدود نسخه ویژه را فعال کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnAmberContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == "ALL",
                        onClick = { statusFilter = "ALL" },
                        label = { Text("همه (${uiState.medicines.size.toPersianDigits()})") }
                    )
                    FilterChip(
                        selected = statusFilter == "ACTIVE",
                        onClick = { statusFilter = "ACTIVE" },
                        label = { Text("فعال") }
                    )
                    FilterChip(
                        selected = statusFilter == "PAUSED",
                        onClick = { statusFilter = "PAUSED" },
                        label = { Text("غیرفعال") }
                    )
                    FilterChip(
                        selected = statusFilter == "COMPLETED",
                        onClick = { statusFilter = "COMPLETED" },
                        label = { Text("دوره تمام‌شده") }
                    )
                }
            }

            // Category filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("همه") + MedicineCategories.all).forEach { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Medication,
                        title = "دارویی یافت نشد",
                        subtitle = if (searchQuery.isNotBlank()) "عبارت جستجو یا فیلترها را تغییر دهید." else "داروهای خود را با نام، دوز و برنامه زمانی انعطاف‌پذیر اضافه کنید.",
                        actionLabel = if (reachedLimit) "مشاهده نسخه ویژه" else "افزودن دارو",
                        onAction = { if (reachedLimit) onOpenVip() else onAddMedicine() }
                    )
                }
            } else {
                items(filtered, key = { it.medicine.id }) { item ->
                    MedicineListCard(
                        medWithTimes = item,
                        nowMillis = nowMillis,
                        onOpenDetail = { onOpenDetail(item.medicine.id) },
                        onEdit = { onEditMedicine(item.medicine.id) },
                        onToggleActive = { onToggleActive(item) },
                        onDelete = { deleteCandidate = item }
                    )
                }
            }
        }
    }

    if (deleteCandidate != null) {
        val target = deleteCandidate!!
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("حذف دارو") },
            text = { Text("آیا مطمئن هستید که می‌خواهید داروی «${target.medicine.name}» و تمام یادآورهای آن را حذف کنید؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMedicine(target)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MissedRed)
                ) {
                    Text("حذف شود", color = PureWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun MedicineListCard(
    medWithTimes: MedicineWithTimes,
    nowMillis: Long,
    onOpenDetail: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val med = medWithTimes.medicine
    val isCompleted = ScheduleCalculator.isCourseCompleted(med, nowMillis)
    val nextDoseMillis = remember(medWithTimes, nowMillis) {
        if (med.isActive && !isCompleted) ScheduleCalculator.computeNextOccurrence(medWithTimes, nowMillis) else null
    }
    val isLowStock = med.stockQuantity != null && med.stockQuantity <= (med.lowStockThreshold ?: 5.0)
    val scheduleText = remember(medWithTimes) { ScheduleCalculator.scheduleSummaryText(medWithTimes) }

    Surface(
        onClick = onOpenDetail,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isLowStock -> SaffronAmber.copy(alpha = 0.7f)
                med.isActive && !isCompleted -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("medicine_card_${med.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!med.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = med.photoUri,
                        contentDescription = med.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    MedicineFormBadge(
                        form = med.form,
                        size = 52.dp,
                        containerColor = if (med.isActive && !isCompleted) MaterialTheme.colorScheme.primaryContainer else PendingContainer,
                        iconTint = if (med.isActive && !isCompleted) MaterialTheme.colorScheme.primary else PendingSlate
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = med.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        when {
                            isCompleted -> StatusPill("تمام‌شده", PendingContainer, PendingSlate)
                            med.isActive -> StatusPill("فعال", TakenGreenContainer, OnTakenGreenContainer)
                            else -> StatusPill("غیرفعال", AmberContainer, OnAmberContainer)
                        }
                    }
                    Text(
                        text = buildString {
                            append("${med.doseAmount.toPersianDigits()} ${med.doseUnit}")
                            append(" • ${med.category}")
                            if (med.brandName.isNotBlank()) append(" (${med.brandName})")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = scheduleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }

            if (nextDoseMillis != null) {
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = TakenGreen, modifier = Modifier.size(16.dp))
                    Text(
                        text = "نوبت بعدی: ${PersianCalendar.formatDateTime(nextDoseMillis)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TakenGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (med.stockQuantity != null) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (isLowStock) Icons.Filled.WarningAmber else Icons.Filled.Inventory2,
                        contentDescription = null,
                        tint = if (isLowStock) SaffronAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "موجودی: ${med.stockQuantity.toPersianCleanString()} ${med.doseUnit}" +
                            if (isLowStock) " (کمبود موجودی)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLowStock) OnAmberContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isLowStock) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onToggleActive) {
                    Icon(
                        if (med.isActive) Icons.Outlined.PauseCircle else Icons.Outlined.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (med.isActive) "توقف موقت" else "فعال‌سازی")
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "ویرایش دارو", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "حذف دارو", tint = MissedRed)
                    }
                }
            }
        }
    }
}
