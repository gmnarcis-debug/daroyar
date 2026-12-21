package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FamilyRoles
import com.example.data.local.FreeLimits
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyScreen(
    uiState: DaroYarUiState,
    dailyReportText: String,
    onBack: () -> Unit,
    onAddMember: (name: String, contact: String, role: String) -> Unit,
    onDeleteMember: (com.example.data.local.FamilyMemberEntity) -> Unit,
    onOpenVip: () -> Unit
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    val reachedLimit = !uiState.isVip && uiState.familyMembers.size >= FreeLimits.MAX_FAMILY_MEMBERS

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("خانواده و گزارش روزانه", fontWeight = FontWeight.Bold) },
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
                onClick = { if (reachedLimit) onOpenVip() else showAddDialog = true },
                containerColor = if (reachedLimit) SaffronAmber else MaterialTheme.colorScheme.primary,
                contentColor = PureWhite
            ) {
                Icon(if (reachedLimit) Icons.Filled.WorkspacePremium else Icons.Filled.PersonAdd, null)
                Spacer(Modifier.width(8.dp))
                Text(if (reachedLimit) "ارتقا برای عضو بیشتر" else "افزودن عضو")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Daily Report Preview & Zero-Permission Share
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "گزارش ساده امروز برای خانواده",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnMintContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = dailyReportText,
                            style = MaterialTheme.typography.bodySmall,
                            color = OnMintContainer
                        )
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, dailyReportText)
                                }
                                runCatching { context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش دارویی")) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("اشتراک‌گذاری گزارش امروز")
                        }
                    }
                }
            }

            if (uiState.familyMembers.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.FamilyRestroom,
                        title = "عضوی ثبت نشده است",
                        subtitle = "شماره فرزندان یا مراقب را اضافه کنید تا از حالت ساده سالمند بتوانید تماس سریع بگیرید و گزارش پیامکی بفرستید.",
                        actionLabel = "افزودن عضو خانواده",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(uiState.familyMembers, key = { it.id }) { member ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(member.contact, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FamilyRoles.label(member.role), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteMember(member) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "حذف عضو", tint = MissedRed)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val clean = member.contact.filter { it.isDigit() || it == '+' }
                                        if (clean.isNotEmpty()) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Call, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تماس")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        val clean = member.contact.filter { it.isDigit() || it == '+' }
                                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
                                            putExtra("sms_body", dailyReportText)
                                        }
                                        try {
                                            context.startActivity(smsIntent)
                                        } catch (_: Exception) {
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Sms, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ارسال پیامک")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(FamilyRoles.VIEWER) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("افزودن عضو خانواده") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام عضو خانواده *") },
                        placeholder = { Text("مثلاً علی / مریم") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it },
                        label = { Text("شماره تماس یا ایمیل *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = role == FamilyRoles.VIEWER,
                            onClick = { role = FamilyRoles.VIEWER },
                            label = { Text("ناظر") }
                        )
                        FilterChip(
                            selected = role == FamilyRoles.OWNER,
                            onClick = { role = FamilyRoles.OWNER },
                            label = { Text("مالک") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isNotEmpty() && contact.trim().isNotEmpty()) {
                            onAddMember(name, contact, role)
                            showAddDialog = false
                        }
                    }
                ) { Text("افزودن") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("انصراف") }
            }
        )
    }
}
