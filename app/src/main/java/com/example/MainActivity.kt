package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.alarm.NotificationHelper
import com.example.ui.screens.*
import com.example.ui.theme.DaroYarTheme
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TakenGreen
import com.example.ui.viewmodel.DaroYarViewModel
import com.example.util.PersianCalendar
import com.example.util.toPersianDigits

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val MEDICINES = "medicines"
    const val HEALTH = "health"
    const val HEALTH_HISTORY = "health_history"
    const val SETTINGS = "settings"
    const val SENIOR_MODE = "senior_mode"
    const val ADD_EDIT_MEDICINE = "add_edit_medicine?medId={medId}"
    const val MEDICINE_DETAIL = "medicine_detail/{medId}"
    const val PROFILES = "profiles"
    const val FAMILY = "family"
    const val VIP = "vip"
    const val ABOUT = "about"

    fun addEditMedicine(medId: Long = 0L) = "add_edit_medicine?medId=$medId"
    fun medicineDetail(medId: Long) = "medicine_detail/$medId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.TODAY, "امروز", Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavTab(Routes.MEDICINES, "داروها", Icons.Filled.Medication, Icons.Outlined.Medication),
    BottomNavTab(Routes.HEALTH, "سلامت", Icons.Filled.MonitorHeart, Icons.Outlined.MonitorHeart),
    BottomNavTab(Routes.SETTINGS, "تنظیمات", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    private val viewModel: DaroYarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            DaroYarTheme(
                darkTheme = uiState.settings.darkMode,
                accentTheme = uiState.settings.accentTheme,
                fontScaleMultiplier = uiState.settings.fontScale
            ) {
                DaroYarRootApp(
                    viewModel = viewModel,
                    onExitApp = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_FROM_NOTIFICATION, false) == true) {
            val medId = intent.getLongExtra(NotificationHelper.EXTRA_MEDICINE_ID, -1L)
            val scheduledAt = intent.getLongExtra(NotificationHelper.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
            if (medId > 0) {
                viewModel.handleNotificationLaunch(medId, scheduledAt)
            }
        }
    }
}

@Composable
private fun DaroYarRootApp(
    viewModel: DaroYarViewModel,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Double back press to exit state on root screens
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val rootRoutes = setOf(Routes.TODAY, Routes.MEDICINES, Routes.HEALTH, Routes.SETTINGS, Routes.SENIOR_MODE)

    BackHandler(enabled = currentRoute in rootRoutes) {
        if (currentRoute != Routes.TODAY && currentRoute != Routes.SENIOR_MODE) {
            navController.navigate(Routes.TODAY) {
                popUpTo(Routes.TODAY) { inclusive = false }
                launchSingleTop = true
            }
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressTime <= 2_000L) {
                onExitApp()
            } else {
                lastBackPressTime = now
                Toast.makeText(
                    context,
                    context.getString(R.string.exit_double_back_hint),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // Collect one-shot snackbar events
    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Collect VIP redirect events (when hitting free tier limit)
    LaunchedEffect(Unit) {
        viewModel.navigateToVip.collect {
            navController.navigate(Routes.VIP) { launchSingleTop = true }
        }
    }

    val showBottomBar = currentRoute in setOf(Routes.TODAY, Routes.MEDICINES, Routes.HEALTH, Routes.SETTINGS)

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.TODAY) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp)
                .statusBarsPadding()
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            val destination = when {
                                !uiState.settings.onboardingCompleted -> Routes.ONBOARDING
                                uiState.settings.simpleModeEnabled -> Routes.SENIOR_MODE
                                else -> Routes.TODAY
                            }
                            navController.navigate(destination) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        onFinish = { role, profileName ->
                            viewModel.completeOnboarding(role, profileName)
                            navController.navigate(Routes.TODAY) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.TODAY) {
                    TodayScreen(
                        uiState = uiState,
                        onAddMedicine = {
                            if (viewModel.canAddMedicine()) {
                                navController.navigate(Routes.addEditMedicine(0L))
                            } else {
                                viewModel.emitMessage("در نسخه رایگان حداکثر ۵ دارو قابل ثبت است.")
                                navController.navigate(Routes.VIP)
                            }
                        },
                        onMarkTaken = { dose ->
                            viewModel.markDoseTaken(dose.medicineWithTimes.medicine.id, dose.scheduledAtMillis)
                        },
                        onUndoTaken = { dose ->
                            viewModel.undoDoseTaken(dose.medicineWithTimes.medicine.id, dose.scheduledAtMillis)
                        },
                        onSnooze = { dose -> viewModel.snoozeDose(dose) },
                        onOpenSeniorMode = {
                            viewModel.setSimpleMode(true)
                            navController.navigate(Routes.SENIOR_MODE) { launchSingleTop = true }
                        },
                        onOpenProfiles = { navController.navigate(Routes.PROFILES) },
                        onOpenVip = { navController.navigate(Routes.VIP) },
                        onOpenHistory = { navController.navigate(Routes.HEALTH_HISTORY) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) }
                    )
                }

                composable(Routes.MEDICINES) {
                    MedicinesScreen(
                        uiState = uiState,
                        onAddMedicine = { navController.navigate(Routes.addEditMedicine(0L)) },
                        onOpenDetail = { id -> navController.navigate(Routes.medicineDetail(id)) },
                        onEditMedicine = { id -> navController.navigate(Routes.addEditMedicine(id)) },
                        onToggleActive = { viewModel.toggleMedicineActive(it) },
                        onDeleteMedicine = { viewModel.deleteMedicine(it) },
                        onOpenVip = { navController.navigate(Routes.VIP) }
                    )
                }

                composable(Routes.HEALTH) {
                    HealthScreen(
                        uiState = uiState,
                        initialTab = 0,
                        onAddHealthRecord = { type, v1, v2, note -> viewModel.addHealthRecord(type, v1, v2, note) },
                        onDeleteHealthRecord = { viewModel.deleteHealthRecord(it) },
                        onManualLogIntake = { medId, schedAt -> viewModel.markDoseTaken(medId, schedAt, manual = true) },
                        onOpenVip = { navController.navigate(Routes.VIP) }
                    )
                }

                composable(Routes.HEALTH_HISTORY) {
                    HealthScreen(
                        uiState = uiState,
                        initialTab = 1,
                        onAddHealthRecord = { type, v1, v2, note -> viewModel.addHealthRecord(type, v1, v2, note) },
                        onDeleteHealthRecord = { viewModel.deleteHealthRecord(it) },
                        onManualLogIntake = { medId, schedAt -> viewModel.markDoseTaken(medId, schedAt, manual = true) },
                        onOpenVip = { navController.navigate(Routes.VIP) }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        uiState = uiState,
                        onToggleSeniorMode = {
                            viewModel.setSimpleMode(true)
                            navController.navigate(Routes.SENIOR_MODE) { launchSingleTop = true }
                        },
                        onSetSound = viewModel::setSoundEnabled,
                        onSetVibration = viewModel::setVibrationEnabled,
                        onSetAlarmToneMode = viewModel::setAlarmToneMode,
                        onSetSnoozeMinutes = viewModel::setSnoozeMinutes,
                        onSetQuietHours = viewModel::setQuietHours,
                        onToggleDarkMode = viewModel::setDarkMode,
                        onSetFontScale = viewModel::setFontScale,
                        onSetAccentTheme = viewModel::setAccentTheme,
                        onRescheduleAll = viewModel::rescheduleAllAlarms,
                        onOpenProfiles = { navController.navigate(Routes.PROFILES) },
                        onOpenFamily = { navController.navigate(Routes.FAMILY) },
                        onOpenVip = { navController.navigate(Routes.VIP) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onExportBackup = viewModel::exportBackup,
                        onExportLogsCsv = viewModel::exportLogsCsv,
                        onImportBackup = viewModel::importBackup,
                        onMessage = viewModel::emitMessage
                    )
                }

                composable(Routes.SENIOR_MODE) {
                    SeniorModeScreen(
                        uiState = uiState,
                        onMarkTaken = { dose ->
                            viewModel.markDoseTaken(dose.medicineWithTimes.medicine.id, dose.scheduledAtMillis)
                        },
                        onExitSeniorMode = {
                            viewModel.setSimpleMode(false)
                            navController.navigate(Routes.TODAY) {
                                popUpTo(Routes.SENIOR_MODE) { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = Routes.ADD_EDIT_MEDICINE,
                    arguments = listOf(navArgument("medId") { type = NavType.LongType; defaultValue = 0L })
                ) { entry ->
                    val medId = entry.arguments?.getLong("medId") ?: 0L
                    val existing = uiState.medicines.firstOrNull { it.medicine.id == medId }
                    AddEditMedicineScreen(
                        existingMedicine = existing,
                        isVip = uiState.isVip,
                        onBack = { navController.popBackStack() },
                        onOpenVip = { navController.navigate(Routes.VIP) },
                        onSave = { entity, times ->
                            viewModel.saveMedicineEntity(
                                medicine = entity,
                                times = times,
                                onSaved = { navController.popBackStack() }
                            )
                        }
                    )
                }

                composable(
                    route = Routes.MEDICINE_DETAIL,
                    arguments = listOf(navArgument("medId") { type = NavType.LongType })
                ) { entry ->
                    val medId = entry.arguments?.getLong("medId") ?: 0L
                    val med = uiState.medicines.firstOrNull { it.medicine.id == medId }
                    val logsFlow = remember(medId) { viewModel.observeMedicineLogs(medId) }
                    val revisionsFlow = remember(medId) { viewModel.observeMedicineRevisions(medId) }
                    val logs by logsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    val revisions by revisionsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    MedicineDetailScreen(
                        medWithTimes = med,
                        logs = logs,
                        revisions = revisions,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.addEditMedicine(medId)) },
                        onToggleActive = { med?.let { viewModel.toggleMedicineActive(it) } },
                        onDelete = {
                            med?.let { viewModel.deleteMedicine(it) }
                            navController.popBackStack()
                        },
                        onUpdateStock = { newStock -> viewModel.updateMedicineStock(medId, newStock) },
                        onCorrectStatus = { schedAt, newStatus, reason ->
                            viewModel.updateDoseStatus(medId, schedAt, newStatus, reason)
                        }
                    )
                }

                composable(Routes.PROFILES) {
                    ProfilesScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onSelectProfile = viewModel::selectProfile,
                        onSaveProfile = viewModel::saveProfile,
                        onDeleteProfile = viewModel::deleteProfile,
                        onOpenVip = { navController.navigate(Routes.VIP) }
                    )
                }

                composable(Routes.FAMILY) {
                    FamilyScreen(
                        uiState = uiState,
                        dailyReportText = viewModel.buildFamilyDailyReportText(),
                        onBack = { navController.popBackStack() },
                        onAddMember = viewModel::addFamilyMember,
                        onDeleteMember = viewModel::deleteFamilyMember,
                        onOpenVip = { navController.navigate(Routes.VIP) }
                    )
                }

                composable(Routes.VIP) {
                    val price by viewModel.vipPrice.collectAsStateWithLifecycle()
                    LaunchedEffect(Unit) { viewModel.loadVipPrice() }
                    VipScreen(
                        price = price,
                        isVip = uiState.isVip,
                        onBack = { navController.popBackStack() },
                        onPurchase = viewModel::purchaseVip,
                        onRestore = viewModel::restoreVip
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                        onMessage = viewModel::emitMessage
                    )
                }
            }
        }
    }

    // Direct confirmation dialog when user taps a medication reminder notification
    val notifDose = uiState.pendingNotificationDose
    if (notifDose != null) {
        val (medId, schedAt) = notifDose
        val med = uiState.medicines.firstOrNull { it.medicine.id == medId }?.medicine
        AlertDialog(
            onDismissRequest = { viewModel.clearPendingNotificationDose() },
            title = { Text("وقت مصرف دارو", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (med != null) {
                        "وقت داروی «${med.name}» (${med.doseAmount.toPersianDigits()} ${med.doseUnit}) ساعت ${PersianCalendar.formatTimeFromMillis(schedAt)} است. آیا دارو را مصرف کردید؟"
                    } else {
                        "آیا داروی خود را مصرف کردید؟"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markDoseTaken(medId, schedAt)
                        viewModel.clearPendingNotificationDose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TakenGreen)
                ) {
                    Text("خوردم ✓", color = PureWhite, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearPendingNotificationDose() }) {
                    Text("بستن")
                }
            }
        )
    }
}
