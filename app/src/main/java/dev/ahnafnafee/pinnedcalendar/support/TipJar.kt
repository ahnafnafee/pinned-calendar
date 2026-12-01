package dev.ahnafnafee.pinnedcalendar.support

import android.app.Activity
import android.content.Context
import android.os.Build
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val KOFI_URL = "https://ko-fi.com/ahnafnafee"
const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/ahnafnafee"

/** Consumable Play products, smallest first; each can be bought any number of times. */
internal val TIP_PRODUCT_IDS = listOf("tip_small", "tip_medium", "tip_large")

/** One tip the user can buy, with the price Play shows in their currency. */
data class Tip(val productId: String, val price: String, internal val details: ProductDetails)

data class TipJarState(
    val tips: List<Tip> = emptyList(),
    val loading: Boolean = true,
    val thanked: Boolean = false,
)

/**
 * Tips through Google Play Billing. Play distribution must take tips this way rather than
 * through an outside payment page, so [installedFromPlay] hides the Ko-fi and Sponsors links
 * in a Play install. Tips are consumed right away so the same tip can be given again.
 */
class TipJar(private val activity: Activity, private val scope: CoroutineScope) : PurchasesUpdatedListener {

    private val _state = MutableStateFlow(TipJarState())
    val state: StateFlow<TipJarState> = _state

    private val client = BillingClient.newBuilder(activity)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode != BillingResponseCode.OK) {
                    _state.update { it.copy(loading = false) }
                    return
                }
                scope.launch {
                    loadTips()
                    // A tip paid while the app was closed, or one that finished after a pending payment.
                    consume(client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()).purchasesList)
                }
            }

            override fun onBillingServiceDisconnected() = Unit // auto reconnection retries on the next call
        })
    }

    fun stop() = client.endConnection()

    fun give(tip: Tip) {
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(tip.details).build()),
            )
            .build()
        client.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        if (result.responseCode == BillingResponseCode.OK && purchases != null) scope.launch { consume(purchases) }
    }

    private suspend fun loadTips() {
        val products = TIP_PRODUCT_IDS.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(ProductType.INAPP).build()
        }
        val result = client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(products).build())
        val tips = result.productDetailsList.orEmpty()
            .mapNotNull { d -> d.oneTimePurchaseOfferDetails?.let { Tip(d.productId, it.formattedPrice, d) } }
            .sortedBy { TIP_PRODUCT_IDS.indexOf(it.productId) }
        _state.update { it.copy(tips = tips, loading = false) }
    }

    private suspend fun consume(purchases: List<Purchase>) {
        for (purchase in tipsToConsume(purchases)) {
            val result = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
            if (result.billingResult.responseCode == BillingResponseCode.OK) _state.update { it.copy(thanked = true) }
        }
    }
}

/** Paid tips only: a pending payment is consumed once Play reports it as purchased. */
internal fun tipsToConsume(purchases: List<Purchase>): List<Purchase> = purchases.filter { p ->
    p.purchaseState == Purchase.PurchaseState.PURCHASED && p.products.any { it in TIP_PRODUCT_IDS }
}

/** True when the Play Store installed this copy; sideloaded and GitHub builds get the outside links. */
fun installedFromPlay(context: Context): Boolean = runCatching {
    val pm = context.packageManager
    val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        pm.getInstallSourceInfo(context.packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        pm.getInstallerPackageName(context.packageName)
    }
    installer == "com.android.vending"
}.getOrDefault(false)
