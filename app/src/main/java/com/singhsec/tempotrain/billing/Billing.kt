package com.singhsec.tempotrain.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Play Billing Library 8. Products (create in Play Console, see docs/play/BILLING.md):
 *  - tempotrain_pro_monthly  (subscription, $5.99/mo)
 *  - tempotrain_pro_annual   (subscription, $34.99/yr, 7-day free trial offer)
 *  - tempotrain_pro_lifetime (one-time, $69.99)
 * Prices shown in UI come from ProductDetails at runtime; fallbacks below are
 * only for when Play is unreachable / products not yet created.
 * Entitlement: any PURCHASED (not pending) product above. Grace period / account
 * hold are handled by Play: during grace the purchase stays PURCHASED and Pro
 * stays on; on hold Play stops returning it as entitled and Pro turns off
 * without touching local data/history/export.
 */
object Products {
    const val MONTHLY = "tempotrain_pro_monthly"
    const val ANNUAL = "tempotrain_pro_annual"
    const val LIFETIME = "tempotrain_pro_lifetime"
    val SUBS = listOf(MONTHLY, ANNUAL)
    val ALL = listOf(MONTHLY, ANNUAL, LIFETIME)
    val FALLBACK_PRICE = mapOf(MONTHLY to "$5.99/mo", ANNUAL to "$34.99/yr", LIFETIME to "$69.99 once")
}

data class BillingState(
    val connected: Boolean = false,
    val isPro: Boolean = false,
    /** True once BOTH purchase queries completed OK: only then may a cached
     *  entitlement be revoked (expiry/refund/hold). Query errors never revoke. */
    val entitlementChecked: Boolean = false,
    val pending: Boolean = false,
    val prices: Map<String, String> = Products.FALLBACK_PRICE,
    /** Annual price as a per-month equivalent, from Play at runtime. */
    val annualPerMonth: String = "$2.92/mo",
    /** True only when Play actually returns a free-trial offer for annual. */
    val hasTrialOffer: Boolean = false,
    val message: String? = null
)

class BillingManager(context: Context) {
    private val _state = MutableStateFlow(BillingState())
    val state: StateFlow<BillingState> = _state
    private var details: Map<String, ProductDetails> = emptyMap()
    private var proFromSubs = false
    private var proFromLifetime = false
    private var subsChecked = false
    private var inappChecked = false
    private var pendingSubs = false
    private var pendingInapp = false
    private var pendingListener = false

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                handlePurchases(purchases, fromSubs = null)
            } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
                _state.value = _state.value.copy(message = "Purchase not completed (${result.debugMessage}).")
            }
        }
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (client.isReady) { refresh(); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                _state.value = _state.value.copy(connected = result.responseCode == BillingClient.BillingResponseCode.OK)
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }
            override fun onBillingServiceDisconnected() {
                // PBL 8 auto-reconnection handles retries; just reflect state.
                _state.value = _state.value.copy(connected = false)
            }
        })
    }

    /** Restore / re-check entitlement + prices. Safe to call repeatedly. */
    fun refresh() {
        if (!client.isReady) { start(); return }
        queryProducts(BillingClient.ProductType.SUBS, Products.SUBS)
        queryProducts(BillingClient.ProductType.INAPP, listOf(Products.LIFETIME))
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            // A failed query (offline/Play error) must never revoke Pro.
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                subsChecked = true; handlePurchases(purchases, fromSubs = true)
            }
        }
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                inappChecked = true; handlePurchases(purchases, fromSubs = false)
            }
        }
    }

    private fun queryProducts(type: String, ids: List<String>) {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(ids.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it).setProductType(type).build()
            }).build()
        client.queryProductDetailsAsync(params) { result, productDetailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val list = productDetailsResult.productDetailsList
            details = details + list.associateBy { it.productId }
            val prices = _state.value.prices.toMutableMap()
            var annualPerMonth = _state.value.annualPerMonth
            var hasTrialOffer = _state.value.hasTrialOffer
            for (pd in list) {
                val preferredOffer = pd.subscriptionOfferDetails?.firstOrNull { o ->
                    o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
                } ?: pd.subscriptionOfferDetails?.firstOrNull()
                if (pd.productId == Products.ANNUAL) {
                    hasTrialOffer = preferredOffer?.pricingPhases?.pricingPhaseList
                        ?.any { it.priceAmountMicros == 0L } == true
                }
                val price = preferredOffer
                    ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                    ?: pd.oneTimePurchaseOfferDetails?.formattedPrice
                if (price != null) {
                    prices[pd.productId] = price + when (pd.productId) {
                        Products.MONTHLY -> "/mo"; Products.ANNUAL -> "/yr"; else -> " once"
                    }
                }
                if (pd.productId == Products.ANNUAL) {
                    val phase = preferredOffer
                        ?.pricingPhases?.pricingPhaseList?.lastOrNull()
                    if (phase != null && phase.priceAmountMicros > 0) {
                        val fmt = java.text.NumberFormat.getCurrencyInstance()
                        fmt.currency = java.util.Currency.getInstance(phase.priceCurrencyCode)
                        annualPerMonth = fmt.format(phase.priceAmountMicros / 12.0 / 1_000_000) + "/mo"
                    }
                }
            }
            _state.value = _state.value.copy(prices = prices, annualPerMonth = annualPerMonth, hasTrialOffer = hasTrialOffer)
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, fromSubs: Boolean?) {
        // Acknowledge purchased entitlements (Play requirement).
        for (p in purchases) {
            if (p.products.any { it in Products.ALL } &&
                p.purchaseState == Purchase.PurchaseState.PURCHASED && !p.isAcknowledged) {
                client.acknowledgePurchase(
                    AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(p.purchaseToken).build()
                ) { /* entitlement already granted; Play retries the window */ }
            }
        }
        val snapshots = purchases.map { p ->
            Entitlement.Snapshot(p.products, when (p.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> Entitlement.State.PURCHASED
                Purchase.PurchaseState.PENDING -> Entitlement.State.PENDING
                else -> Entitlement.State.OTHER
            })
        }
        // A fresh query that returns nothing entitled clears that source
        // (expired / account hold); listener callbacks only add.
        when (fromSubs) {
            true -> Entitlement.evaluate(snapshots).let {
                proFromSubs = it.isPro; pendingSubs = it.pending }
            false -> Entitlement.evaluate(snapshots).let {
                proFromLifetime = it.isPro; pendingInapp = it.pending }
            null -> {
                if (Entitlement.evaluate(snapshots.filter {
                        it.productIds.any { id -> id in Products.SUBS } }).isPro) proFromSubs = true
                if (Entitlement.evaluate(snapshots.filter {
                        Products.LIFETIME in it.productIds }).isPro) proFromLifetime = true
                pendingListener = Entitlement.evaluate(snapshots).pending
            }
        }
        if (proFromSubs || proFromLifetime) pendingListener = false
        _state.value = _state.value.copy(
            isPro = proFromSubs || proFromLifetime,
            entitlementChecked = subsChecked && inappChecked,
            pending = pendingSubs || pendingInapp || pendingListener)
    }

    fun launchPurchase(activity: Activity, productId: String) {
        if (!client.isReady) start()
        val pd = details[productId]
        if (pd == null) {
            _state.value = _state.value.copy(
                message = "This plan is not available yet. If you just installed, give Google Play a minute and tap Restore."
            )
            refresh()
            return
        }
        val builder = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd)
        // Annual carries the 7-day trial offer; pick the offer with a free phase if present.
        val offer = pd.subscriptionOfferDetails?.firstOrNull { o ->
            o.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        } ?: pd.subscriptionOfferDetails?.firstOrNull()
        if (offer != null) builder.setOfferToken(offer.offerToken)
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(builder.build())).build()
        client.launchBillingFlow(activity, params)
    }
}
