package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import ir.cafebazaar.poolakey.Payment
import ir.cafebazaar.poolakey.config.PaymentConfiguration
import ir.cafebazaar.poolakey.config.SecurityCheck
import ir.cafebazaar.poolakey.entity.PurchaseInfo
import ir.cafebazaar.poolakey.entity.PurchaseState
import ir.cafebazaar.poolakey.request.PurchaseRequest
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout

/** One-time (non-consumable) purchase through Cafe Bazaar. */
object BillingConstants {
    const val VIP_PRODUCT_ID = "red.line.daro_pro"
    const val RSA_PUBLIC_KEY = "MIHNMA0GCSqGSIb3DQEBAQUAA4G7ADCBtwKBrwCVQMr995hRWF/3N+zLMEzovXwfvLhAbcCrXuigJYIfdMZrGLKQSJ6wIRViLoy9SwI9Rp5qElXJwf5yixN9zU/TBtISfTYUlZnq2yUfiDXNn4KD77Zh5S2sp8F3fN8ybIiotMxOcyCcogXdfToK0qUWmWtTxslLDMtqpvYdcLcC5ZsiCS/MGi6+hvYx+y9RvGRIxciY/tX7Vy0qRCknHzpSStpoXccbzLRVpgU4da8CAwEAAQ=="
    const val BAZAAR_PACKAGE_NAME = "com.farsitel.bazaar"
    const val BAZAAR_APP_URL = "bazaar://details?id=red.line.daro"
    const val BAZAAR_WEB_URL = "https://cafebazaar.ir/app/red.line.daro"
    /** Shown only until the real price is received from Bazaar. */
    const val PRICE_DISPLAY = "70٫۰۰۰ تومان"
}

sealed interface BillingResult {
    data class Success(val purchaseToken: String) : BillingResult
    data object Cancelled : BillingResult
    data object StoreNotInstalled : BillingResult
    data object NotOwned : BillingResult
    data object Refunded : BillingResult
    data class Error(val message: String) : BillingResult
}

interface BillingManager {
    fun isStoreInstalled(): Boolean
    suspend fun purchaseVipLifetime(activity: Activity?): BillingResult
    suspend fun restorePurchases(): BillingResult
    suspend fun getPriceText(): String?
    fun openStoreRatingPage(context: Context): Boolean
}

/** Cafe Bazaar integration using the official Poolakey SDK. All calls must run on the main thread. */
class CafeBazaarBillingManager(private val context: Context) : BillingManager {

    private val config = PaymentConfiguration(
        localSecurityCheck = SecurityCheck.Enable(rsaPublicKey = BillingConstants.RSA_PUBLIC_KEY)
    )

    override fun isStoreInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    BillingConstants.BAZAAR_PACKAGE_NAME,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(BillingConstants.BAZAAR_PACKAGE_NAME, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Opens a short-lived connection, runs [block], and always disconnects. */
    private suspend fun <T> withPayment(block: suspend (Payment) -> T): T {
        val payment = Payment(context, config)
        val connected = CompletableDeferred<Unit>()
        val connection = payment.connect {
            connectionSucceed { connected.complete(Unit) }
            connectionFailed { connected.completeExceptionally(it) }
            disconnected { connected.completeExceptionally(IllegalStateException("disconnected")) }
        }
        try {
            withTimeout(15_000L) { connected.await() }
            return block(payment)
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private suspend fun queryPurchases(payment: Payment): List<PurchaseInfo> =
        withTimeout(15_000L) {
            suspendCancellableCoroutine<Result<List<PurchaseInfo>>> { cont ->
                payment.getPurchasedProducts {
                    querySucceed { list -> if (cont.isActive) cont.resume(Result.success(list)) }
                    queryFailed { e -> if (cont.isActive) cont.resume(Result.failure(e)) }
                }
            }
        }.getOrThrow().filter { it.productId == BillingConstants.VIP_PRODUCT_ID }

    private suspend fun launchPurchase(payment: Payment, activity: ComponentActivity): BillingResult =
        suspendCancellableCoroutine { cont ->
            fun done(result: BillingResult) { if (cont.isActive) cont.resume(result) }
            payment.purchaseProduct(
                registry = activity.activityResultRegistry,
                request = PurchaseRequest(productId = BillingConstants.VIP_PRODUCT_ID)
            ) {
                purchaseSucceed { done(BillingResult.Success(it.purchaseToken)) }
                purchaseCanceled { done(BillingResult.Cancelled) }
                purchaseFailed { done(BillingResult.Error("خرید انجام نشد. دوباره تلاش کنید.")) }
                failedToBeginFlow { done(BillingResult.Error("شروع خرید ممکن نشد. کافه بازار را به‌روزرسانی کنید و وارد حساب خود شوید.")) }
            }
        }

    private suspend fun safely(block: suspend () -> BillingResult): BillingResult {
        if (!isStoreInstalled()) return BillingResult.StoreNotInstalled
        return try {
            block()
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            BillingResult.Error("پاسخی از کافه بازار دریافت نشد.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BillingResult.Error("اتصال به کافه بازار برقرار نشد. ورود به حساب بازار و اینترنت را بررسی کنید.")
        }
    }

    override suspend fun purchaseVipLifetime(activity: Activity?): BillingResult = safely {
        val host = activity as? ComponentActivity
            ?: return@safely BillingResult.Error("امکان شروع خرید وجود ندارد.")
        withPayment { payment ->
            // A non-consumable cannot be bought twice: restore it instead.
            val owned = runCatching { queryPurchases(payment) }.getOrDefault(emptyList())
                .firstOrNull { it.purchaseState == PurchaseState.PURCHASED }
            if (owned != null) BillingResult.Success(owned.purchaseToken)
            else launchPurchase(payment, host)
        }
    }

    override suspend fun restorePurchases(): BillingResult = safely {
        withPayment { payment ->
            val list = queryPurchases(payment)
            val owned = list.firstOrNull { it.purchaseState == PurchaseState.PURCHASED }
            when {
                owned != null -> BillingResult.Success(owned.purchaseToken)
                list.any { it.purchaseState == PurchaseState.REFUNDED } -> BillingResult.Refunded
                else -> BillingResult.NotOwned
            }
        }
    }

    override suspend fun getPriceText(): String? {
        if (!isStoreInstalled()) return null
        return try {
            withPayment { payment ->
                withTimeout(15_000L) {
                    suspendCancellableCoroutine<String?> { cont ->
                        payment.getInAppSkuDetails(listOf(BillingConstants.VIP_PRODUCT_ID)) {
                            getSkuDetailsSucceed { if (cont.isActive) cont.resume(it.firstOrNull()?.price) }
                            getSkuDetailsFailed { if (cont.isActive) cont.resume(null) }
                        }
                    }
                }
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun openStoreRatingPage(context: Context): Boolean {
        val bazaarIntent = Intent(Intent.ACTION_EDIT, Uri.parse(BillingConstants.BAZAAR_APP_URL)).apply {
            setPackage(BillingConstants.BAZAAR_PACKAGE_NAME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(BillingConstants.BAZAAR_WEB_URL)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(bazaarIntent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(webIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
