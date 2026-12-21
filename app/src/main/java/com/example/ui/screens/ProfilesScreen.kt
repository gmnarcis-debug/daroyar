package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FreeLimits
import com.example.data.local.ProfileEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.util.PersianCalendar
import com.example.util.toEnglishDigits
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    uiState: DaroYarUiState,
    onBack: () -> Unit,
    onSelectProfile: (Long) -> Unit,
    onSaveProfile: (name: String, birthYear: Int?, existingId: Long) -> Unit,
    onDeleteProfile: (ProfileEntity) -> Unit,
    onOpenVip: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ProfileEntity?>(null) }
    val reachedLimit = !uiState.isVip && uiState.profiles.size >= FreeLimits.MAX_PROFILES
    val currentJalaliYear = remember { PersianCalendar.today().year }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("پروفایل‌ها", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "بازگشت")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (reachedLimit) onOpenVip() else {
                        editingProfile = null
                        showAddDialog = true
                    }
                },
                containerColor = if (reachedLimit) SaffronAmber else MaterialTheme.colorScheme.primary,
                contentColor = PureWhite
            ) {
                Icon(if (reachedLimit) Icons.Filled.WorkspacePremium else Icons.Filled.PersonAdd, null)
                Spacer(Modifier.width(8.dp))
                Text(if (reachedLimit) "ارتقا برای پروفایل بیشتر" else "پروفایل جدید")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (reachedLimit) {
                item {
                    Surface(
                        onClick = onOpenVip,
                        shape = RoundedCornerShape(16.dp),
                        color = AmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "در نسخه رایگان ۱ پروفایل فعال است. برای مدیریت هم‌زمان چند سالمند، نسخه ویژه را فعال کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnAmberContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            items(uiState.profiles, key = { it.id }) { profile ->
                val isActive = profile.id == uiState.activeProfile?.id
                val ageText = profile.birthYear?.let { by ->
                    val age = (currentJalaliYear - by).coerceAtLeast(0)
                    "سن: ${age.toPersianDigits()} سال (تولد ${by.toPersianDigits()})"
                } ?: "سال تولد ثبت نشده"

                Surface(
                    onClick = { onSelectProfile(profile.id) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isActive) 2.dp else 1.dp,
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (isActive) PureWhite else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(ageText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (isActive) {
                                Text("پروفایل فعال", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = {
                            editingProfile = profile
                            showAddDialog = true
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = "ویرایش پروفایل", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (uiState.profiles.size > 1) {
                            IconButton(onClick = { onDeleteProfile(profile) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "حذف پروفایل", tint = MissedRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember(editingProfile) { mutableStateOf(editingProfile?.name ?: "") }
        var yearText by remember(editingProfile) { mutableStateOf(editingProfile?.birthYear?.toString() ?: "") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editingProfile == null) "افزودن پروفایل جدید" else "ویرایش پروفایل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام *") },
                        placeholder = { Text("مثلاً مادر عزیز") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { c -> c.isDigit() || c in '۰'..'۹' } },
                        label = { Text("سال تولد شمسی (اختیاری)") },
                        placeholder = { Text("مثلاً ۱۳۳۵") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isNotEmpty()) {
                            onSaveProfile(
                                name,
                                yearText.toEnglishDigits().toIntOrNull(),
                                editingProfile?.id ?: 0L
                            )
                            showAddDialog = false
                        }
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("انصراف") }
            }
        )
    }
}
