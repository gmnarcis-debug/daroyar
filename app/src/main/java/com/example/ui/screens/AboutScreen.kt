package com.example.ui.screens

import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.DaroYarApp
import com.example.R
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.theme.*
import com.example.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as? DaroYarApp
    // Support address kept out of visible UI copy as requested
    val hiddenSupportAddress = rememberHiddenSupportAddress()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("درباره ما", fontWeight = FontWeight.Bold) },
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Identity Hero
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_app_logo_art),
                        contentDescription = "لوگوی دارویار",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "دارویار",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "نسخه ${"1.0".toPersianDigits()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "دارویار همراه مهربان و مطمئن شما و عزیزانتان برای مدیریت روزانه داروهاست. با این برنامه دیگر نگران فراموشی نوبت مصرف قرص‌ها، شربت‌ها و مراقبت‌های درمانی سالمندان عزیزتان نخواهید بود.\n\nما دارویار را با هدف ایجاد آرامش خاطر برای خانواده‌ها و تجربه‌ای بسیار ساده و خوانا برای سالمندان گرامی طراحی کرده‌ایم؛ تمام امکانات اصلی با تقویم هجری شمسی، اعداد فارسی و بدون نیاز به اینترنت در دسترس شما هستند.",
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Justify
                    )
                }
            }

            // Team & Developer Info (email strictly hidden from visible text)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InfoRow(
                        icon = Icons.Filled.Code,
                        label = "توسعه‌دهنده",
                        value = "تیم نرم افزاری ردلاین سافت البرز"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    InfoRow(
                        icon = Icons.Filled.ManageAccounts,
                        label = "مدیریت",
                        value = "مهندس مهدی رضایی"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    InfoRow(
                        icon = Icons.Filled.SupportAgent,
                        label = "پشتیبانی",
                        value = "ارتباط مستقیم از طریق دکمه پشتیبانی زیر"
                    )
                }
            }

            // Action Buttons: Rate & Support (email hidden)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val opened = app?.billingManager?.openStoreRatingPage(context) ?: false
                        if (!opened) {
                            onMessage("صفحه ثبت نظر در کافه بازار یافت نشد.")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("rate_app_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronAmber),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Star, contentDescription = "ثبت نظر", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ثبت نظر", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$hiddenSupportAddress")
                            putExtra(Intent.EXTRA_SUBJECT, "پشتیبانی برنامه دارویار")
                        }
                        try {
                            context.startActivity(Intent.createChooser(emailIntent, "ارسال پیام به پشتیبانی"))
                        } catch (_: Exception) {
                            onMessage("برنامه ایمیل روی گوشی یافت نشد.")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("contact_support_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Email, contentDescription = "تماس با پشتیبانی", modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("پشتیبانی", fontWeight = FontWeight.Bold)
                }
            }

            KisehPromoCard(onMessage = onMessage)

            // Privacy Policy Summary
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("حریم خصوصی شما اولویت ماست", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = OnMintContainer)
                    }
                    Text(
                        text = "اطلاعات دارویی و سلامت بسیار حساس است. تمام داده‌های شما به‌صورت پیش‌فرض فقط روی حافظه گوشی خودتان نگهداری می‌شود و بدون اجازه شما به هیچ سرور خارجی ارسال نمی‌گردد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnMintContainer
                    )
                }
            }

            MedicalDisclaimerCard()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KisehPromoCard(onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val openKiseh = {
        val store = Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=red.line.kiseh"))
            .setPackage("com.farsitel.bazaar")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://cafebazaar.ir/app/red.line.kiseh"))
        runCatching { context.startActivity(store) }
            .recoverCatching { context.startActivity(web) }
            .onFailure { onMessage("امکان باز کردن صفحه برنامه وجود ندارد.") }
        Unit
    }

    Surface(
        onClick = openKiseh,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, SaffronAmber.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth().testTag("kiseh_promo_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "برنامه دیگر ما",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.promo_kiseh),
                    contentDescription = "آیکن برنامه کیسه",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(PureWhite)
                        .padding(4.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("کیسه", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "دستیار هوشمند مالی خانواده",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                "دخل و خرج را فقط با حرف زدن ثبت کنید! کافی است بگویید «۵۰ هزار تومان کرایه تاکسی دادم».",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "• درک گفتار فارسی، کاملاً آفلاین\n• تعیین بودجه ماهانه و هشدار عبور از سقف\n• نمودار هزینه‌ها و گزارش PDF\n• اسکن فاکتور و رسید (نسخه پرو)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = openKiseh,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("نصب رایگان از کافه بازار", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun rememberHiddenSupportAddress(): String {
    val encoded = "Z21uYXJjaXNAZ21haWwuY29t"
    return String(android.util.Base64.decode(encoded, android.util.Base64.DEFAULT), Charsets.UTF_8)
}
