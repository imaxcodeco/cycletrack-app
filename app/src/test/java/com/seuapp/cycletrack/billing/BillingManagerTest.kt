package com.seuapp.cycletrack.billing

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.Purchase
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testa as decisoes isoladas usadas pela reconciliacao. Handler, BillingClient, certificado
 * do APK e callbacks de compra exigem Android/Play Billing. Validar compras pendentes,
 * expiracao, acknowledge, callbacks perdidos e fora de ordem requer essa integracao.
 * O entitlement atual e local ao Play, sem vinculacao a UID do CycleTrack.
 */
class BillingManagerTest {
    @Test
    fun `falhas transitorias permitem nova tentativa`() {
        for (code in listOf(
            BillingResponseCode.SERVICE_DISCONNECTED,
            BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingResponseCode.NETWORK_ERROR,
            BillingResponseCode.ERROR,
        )) {
            assertTrue("Response code $code", BillingManager.isRetryable(code))
        }
    }

    @Test
    fun `respostas definitivas nao permitem nova tentativa`() {
        for (code in listOf(
            BillingResponseCode.OK,
            BillingResponseCode.USER_CANCELED,
            BillingResponseCode.BILLING_UNAVAILABLE,
            BillingResponseCode.ITEM_UNAVAILABLE,
            BillingResponseCode.DEVELOPER_ERROR,
            BillingResponseCode.ITEM_ALREADY_OWNED,
            BillingResponseCode.ITEM_NOT_OWNED,
            BillingResponseCode.FEATURE_NOT_SUPPORTED,
            -999,
        )) {
            assertFalse("Response code $code", BillingManager.isRetryable(code))
        }
    }

    @Test
    fun `compra de produto inesperado nao passa na validacao Pro`() {
        val purchase = mockk<Purchase>()
        every { purchase.products } returns arrayListOf("outro_produto")
        assertFalse(BillingManager.isProProduct(purchase.products))

        every { purchase.products } returns arrayListOf()
        assertFalse(BillingManager.isProProduct(purchase.products))

        every { purchase.products } returns arrayListOf("outro_produto", BillingManager.PRODUCT_ID)
        assertTrue(BillingManager.isProProduct(purchase.products))
    }
}
