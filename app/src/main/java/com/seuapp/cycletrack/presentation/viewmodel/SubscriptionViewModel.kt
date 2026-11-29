package com.seuapp.cycletrack.presentation.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import com.seuapp.cycletrack.billing.BillingManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val billingManager: BillingManager,
) : ViewModel() {

    val isPro = billingManager.isPro
    val priceText = billingManager.priceText

    init {
        billingManager.start()
    }

    fun subscribe(activity: Activity) = billingManager.launchPurchase(activity)

    /** Somente debug: libera o Pro sem compra para testar. */
    fun debugGrantPro() = billingManager.debugGrantPro()
}
