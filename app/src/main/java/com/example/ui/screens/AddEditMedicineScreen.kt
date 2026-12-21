package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.data.local.*
import com.example.domain.ScheduleCalculator
import com.example.ui.components.PersianTimePickerDialog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.OnAmberContainer
import com.example.util.PersianCalendar
import com.example.util.toEnglishDigits
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMedicineScreen(
    existingMedicine: MedicineWithTimes?,
    isVip: Boolean,
    onBack: () -> Unit,
    onOpenVip: () -> Unit,
    onSave: (medicine: MedicineEntity, times: List<Pair<Int, Int>>) -> Unit
) {
    val existing = existingMedicine?.medicine

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var brandName by remember(existing) { mutableStateOf(existing?.brandName ?: "") }
    var activeIngredient by remember(existing) { mutableStateOf(existing?.activeIngredient ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category ?: MedicineCategories.GENERAL) }
    var route by remember(existing) { mutableStateOf(existing?.routeOfAdministration ?: AdministrationRoutes.ORAL) }
    var form by remember(existing) { mutableStateOf(existing?.form ?: MedicineForms.TABLET) }
    var doseAmount by remember(existing) { mutableStateOf(existing?.doseAmount ?: "1") }
    var doseUnit by remember(existing) { mutableStateOf(existing?.doseUnit ?: MedicineForms.defaultUnit(MedicineForms.TABLET)) }
    var mealRelation by remember(existing) { mutableStateOf(existing?.mealRelation ?: MealRelations.ANY) }

    // Scheduling state (supports all 9 flexible types)
    var scheduleType by remember(existing) { mutableStateOf(existing?.scheduleType ?: ScheduleTypes.DAILY_FIXED) }
    var intervalHoursText by remember(existing) { mutableStateOf((existing?.intervalHours ?: 8).toString()) }
    var intervalDaysText by remember(existing) { mutableStateOf((existing?.intervalDays ?: 2).toString()) }
    var weeklyDaysMask by remember(existing) { mutableIntStateOf(existing?.weeklyDaysMask ?: ScheduleCalculator.ALL_WEEKDAYS_MASK) }
    var monthlyDaysText by remember(existing) { mutableStateOf(existing?.monthlyDays ?: "1,15") }
    var specificDatesText by remember(existing) { mutableStateOf(existing?.specificDates ?: ScheduleCalculator.formatJalaliKey(System.currentTimeMillis())) }
    var cycleOnText by remember(existing) { mutableStateOf((existing?.cycleOnDays ?: 21).toString()) }
    var cycleOffText by remember(existing) { mutableStateOf((existing?.cycleOffDays ?: 7).toString()) }

    var durationType by remember(existing) { mutableStateOf(existing?.durationType ?: DurationTypes.UNLIMITED) }
    var durationDaysText by remember(existing) { mutableStateOf(existing?.durationDays?.toString() ?: "10") }

    // Stock tracking
    var stockText by remember(existing) { mutableStateOf(existing?.stockQuantity?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
    var lowStockText by remember(existing) { mutableStateOf(existing?.lowStockThreshold?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "5") }

    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var photoUri by remember(existing) { mutableStateOf(existing?.photoUri) }
    var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }
    var times by remember(existingMedicine) {
        mutableStateOf(
            existingMedicine?.times?.map { it.hour to it.minute }?.sortedWith(compareBy({ it.first }, { it.second }))
                ?: listOf(8 to 0)
        )
    }

    var showTimePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showAdvancedInfo by remember { mutableStateOf(brandName.isNotBlank() || activeIngredient.isNotBlank() || stockText.isNotBlank()) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.filesDir, "med_photo_${System.currentTimeMillis()}.img")
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        file.outputStream().use { input.copyTo(it) }
                    }
                    Uri.fromFile(file).toString()
                }.getOrNull()
            }
            if (saved != null) photoUri = saved else validationError = "ذخیره تصویر انجام نشد."
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existing == null) "افزودن داروی جدید" else "ویرایش کامل دارو",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "بازگشت")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Medicine Name
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; validationError = null },
                label = { Text("نام دارو *") },
                placeholder = { Text("مثلاً لوزارتان، متفورمین، ویتامین D") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("medicine_name_input")
            )

            // Category
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("دسته‌بندی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MedicineCategories.all.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            // Form
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("شکل دارو", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MedicineForms.all.forEach { f ->
                        FilterChip(
                            selected = form == f,
                            onClick = { form = f; doseUnit = MedicineForms.defaultUnit(f) },
                            label = { Text(f) }
                        )
                    }
                }
            }

            // Dose amount + unit
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = doseAmount,
                    onValueChange = { doseAmount = it },
                    label = { Text("مقدار دوز") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = doseUnit,
                    onValueChange = { doseUnit = it },
                    label = { Text("واحد") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            // Flexible Scheduling Section (all 9 modes)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("نوع زمان‌بندی انعطاف‌پذیر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScheduleTypes.all.forEach { st ->
                            FilterChip(
                                selected = scheduleType == st,
                                onClick = { scheduleType = st },
                                label = { Text(ScheduleTypes.label(st), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    when (scheduleType) {
                        ScheduleTypes.EVERY_N_HOURS -> {
                            OutlinedTextField(
                                value = intervalHoursText,
                                onValueChange = { intervalHoursText = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                                label = { Text("فاصله به ساعت (مثلاً ۶، ۸، ۱۲)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ScheduleTypes.EVERY_N_DAYS -> {
                            OutlinedTextField(
                                value = intervalDaysText,
                                onValueChange = { intervalDaysText = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                                label = { Text("هر چند روز یک‌بار؟ (مثلاً ۳)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ScheduleTypes.WEEKLY -> {
                            Text("روزهای هفته را انتخاب کنید:", style = MaterialTheme.typography.bodySmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                (0..6).forEach { idx ->
                                    val selected = ScheduleCalculator.isDayBitSelected(weeklyDaysMask, idx)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { weeklyDaysMask = ScheduleCalculator.toggleDayBit(weeklyDaysMask, idx) },
                                        label = { Text(PersianCalendar.WEEKDAY_SHORT[idx]) }
                                    )
                                }
                            }
                        }
                        ScheduleTypes.MONTHLY -> {
                            OutlinedTextField(
                                value = monthlyDaysText,
                                onValueChange = { monthlyDaysText = it },
                                label = { Text("روزهای ماه شمسی (با کاما جدا کنید)") },
                                placeholder = { Text("مثلاً 1,15,28") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ScheduleTypes.SPECIFIC_DATES -> {
                            OutlinedTextField(
                                value = specificDatesText,
                                onValueChange = { specificDatesText = it },
                                label = { Text("تاریخ‌های شمسی (قالب YYYY-MM-DD با کاما)") },
                                placeholder = { Text("1405-10-05,1405-10-12") },
                                singleLine = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ScheduleTypes.CYCLIC -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = cycleOnText,
                                    onValueChange = { cycleOnText = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                                    label = { Text("روزهای مصرف") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cycleOffText,
                                    onValueChange = { cycleOffText = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                                    label = { Text("روزهای استراحت") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (scheduleType == ScheduleTypes.EVERY_N_HOURS) "ساعت اولین نوبت" else "ساعت‌های مصرف",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "می‌توانید چند ساعت دقیق اضافه کنید",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier.testTag("add_time_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("افزودن ساعت")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        times.forEach { (h, m) ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    if (times.size > 1) times = times.filterNot { it.first == h && it.second == m }
                                },
                                label = { Text(PersianCalendar.formatTime(h, m), fontWeight = FontWeight.Bold) },
                                leadingIcon = { Icon(Icons.Filled.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                trailingIcon = if (times.size > 1) {
                                    { Icon(Icons.Filled.Close, contentDescription = "حذف ساعت", modifier = Modifier.size(16.dp)) }
                                } else null
                            )
                        }
                    }
                }
            }

            // Meal Relation
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("زمان مصرف نسبت به غذا", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealRelations.all.forEach { mr ->
                        FilterChip(selected = mealRelation == mr, onClick = { mealRelation = mr }, label = { Text(mr) })
                    }
                }
            }

            // Duration
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("مدت دوره درمان", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = durationType == DurationTypes.UNLIMITED,
                        onClick = { durationType = DurationTypes.UNLIMITED },
                        label = { Text("نامحدود / دائمی") }
                    )
                    FilterChip(
                        selected = durationType == DurationTypes.DAYS,
                        onClick = { durationType = DurationTypes.DAYS },
                        label = { Text("تعداد روز مشخص") }
                    )
                }
                if (durationType == DurationTypes.DAYS) {
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { durationDaysText = it.filter { ch -> ch.isDigit() || ch in '۰'..'۹' } },
                        label = { Text("تعداد روز (مثلاً ۱۰ روز)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Expandable Extended Details (Brand, Ingredient, Route, Stock)
            Surface(
                onClick = { showAdvancedInfo = !showAdvancedInfo },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "اطلاعات تکمیلی و موجودی دارو",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            if (showAdvancedInfo) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null
                        )
                    }
                    if (showAdvancedInfo) {
                        OutlinedTextField(
                            value = brandName,
                            onValueChange = { brandName = it },
                            label = { Text("نام تجاری (اختیاری)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = activeIngredient,
                            onValueChange = { activeIngredient = it },
                            label = { Text("نام ماده مؤثره (در صورت اطلاع)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("روش مصرف", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AdministrationRoutes.all.forEach { r ->
                                    FilterChip(selected = route == r, onClick = { route = r }, label = { Text(r) })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = stockText,
                                onValueChange = { stockText = it },
                                label = { Text("موجودی فعلی") },
                                placeholder = { Text("مثلاً ۳۰") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lowStockText,
                                onValueChange = { lowStockText = it },
                                label = { Text("هشدار کمبود در") },
                                placeholder = { Text("مثلاً ۵") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Optional photo (VIP gated, zero-permission Photo Picker)
            Surface(
                onClick = {
                    if (isVip) photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    else onOpenVip()
                },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUri,
                            contentDescription = "عکس جعبه دارو",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تصویر دارو (اختیاری)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (isVip) "برای تشخیص راحت‌تر توسط سالمند لمس کنید" else "ویژگی نسخه ویژه (VIP)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isVip) {
                        Surface(shape = RoundedCornerShape(50.dp), color = AmberContainer) {
                            Text(
                                "ویژه",
                                color = OnAmberContainer,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("توضیحات مصرف (اختیاری)") },
                placeholder = { Text("مثلاً با یک لیوان آب کامل میل شود") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("یادآور فعال باشد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("در صورت خاموش کردن، دارو موقتاً متوقف می‌شود", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = isActive, onCheckedChange = { isActive = it })
            }

            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        validationError = "لطفاً نام دارو را وارد کنید."
                        return@Button
                    }
                    if (times.isEmpty()) {
                        validationError = "حداقل یک ساعت مصرف انتخاب کنید."
                        return@Button
                    }
                    if (scheduleType == ScheduleTypes.WEEKLY && weeklyDaysMask == 0) {
                        validationError = "حداقل یک روز هفته را انتخاب کنید."
                        return@Button
                    }
                    if (scheduleType == ScheduleTypes.MONTHLY && ScheduleCalculator.parseIntList(monthlyDaysText).isEmpty()) {
                        validationError = "روزهای ماه را درست وارد کنید (مثلاً ۱،۱۵)."
                        return@Button
                    }
                    if (scheduleType == ScheduleTypes.SPECIFIC_DATES && ScheduleCalculator.parseDateList(specificDatesText).isEmpty()) {
                        validationError = "تاریخ‌ها را به شکل ۱۴۰۵-۱۰-۰۵ وارد کنید."
                        return@Button
                    }
                    val days = if (durationType == DurationTypes.DAYS) {
                        durationDaysText.toEnglishDigits().toIntOrNull()?.coerceAtLeast(1)
                    } else null

                    val entity = MedicineEntity(
                        id = existing?.id ?: 0L,
                        profileId = existing?.profileId ?: 0L,
                        name = name.trim(),
                        brandName = brandName.trim(),
                        activeIngredient = activeIngredient.trim(),
                        category = category,
                        routeOfAdministration = route,
                        form = form,
                        doseAmount = doseAmount.toEnglishDigits(),
                        doseUnit = doseUnit,
                        mealRelation = mealRelation,
                        durationType = durationType,
                        durationDays = days,
                        startDate = existing?.startDate ?: PersianCalendar.startOfDayMillis(),
                        stockQuantity = stockText.toEnglishDigits().toDoubleOrNull()?.coerceAtLeast(0.0),
                        lowStockThreshold = lowStockText.toEnglishDigits().toDoubleOrNull()?.coerceAtLeast(0.0),
                        scheduleType = scheduleType,
                        intervalHours = intervalHoursText.toEnglishDigits().toIntOrNull()?.coerceIn(1, 72) ?: 8,
                        intervalDays = intervalDaysText.toEnglishDigits().toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        weeklyDaysMask = if (weeklyDaysMask == 0) ScheduleCalculator.ALL_WEEKDAYS_MASK else weeklyDaysMask,
                        monthlyDays = ScheduleCalculator.parseIntList(monthlyDaysText).joinToString(","),
                        specificDates = ScheduleCalculator.parseDateList(specificDatesText).sorted().joinToString(","),
                        cycleOnDays = cycleOnText.toEnglishDigits().toIntOrNull()?.coerceAtLeast(1) ?: 21,
                        cycleOffDays = cycleOffText.toEnglishDigits().toIntOrNull()?.coerceAtLeast(0) ?: 7,
                        note = note.trim(),
                        photoUri = photoUri,
                        isActive = isActive,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                    onSave(entity, times)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("save_medicine_button"),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (existing == null) "ذخیره دارو و تنظیم یادآور" else "ذخیره تغییرات",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showTimePicker) {
        PersianTimePickerDialog(
            initialHour = 8,
            initialMinute = 0,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                times = (times + (h to m)).distinct().sortedWith(compareBy({ it.first }, { it.second }))
                showTimePicker = false
            }
        )
    }
}
