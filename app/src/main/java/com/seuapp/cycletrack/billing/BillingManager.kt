package com.seuapp.cycletrack.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.seuapp.cycletrack.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Integração com o Google Play Billing para a assinatura Pro (relatório clínico completo).
 *
 * CONFIGURAÇÃO NECESSÁRIA NO PLAY CONSOLE (feita pela pessoa desenvolvedora):
 * - Criar uma assinatura com o Product ID [PRODUCT_ID] e ao menos uma oferta base.
 * - Publicar o app em um canal de teste (interno) e adicionar testadores licenciados.
 * O billing não funciona no emulador sem o produto publicado e um app instalado via Play.
 *
 * Verificação: esta implementação reconhece a compra no cliente (acknowledge). Para maior
 * segurança contra fraude, recomenda-se validar o purchaseToken em um servidor via
 * Google Play Developer API — o CycleTrack é local-first e não tem backend, então fica a
 * verificação do cliente; migre para validação server-side se/quando houver backend.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext context: Context,
) : PurchasesUpdatedListener {

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    /** Preço formatado da assinatura (ex.: "R$ 12,90/mês"), ou null enquanto não carrega. */
    private val _priceText = MutableStateFlow<String?>(null)
    val priceText: StateFlow<String?> = _priceText.asStateFlow()

    private var productDetails: ProductDetails? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases()
        .build()

    /** Conecta ao Google Play e atualiza produto + entitlement. Idempotente. */
    fun start() {
        if (billingClient.isReady) {
            queryProduct()
            queryPurchases()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProduct()
                    queryPurchases()
                } else {
                    Timber.w("Billing setup falhou: ${result.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                Timber.w("Billing desconectado")
            }
        })
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            ).build()
        billingClient.queryProductDetailsAsync(params) { result, list ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                productDetails = list.firstOrNull()
                _priceText.value = productDetails
                    ?.subscriptionOfferDetails?.firstOrNull()
                    ?.pricingPhases?.pricingPhaseList?.firstOrNull()
                    ?.formattedPrice
            } else {
                Timber.w("queryProductDetails falhou: ${result.debugMessage}")
            }
        }
    }

    /** Restaura/atualiza o entitlement a partir das assinaturas ativas. */
    fun queryPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                updateEntitlement(purchases)
            }
        }
    }

    /** Abre o fluxo de compra. Precisa de uma Activity. */
    fun launchPurchase(activity: Activity) {
        val details = productDetails
        if (details == null) {
            // Produto ainda não carregado: tenta reconectar/consultar.
            start()
            return
        }
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: return
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build(),
                ),
            ).build()
        billingClient.launchBillingFlow(activity, params)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            updateEntitlement(purchases)
        }
    }

    private fun updateEntitlement(purchases: List<Purchase>) {
        var entitled = false
        purchases.forEach { purchase ->
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                entitled = true
                if (!purchase.isAcknowledged) acknowledge(purchase)
            }
        }
        _isPro.value = entitled
    }

    private fun acknowledge(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                Timber.w("Acknowledge falhou: ${result.debugMessage}")
            }
        }
    }

    /** Somente builds debug: libera o Pro sem compra, para testar a UI do relatório. */
    fun debugGrantPro() {
        if (BuildConfig.DEBUG) _isPro.value = true
    }

    companion object {
        /** Deve existir uma assinatura com este Product ID no Play Console. */
        const val PRODUCT_ID = "cycletrack_pro"
    }
}
