package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.components.MedicineFormBadge
import com.example.ui.components.SeniorHoldToExitButton
import com.example.ui.theme.*
import com.example.ui.viewmodel.DaroYarUiState
import com.example.ui.viewmodel.ScheduledDoseItem
import com.example.util.PersianCalendar
import com.example.util.toPersianDigits
import kotlinx.coroutines.delay

/**
 * High-contrast, extra-large, distraction-free Senior Mode.
 * Minimum 22sp primary copy, >=56dp green buttons, zero ads, hold-to-exit confirmation.
 */
@Composable
fun SeniorModeScreen(
    uiState: DaroYarUiState,
    onMarkTaken: (ScheduledDoseItem) -> Unit,
    onExitSeniorMode: () -> Unit
) {
    val context = LocalContext.current
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showExitConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val emergencyContact = uiState.familyMembers.firstOrNull { it.contact.any { ch -> ch.isDigit() } }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Giant High-Contrast Persian Clock Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(EmeraldPrimary)
                    .padding(vertical = 20.dp, horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = PersianCalendar.formatTimeFromMillis(currentTimeMillis),
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = PersianCalendar.formatFullDateWithWeekday(currentTimeMillis),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = MintContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "داروهای امروز",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (uiState.todayDoses.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Filled.Medication,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "امروز دارویی ثبت نشده است",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                    items(
                        uiState.todayDoses,
                        key = { "${it.medicineWithTimes.medicine.id}_${it.hour}_${it.minute}" }
                    ) { dose ->
                        SeniorDoseCard(
                            dose = dose,
                            onMarkTaken = { onMarkTaken(dose) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Emergency family dial button (zero-permission ACTION_DIAL)
            Button(
                onClick = {
                    val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                        if (emergencyContact != null) {
                            data = Uri.parse("tel:${emergencyContact.contact.filter { it.isDigit() || it == '+' }}")
                        }
                    }
                    try {
                        context.startActivity(dialIntent)
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .testTag("senior_emergency_call_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MissedRed,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.Call, contentDescription = "تماس اضطراری", modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (emergencyContact != null) {
                        "تماس اضطراری با ${emergencyContact.name}"
                    } else {
                        "تماس اضطراری با خانواده"
                    },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            SeniorHoldToExitButton(
                onConfirmedExitRequest = { showExitConfirm = true }
            )
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("خروج از حالت ساده سالمند", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = { Text("آیا می‌خواهید به حالت کامل برنامه بازگردید؟", fontSize = 18.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitSeniorMode()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("بله، خارج شو", fontSize = 16.sp)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showExitConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("ماندن", fontSize = 16.sp)
                }
            }
        )
    }
}

@Composable
private fun SeniorDoseCard(
    dose: ScheduledDoseItem,
    onMarkTaken: () -> Unit
) {
    val med = dose.medicineWithTimes.medicine
    val isTaken = dose.status == "TAKEN"

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isTaken) TakenGreenContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, if (isTaken) TakenGreen else MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!med.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = med.photoUri,
                        contentDescription = med.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                } else {
                    MedicineFormBadge(
                        form = med.form,
                        size = 64.dp,
                        containerColor = if (isTaken) PureWhite else MaterialTheme.colorScheme.primaryContainer,
                        iconTint = if (isTaken) TakenGreen else MaterialTheme.colorScheme.primary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = med.name,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isTaken) OnTakenGreenContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${med.doseAmount.toPersianDigits()} ${med.doseUnit}",
                        fontSize = 22.sp,
                        color = if (isTaken) OnTakenGreenContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "ساعت ${PersianCalendar.formatTime(dose.hour, dose.minute)}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (isTaken) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TakenGreen, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "این دارو خورده شد",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnTakenGreenContainer
                    )
                }
            } else {
                Button(
                    onClick = onMarkTaken,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .testTag("senior_take_button_${med.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TakenGreen,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "خوردم",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
