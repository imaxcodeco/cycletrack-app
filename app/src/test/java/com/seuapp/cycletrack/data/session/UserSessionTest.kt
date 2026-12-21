package com.seuapp.cycletrack.data.session

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Valida a propriedade central do bloqueio de escrita (achado A01/A04 da auditoria,
 * docs/reviews/2026-12-18-codex-full-audit.md): um UID bloqueado não deve mais poder
 * gravar, mas um UID comum (nunca bloqueado, ou desbloqueado após login) deve continuar
 * gravando normalmente — o modo de falha de "bloquear demais" é perda silenciosa de dados
 * de saúde, por isso os dois lados da propriedade são testados.
 */
class UserSessionTest {

    private val firebaseAuth = mockk<FirebaseAuth>()
    private val userSession = UserSession(firebaseAuth)

    @Test
    fun `uid nunca bloqueado nao esta bloqueado`() {
        assertFalse(userSession.isWriteBlocked("user_123"))
    }

    @Test
    fun `blockWrites bloqueia apenas o uid informado`() {
        userSession.blockWrites("user_a")

        assertTrue(userSession.isWriteBlocked("user_a"))
        assertFalse(userSession.isWriteBlocked("user_b"))
    }

    @Test
    fun `unblockWrites desfaz o bloqueio do mesmo uid`() {
        userSession.blockWrites("user_a")
        userSession.unblockWrites("user_a")

        assertFalse(userSession.isWriteBlocked("user_a"))
    }

    @Test
    fun `fallback anonimo nasce bloqueado e nao se repete entre chamadas`() {
        every { firebaseAuth.currentUser } returns null

        val first = userSession.currentUserId()
        val second = userSession.currentUserId()

        assertTrue(userSession.isWriteBlocked(first))
        assertEquals(first, second)
    }

    @Test
    fun `uid autenticado nao fica bloqueado por padrao`() {
        val firebaseUser = mockk<FirebaseUser>()
        every { firebaseUser.uid } returns "user_real"
        every { firebaseAuth.currentUser } returns firebaseUser

        assertEquals("user_real", userSession.currentUserId())
        assertFalse(userSession.isWriteBlocked("user_real"))
    }
}
