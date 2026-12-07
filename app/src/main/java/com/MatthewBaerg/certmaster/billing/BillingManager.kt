package com.MatthewBaerg.certmaster.billing

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import com.MatthewBaerg.certmaster.data.SettingsRepository
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** The products set up in the Play Console. Fallback prices show until Google Play answers. */
enum class ProPlan(val productId: String, val type: String, val label: String, val fallbackPrice: String, val period: String) {
    Yearly("certmaster_yearly", ProductType.SUBS, "Yearly", "$40", "per year"),
    Monthly("certmaster_monthly", ProductType.SUBS, "Monthly", "$15", "per month"),
    Lifetime("certmaster_lifetime", ProductType.INAPP, "Lifetime", "$80", "one-time"),
}

data class BillingState(
    val connected: Boolean = false,
    /** Localised prices from Google Play, when it has answered. */
    val prices: Map<ProPlan, String> = emptyMap(),
    val priceMicros: Map<ProPlan, Long> = emptyMap(),
    val activePlan: ProPlan? = null,
    val pending: Boolean = false,
) {
    fun price(plan: ProPlan): String = prices[plan] ?: plan.fallbackPrice

    /** How much cheaper a year is than 12 months, when Google Play gave both prices. */
    val yearlySavingsPercent: Int?
        get() {
            val month = priceMicros[ProPlan.Monthly] ?: return null
            val year = priceMicros[ProPlan.Yearly] ?: return null
            if (month <= 0) return null
            val saving = 100 - (year * 100 / (month * 12))
            return saving.toInt().takeIf { it in 5..95 }
        }
}

/**
 * Google Play Billing. Google Play is the source of truth for Pro: each time
 * the app starts it asks Play which purchases are active, and turns Pro off
 * again when a subscription has lapsed or was refunded. The last answer is
 * cached in [SettingsRepository] so Pro keeps working offline.
 */
class BillingManager(
    private val app: Application,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) : PurchasesUpdatedListener {

    private val _state = MutableStateFlow(BillingState())
    val state: StateFlow<BillingState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val details = ConcurrentHashMap<String, ProductDetails>()
    private val connecting = AtomicBoolean(false)
    @Volatile private var userWaiting = false

    private val client = BillingClient.newBuilder(app)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (client.isReady) {
            refresh()
            return
        }
        if (!connecting.compareAndSet(false, true)) return
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting.set(false)
                val ok = result.responseCode == BillingResponseCode.OK
                val asked = userWaiting
                userWaiting = false
                _state.update { it.copy(connected = ok) }
                if (ok) {
                    scope.launch { loadProducts() }
                    refresh(userAsked = asked)
                } else if (asked) {
                    say("Google Play isn't available. Check that you're signed in to the Play Store.")
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting.set(false)
                _state.update { it.copy(connected = false) }
            }
        })
    }

    /** Asks Google Play which purchases are active. [userAsked] = the "Restore purchases" button. */
    fun refresh(userAsked: Boolean = false) {
        if (!client.isReady) {
            // Not connected yet: connecting refreshes when it's done.
            if (userAsked) userWaiting = true
            start()
            return
        }
        scope.launch {
            val subs = queryPurchases(ProductType.SUBS)
            val oneTime = queryPurchases(ProductType.INAPP)
            if (subs == null || oneTime == null) {
                if (userAsked) say("Couldn't reach Google Play. Check your connection and try again.")
                return@launch
            }
            val active = applyPurchases(subs + oneTime, authoritative = true)
            if (userAsked) say(if (active) "Your Pro access is active." else "No purchases found for this Google account.")
        }
    }

    fun launchPurchase(activity: Activity, plan: ProPlan) {
        val product = details[plan.productId]
        if (product == null) {
            say("Plans couldn't be loaded from Google Play. Make sure the app was installed from Google Play, then try again.")
            start()
            return
        }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        if (plan.type == ProductType.SUBS) {
            val offer = product.subscriptionOfferDetails?.let { offers ->
                // Prefer an offer with a free or discounted first phase if Play says the user is eligible.
                offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.size > 1 } ?: offers.firstOrNull()
            }
            if (offer == null) {
                say("This plan isn't available right now.")
                return
            }
            params.setOfferToken(offer.offerToken)
        }
        val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params.build())).build()
        val result = client.launchBillingFlow(activity, flow)
        if (result.responseCode != BillingResponseCode.OK && result.responseCode != BillingResponseCode.USER_CANCELED) {
            say("Google Play couldn't start the purchase (code ${result.responseCode}).")
        }
    }

    /** Opens Google Play's subscription page, where the user can cancel or change plans. */
    fun manageSubscriptionIntent(): Intent {
        val plan = _state.value.activePlan?.takeIf { it.type == ProductType.SUBS }
        val url = if (plan != null) {
            "https://play.google.com/store/account/subscriptions?sku=${plan.productId}&package=${app.packageName}"
        } else {
            "https://play.google.com/store/account/subscriptions"
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> scope.launch {
                val list = purchases.orEmpty()
                applyPurchases(list, authoritative = false)
                when {
                    list.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } -> say("Welcome to CertMaster Pro!")
                    list.any { it.purchaseState == Purchase.PurchaseState.PENDING } ->
                        say("Your payment is pending. Pro unlocks as soon as Google Play confirms it.")
                }
            }
            BillingResponseCode.USER_CANCELED -> Unit
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                say("You already own Pro. Restoring it now.")
                refresh()
            }
            else -> say("The purchase didn't go through (code ${result.responseCode}). You weren't charged.")
        }
    }

    /** Returns true when Pro is active. Only an authoritative query may turn Pro off. */
    private suspend fun applyPurchases(purchases: List<Purchase>, authoritative: Boolean): Boolean {
        val owned = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        owned.filterNot { it.isAcknowledged }.forEach { acknowledge(it) }
        val ids = owned.flatMap { it.products }.toSet()
        val plan = ProPlan.entries.firstOrNull { it == ProPlan.Lifetime && it.productId in ids }
            ?: ProPlan.entries.firstOrNull { it.productId in ids }
        _state.update {
            it.copy(
                activePlan = plan ?: if (authoritative) null else it.activePlan,
                pending = plan == null && purchases.any { p -> p.purchaseState == Purchase.PurchaseState.PENDING },
            )
        }
        when {
            plan != null -> settings.setPremium(true, "Pro · ${plan.label}")
            authoritative -> settings.setPremium(false, "Free")
        }
        return plan != null
    }

    private suspend fun loadProducts() {
        ProPlan.entries.groupBy { it.type }.forEach { (type, plans) ->
            queryDetails(type, plans.map { it.productId }).forEach { details[it.productId] = it }
        }
        val prices = mutableMapOf<ProPlan, String>()
        val micros = mutableMapOf<ProPlan, Long>()
        for (plan in ProPlan.entries) {
            val d = details[plan.productId] ?: continue
            val phase = d.oneTimePurchaseOfferDetails?.let { it.formattedPrice to it.priceAmountMicros }
                ?: d.subscriptionOfferDetails
                    ?.let { offers -> offers.firstOrNull { it.offerId == null } ?: offers.firstOrNull() }
                    ?.pricingPhases?.pricingPhaseList?.lastOrNull()
                    ?.let { it.formattedPrice to it.priceAmountMicros }
                ?: continue
            prices[plan] = phase.first
            micros[plan] = phase.second
        }
        _state.update { it.copy(prices = prices, priceMicros = micros) }
    }

    private suspend fun queryPurchases(type: String): List<Purchase>? = suspendCancellableCoroutine { cont ->
        val params = QueryPurchasesParams.newBuilder().setProductType(type).build()
        client.queryPurchasesAsync(params) { result, list ->
            if (cont.isActive) cont.resume(if (result.responseCode == BillingResponseCode.OK) list else null)
        }
    }

    private suspend fun queryDetails(type: String, ids: List<String>): List<ProductDetails> = suspendCancellableCoroutine { cont ->
        val products = ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(type).build() }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        client.queryProductDetailsAsync(params) { result, found ->
            if (cont.isActive) {
                cont.resume(if (result.responseCode == BillingResponseCode.OK) found.productDetailsList else emptyList())
            }
        }
    }

    private suspend fun acknowledge(purchase: Purchase) = suspendCancellableCoroutine { cont ->
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        client.acknowledgePurchase(params) { if (cont.isActive) cont.resume(Unit) }
    }

    private fun say(message: String) {
        _messages.tryEmit(message)
    }
}
