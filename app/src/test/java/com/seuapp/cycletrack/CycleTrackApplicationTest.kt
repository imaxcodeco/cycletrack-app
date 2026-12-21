package com.seuapp.cycletrack

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleTrackApplicationTest {
    // Realm.init, Keystore e a abertura/migracao do arquivo exigem Android e Realm nativo.
    // O teste JVM cobre o tratamento de falhas usado por openLocalStorage; a preservacao
    // fisica do arquivo e dos registros requer um teste instrumentado com banco real.
    // A migracao configurada atualmente e no-op, conforme a decisao D02/D04.
    @Test
    fun `falha ao abrir armazenamento retorna falso e permite nova tentativa`() {
        assertFalse(tryOpenLocalStorage { throw IllegalStateException("schema ou chave invalida") })
        assertTrue(tryOpenLocalStorage { })
    }
}
