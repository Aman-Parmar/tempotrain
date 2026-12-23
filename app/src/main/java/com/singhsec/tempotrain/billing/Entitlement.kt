package com.singhsec.tempotrain.billing

/**
 * Pure entitlement rules, separated from Play Billing so they can be tested
 * with fakes. Hardware/Play still owns purchase, trial, grace/hold delivery.
 */
object Entitlement {
    enum class State { PURCHASED, PENDING, OTHER }

    data class Snapshot(val productIds: List<String>, val state: State)

    data class Result(val isPro: Boolean, val pending: Boolean)

    /** Purchased (incl. grace period, which Play reports as purchased) = Pro.
     *  Pending never unlocks; unrelated products never unlock. */
    fun evaluate(purchases: List<Snapshot>): Result {
        var pro = false
        var pending = false
        for (p in purchases) {
            if (p.productIds.none { it in Products.ALL }) continue
            when (p.state) {
                State.PURCHASED -> pro = true
                State.PENDING -> pending = true
                State.OTHER -> Unit
            }
        }
        return Result(pro, pending && !pro)
    }

    /**
     * Cached-Pro decision after a refresh:
     * - Play says Pro -> cache on.
     * - Both queries completed OK and Play says not Pro -> cache off
     *   (lapse/refund/account hold). Local data is never touched.
     * - Queries incomplete/errored -> keep cache (offline never revokes).
     */
    fun nextProCached(currentCached: Boolean, billing: BillingState): Boolean = when {
        billing.isPro -> true
        billing.entitlementChecked -> false
        else -> currentCached
    }

    fun effectivePro(billing: BillingState, proCached: Boolean): Boolean =
        billing.isPro || proCached
}
