package com.seuapp.cycletrack.billing

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.seuapp.cycletrack.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.X509EncodedKeySpec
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
    @ApplicationContext private val context: Context,
) : PurchasesUpdatedListener {

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    /** Preço formatado da assinatura (ex.: "R$ 12,90/mês"), ou null enquanto não carrega. */
    private val _priceText = MutableStateFlow<String?>(null)
    val priceText: StateFlow<String?> = _priceText.asStateFlow()

    private var productDetails: ProductDetails? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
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
        billingClient.queryProductDetailsAsync(params) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                productDetails = queryResult.productDetailsList.firstOrNull()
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
        if (!isSigningCertificateTrusted()) {
            Timber.e("APK com certificado de assinatura inesperado: Pro não concedido")
            _isPro.value = false
            return
        }
        var entitled = false
        purchases.forEach { purchase ->
            if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return@forEach
            if (!verifyPurchaseSignature(purchase)) {
                Timber.w("Compra com assinatura inválida ignorada (token=${purchase.purchaseToken.take(8)}…)")
                return@forEach
            }
            entitled = true
            if (!purchase.isAcknowledged) acknowledge(purchase)
        }
        _isPro.value = entitled
    }

    /**
     * Verifica a assinatura RSA da compra contra a chave de licenciamento do Play Console
     * (Monetizar > Configuração de monetização > Licenciamento, Base64). Defesa contra
     * ferramentas que injetam um [Purchase] PURCHASED falso para destravar o Pro sem pagar.
     */
    private fun verifyPurchaseSignature(purchase: Purchase): Boolean {
        if (LICENSING_PUBLIC_KEY_BASE64.isBlank()) {
            Timber.w("Chave de licenciamento não configurada: assinatura da compra não verificada")
            return true
        }
        return try {
            val keyBytes = Base64.decode(LICENSING_PUBLIC_KEY_BASE64, Base64.DEFAULT)
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
            val signature = java.security.Signature.getInstance("SHA1withRSA")
            signature.initVerify(publicKey)
            signature.update(purchase.originalJson.toByteArray())
            signature.verify(Base64.decode(purchase.signature, Base64.DEFAULT))
        } catch (e: Exception) {
            Timber.e(e, "Falha ao verificar assinatura da compra")
            false
        }
    }

    /**
     * Verifica se o certificado de assinatura do APK em execução é um dos esperados (chave
     * clássica ou PQC da Assinatura de Apps do Google Play). Defesa contra
     * repacotamento/reassinatura do APK (ex.: app modificado republicado fora do Play).
     */
    private fun isSigningCertificateTrusted(): Boolean {
        if (EXPECTED_SIGNING_CERT_SHA256_LIST.isEmpty()) return true
        return try {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                    .signatures
            }
            signatures.orEmpty().any { signature ->
                val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                val hex = digest.joinToString("") { "%02x".format(it) }
                EXPECTED_SIGNING_CERT_SHA256_LIST.any { it.equals(hex, ignoreCase = true) }
            }
        } catch (e: Exception) {
            Timber.e(e, "Falha ao verificar certificado de assinatura do APK")
            false
        }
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

        /**
         * Chave pública de licenciamento (Base64), Play Console > Monetizar > Configuração de
         * monetização > Licenciamento.
         */
        private const val LICENSING_PUBLIC_KEY_BASE64 =
            "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA3RyNsiwuF843AJSNt1CdLA5Pf+Ox8hdtaQXHE0JEnNoL" +
                "8OQysGGS3ETq7vkd6vL3ut6K377HdHNez/JykWXt3XPZCeNcmyqFy5UGMGhCwUlFR4FnHP4j5O/UeAAvHlsB2FL34ttU9" +
                "RduuqxJElkknNubY2J2zPD+CNSiM1nRJmMRyyPbPyycK1xCF7fDrhEGmZFAhuO7bbmEf9vRMNh2DNoJ5kvkeLLmfwa3/" +
                "jqtKb491rCbAtCGE2YKWmwBVecztpwQ+lUQ5AsjkqCEiPthP/EvG770vrGH4g0U31zY640+8TAnVI5TeommEML8Hz" +
                "gaRchPAqj1XrMy65HNHhEJrwIDAQAB"

        /**
         * SHA-256 (hex minúsculo) dos certificados de assinatura de release aceitos: Play Console
         * > Protegido com o Google Play > Assinatura de apps. Inclui a chave clássica e a de
         * criptografia pós-quântica (PQC, Beta) — o dispositivo do usuário pode receber um APK
         * assinado com qualquer uma das duas, então ambas precisam ser aceitas.
         */
        private val EXPECTED_SIGNING_CERT_SHA256_LIST = listOf(
            // Chave clássica
            "e9e98d50b600fc4257abc691880b4bac9ebdd6b04707161140d486730062d2d8",
            // Chave de criptografia pós-quântica (PQC)
            "c0e0661f50579d4a85369fbbde8db1ed06af667a21cd979dfaad8b16b537d400",
        )
    }
}
