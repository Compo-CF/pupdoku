package com.compofelice.pupdoku.store

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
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
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.compofelice.pupdoku.game.GameStore
import com.compofelice.pupdoku.services.Prefs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Google Play Billing, same granting rules as the iOS IAPManager (pattern from Critter Conga Android):
 * consumables are granted only after Play confirms the consume (no double grants), non-consumables are
 * granted idempotently and acknowledged, and the Parade Pass follows the live subscription on every refresh.
 */
class PlayBilling(context: Context, private val store: GameStore, private val prefs: Prefs, private val scope: CoroutineScope) :
    PurchasesUpdatedListener {
    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private val details = mutableStateMapOf<ProductId, ProductDetails>()
    private var inFlight: CompletableDeferred<Boolean>? = null
    var message: String? by mutableStateOf(null)
    var purchaseInFlight by mutableStateOf(false); private set
    /** Set when a tip goes through, for the thank-you line. */
    var didTip by mutableStateOf(false)

    fun start() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingResponseCode.OK) scope.launch { loadProducts(); refreshPurchases() }
            }
            override fun onBillingServiceDisconnected() = Unit // auto reconnection is on
        })
    }

    /** Re-checks entitlements on resume (renewals, refunds, pending payments). */
    fun refresh() { if (client.isReady) scope.launch { refreshPurchases() } }

    private suspend fun loadProducts() {
        val groups = listOf(
            ProductType.INAPP to ProductId.entries.filter { !it.isSubscription },
            ProductType.SUBS to ProductId.entries.filter { it.isSubscription },
        )
        for ((type, ids) in groups) {
            val products = ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(type).build() }
            val result = client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(products).build())
            result.productDetailsList?.forEach { pd -> ProductId.fromId(pd.productId)?.let { details[it] = pd } }
        }
    }

    private fun baseOffer(pd: ProductDetails) = pd.subscriptionOfferDetails?.let { offers ->
        offers.firstOrNull { it.basePlanId == ProductId.PARADE_BASE_PLAN && it.offerId == null } ?: offers.firstOrNull()
    }

    /** Localised Play price, or null until products load. */
    fun price(id: ProductId): String? {
        val pd = details[id] ?: return null
        return if (id.isSubscription) baseOffer(pd)?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
        else pd.oneTimePurchaseOfferDetails?.formattedPrice
    }

    val productsLoaded get() = details.isNotEmpty()

    suspend fun purchase(activity: Activity, id: ProductId): Boolean {
        val pd = details[id] ?: run { message = "The store isn’t available right now. Please try again soon."; return false }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd)
        if (id.isSubscription) baseOffer(pd)?.offerToken?.let(params::setOfferToken)
        val done = CompletableDeferred<Boolean>().also { inFlight = it }
        purchaseInFlight = true
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params.build())).build())
        if (result.responseCode != BillingResponseCode.OK) {
            inFlight = null
            purchaseInFlight = false
            message = describe(result)
            return false
        }
        return done.await()
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> scope.launch {
                var granted = false
                purchases?.forEach { if (handle(it)) granted = true }
                finish(granted)
            }
            BillingResponseCode.USER_CANCELED -> finish(false)
            BillingResponseCode.ITEM_ALREADY_OWNED -> scope.launch {
                refreshPurchases()
                message = "You already own this, so it’s been restored."
                finish(true)
            }
            else -> { message = describe(result); finish(false) }
        }
    }

    private fun finish(ok: Boolean) { inFlight?.complete(ok); inFlight = null; purchaseInFlight = false }

    /** Grants one purchase. Returns true if something was unlocked now. */
    private suspend fun handle(p: Purchase): Boolean {
        when (p.purchaseState) {
            Purchase.PurchaseState.PENDING -> { message = "Your purchase is pending. It unlocks as soon as the payment completes."; return false }
            Purchase.PurchaseState.PURCHASED -> Unit
            else -> return false
        }
        val ids = p.products.mapNotNull(ProductId::fromId)
        for (id in ids) {
            if (id.isConsumable) {
                val r = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
                if (r.billingResult.responseCode != BillingResponseCode.OK) return false
                grantConsumable(id, p.quantity)
            } else {
                grantDurable(id)
                if (!p.isAcknowledged) client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
            }
        }
        return ids.isNotEmpty()
    }

    private fun grantConsumable(id: ProductId, quantity: Int) {
        val q = maxOf(1, quantity)
        if (id.bones > 0) store.addBones(id.bones * q)
        if (id.hints > 0) store.grantHints(id.hints * q)
        if (id.isTip) { prefs.markTipped(); didTip = true }
    }

    private fun grantDurable(id: ProductId) {
        when (id) {
            ProductId.REMOVE_ADS -> store.setRemoveAds(true)
            ProductId.STARTER_PACK -> store.applyStarterPack()
            ProductId.EVENTPASS_SPOOKY_2026, ProductId.EVENTPASS_WINTER_2026 -> store.unlockEventPass(id.id)
            ProductId.PARADE_PASS -> store.setParadePass(true)
            else -> Unit
        }
    }

    private suspend fun refreshPurchases() {
        val inapp = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build())
        // Restores non-consumables and finishes any consumable interrupted before its consume.
        if (inapp.billingResult.responseCode == BillingResponseCode.OK) {
            inapp.purchasesList.forEach { handle(it) }
            val owned = inapp.purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.flatMap { it.products }.toSet()
            // A refunded Remove Ads / Starter Pack drops out of the list: follow Play, like iOS currentEntitlements.
            if (ProductId.REMOVE_ADS.id !in owned && ProductId.STARTER_PACK.id !in owned) store.setRemoveAds(false)
        }
        val subs = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build())
        if (subs.billingResult.responseCode == BillingResponseCode.OK) {
            val active = subs.purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && ProductId.PARADE_PASS.id in it.products }
            active.filter { !it.isAcknowledged }.forEach {
                client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(it.purchaseToken).build())
            }
            store.setParadePass(active.isNotEmpty())
        }
    }

    suspend fun restore() {
        if (!client.isReady) { message = "Couldn’t reach Google Play. Check your connection and try again."; return }
        refreshPurchases()
        message = "Purchases restored."
    }

    private fun describe(r: BillingResult) = when (r.responseCode) {
        BillingResponseCode.SERVICE_UNAVAILABLE, BillingResponseCode.SERVICE_DISCONNECTED, BillingResponseCode.NETWORK_ERROR ->
            "Couldn’t reach Google Play. Check your connection and try again."
        BillingResponseCode.BILLING_UNAVAILABLE -> "Purchases aren’t available on this device or account."
        BillingResponseCode.ITEM_UNAVAILABLE -> "That item isn’t available right now."
        else -> "The purchase didn’t go through. You weren’t charged."
    }
}
