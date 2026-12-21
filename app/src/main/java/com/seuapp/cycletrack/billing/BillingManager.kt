package com.seuapp.cycletrack.billing

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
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

    /**
     * Achado B05 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): estados
     * intermediários/erros de compra (item já possuído, serviço indisponível, compra
     * pendente) eram descartados silenciosamente — a tela não tinha como reagir. Enum em
     * vez de BillingResponseCode cru para a UI não precisar conhecer a API do Play Billing.
     */
    enum class PurchaseEvent { ALREADY_OWNED, PENDING, SERVICE_UNAVAILABLE, ERROR }

    private val _purchaseEvent = MutableStateFlow<PurchaseEvent?>(null)
    val purchaseEvent: StateFlow<PurchaseEvent?> = _purchaseEvent.asStateFlow()

    fun consumePurchaseEvent() {
        _purchaseEvent.value = null
    }

    private var productDetails: ProductDetails? = null

    private val handler = Handler(Looper.getMainLooper())
    private var observingLifecycle = false
    private var queryGeneration = 0L
    private var retryDelayMillis = INITIAL_RETRY_DELAY_MILLIS
    private var retryScheduled = false
    private val acknowledgingTokens = mutableSetOf<String>()

    private val retryReconciliation = Runnable {
        retryScheduled = false
        start()
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .build()

    /** B01: reconcilia também ao voltar ao foreground, inclusive após falhas de rede. */
    fun start() {
        if (!observingLifecycle) {
            observingLifecycle = true
            val lifecycle = ProcessLifecycleOwner.get().lifecycle
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    queryPurchases()
                }
            })
            // O registro em foreground já dispara onStart imediatamente.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        }
        if (billingClient.isReady) {
            queryProduct()
            queryPurchases()
            return
        }
        if (billingClient.connectionState == BillingClient.ConnectionState.CONNECTING) return
        billingClient.startConnection(connectionListener)
    }

    private val connectionListener = object : BillingClientStateListener {
        override fun onBillingSetupFinished(result: BillingResult) {
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                queryProduct()
                queryPurchases()
            } else {
                Timber.w("Billing setup falhou: ${result.debugMessage}")
                if (isRetryable(result.responseCode)) scheduleReconciliationRetry()
            }
        }

        override fun onBillingServiceDisconnected() {
            Timber.w("Billing desconectado")
            // B01/B04: uma resposta anterior à desconexão pode estar desatualizada.
            queryGeneration++
            scheduleReconciliationRetry()
        }
    }

    /** B01: recupera falhas transitórias sem acumular reconexões nem sobrecarregar o Play. */
    private fun scheduleReconciliationRetry() {
        if (retryScheduled) return
        retryScheduled = true
        handler.postDelayed(retryReconciliation, retryDelayMillis)
        retryDelayMillis = minOf(retryDelayMillis * 2, MAX_RETRY_DELAY_MILLIS)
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
                // Achado B06 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): a
                // primeira fase de uma oferta pode ser um trial/preço introdutório (ex. "R$
                // 0,00" por 7 dias) — mostrar essa fase como se fosse o valor recorrente
                // engana a usuária sobre quanto vai pagar na renovação. A ÚLTIMA fase é
                // sempre o preço recorrente estável (documentado pelo próprio Play Billing).
                _priceText.value = productDetails
                    ?.subscriptionOfferDetails?.firstOrNull()
                    ?.pricingPhases?.pricingPhaseList?.lastOrNull()
                    ?.formattedPrice
            } else {
                Timber.w("queryProductDetails falhou: ${result.debugMessage}")
            }
        }
    }

    /** B01/B04: só a consulta completa mais recente pode restaurar ou revogar o Pro. */
    fun queryPurchases() {
        val generation = ++queryGeneration
        if (!billingClient.isReady) {
            start()
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (generation != queryGeneration) return@queryPurchasesAsync
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handler.removeCallbacks(retryReconciliation)
                retryScheduled = false
                retryDelayMillis = INITIAL_RETRY_DELAY_MILLIS
                updateEntitlement(purchases)
            } else {
                Timber.w("queryPurchases falhou: ${result.debugMessage}")
                if (isRetryable(result.responseCode)) scheduleReconciliationRetry()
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
        val launchResult = billingClient.launchBillingFlow(activity, params)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Timber.w("launchBillingFlow falhou: ${launchResult.debugMessage}")
            handleNonOkResponse(launchResult.responseCode)
        }
    }

    /** B04: o callback pode conter só parte das compras da usuária. */
    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            queryPurchases()
        } else if (result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            Timber.w("onPurchasesUpdated não-OK: ${result.responseCode} ${result.debugMessage}")
            handleNonOkResponse(result.responseCode)
        }
    }

    private fun handleNonOkResponse(responseCode: Int) {
        when (responseCode) {
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                // A usuária já possui a assinatura — reconsulta para sincronizar o
                // entitlement local em vez de deixar a tela oferecendo a compra de novo.
                _purchaseEvent.value = PurchaseEvent.ALREADY_OWNED
                queryPurchases()
            }
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            -> {
                _purchaseEvent.value = PurchaseEvent.SERVICE_UNAVAILABLE
                start()
            }
            else -> _purchaseEvent.value = PurchaseEvent.ERROR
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
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                // Ex.: pagamento em dinheiro/boleto aguardando confirmação — não é erro, mas
                // a usuária precisa saber que o Pro ainda não foi liberado por esse motivo.
                _purchaseEvent.value = PurchaseEvent.PENDING
                return@forEach
            }
            if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return@forEach
            // Achado B02 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): sem
            // isso, qualquer compra PURCHASED assinada — inclusive de um produto diferente
            // que viesse a existir no catálogo — concederia o Pro. O único produto válido
            // para o entitlement Pro é PRODUCT_ID.
            if (!isProProduct(purchase.products)) {
                Timber.w("Compra de produto inesperado ignorada: ${purchase.products}")
                return@forEach
            }
            if (!verifyPurchaseSignature(purchase)) {
                // Achado S02 da auditoria: nem um fragmento do purchaseToken deve ir ao log.
                Timber.w("Compra com assinatura inválida ignorada")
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

    /** B01: uma falha no reconhecimento não deve provocar o reembolso de uma compra válida. */
    private fun acknowledge(purchase: Purchase) {
        if (!acknowledgingTokens.add(purchase.purchaseToken)) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        acknowledge(params, purchase.purchaseToken, attempt = 1)
    }

    /** B01: limita tentativas por token, permitindo nova rodada após uma reconciliação. */
    private fun acknowledge(params: AcknowledgePurchaseParams, token: String, attempt: Int) {
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                acknowledgingTokens.remove(token)
                return@acknowledgePurchase
            }
            Timber.w("Acknowledge falhou (tentativa $attempt): ${result.debugMessage}")
            if (!billingClient.isReady) {
                scheduleReconciliationRetry()
            }
            if (isRetryable(result.responseCode) && attempt < MAX_ACKNOWLEDGE_ATTEMPTS) {
                handler.postDelayed({
                    acknowledge(params, token, attempt + 1)
                }, INITIAL_RETRY_DELAY_MILLIS * attempt)
            } else {
                acknowledgingTokens.remove(token)
            }
        }
    }

    /** Somente builds debug: libera o Pro sem compra, para testar a UI do relatório. */
    fun debugGrantPro() {
        if (BuildConfig.DEBUG) _isPro.value = true
    }

    companion object {
        internal fun isRetryable(responseCode: Int): Boolean = when (responseCode) {
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
            BillingClient.BillingResponseCode.ERROR,
            -> true
            else -> false
        }

        internal fun isProProduct(products: List<String>): Boolean = PRODUCT_ID in products

        private const val INITIAL_RETRY_DELAY_MILLIS = 2_000L
        private const val MAX_RETRY_DELAY_MILLIS = 60_000L
        private const val MAX_ACKNOWLEDGE_ATTEMPTS = 3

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
