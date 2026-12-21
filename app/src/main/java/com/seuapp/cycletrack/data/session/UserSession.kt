package com.seuapp.cycletrack.data.session

import com.google.firebase.auth.FirebaseAuth
import timber.log.Timber
import java.util.Collections
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fonte única do identificador do usuário autenticado.
 *
 * Todos os dados locais (ciclos, sintomas, perfil, parceiro) são particionados por este
 * id. Antes, um id fixo ("user_123") era usado em todo o app, de modo que contas
 * diferentes no mesmo aparelho compartilhavam os mesmos dados de saúde — uma falha de
 * privacidade. Agora o id é o UID do Firebase do usuário logado.
 *
 * As telas de dados ficam atrás do gate de login (ver CycleTrackApp), então
 * [currentUserId] retorna o UID real na imensa maioria das chamadas. O fallback só
 * ocorreria numa corrida de borda (ex.: uma coroutine iniciada um instante antes do
 * gate resolver) e é gerado por processo — nunca um literal fixo — para que, mesmo
 * nesse cenário, duas sessões diferentes não acabem compartilhando a mesma partição
 * de dados (a mesma falha que o id fixo antigo causava).
 */
@Singleton
class UserSession @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) {
    // Achado A04 da auditoria: nasce bloqueado para escrita — uma chamada sem usuária
    // autenticada não deve conseguir criar um registro "órfão" de sessão (associado a um id
    // que nunca mais poderá ser alcançado por login, histórico ou exclusão por UID). Leituras
    // continuam funcionando (telas simplesmente voltam vazias); gravações viram no-op
    // logado pelos DAOs, em vez de dado fantasma.
    private val fallbackSessionId by lazy {
        "anonymous-${UUID.randomUUID()}".also { blockedUserIds.add(it) }
    }

    // UIDs em exclusão/excluídos ou que já fizeram logout nesta sessão do processo (achado
    // A01 da auditoria, docs/reviews/2026-12-18-codex-full-audit.md). Uma coroutine de
    // gravação iniciada antes da exclusão/logout pode retomar depois e ressuscitar dados já
    // removidos; os DAOs consultam isWriteBlocked antes de gravar para fechar essa corrida.
    // É um conjunto por processo (não precisa sobreviver a restart: dados já excluídos no
    // Realm não voltam a existir sozinhos depois que o processo reinicia).
    private val blockedUserIds = Collections.synchronizedSet(mutableSetOf<String>())

    fun blockWrites(userId: String) {
        blockedUserIds.add(userId)
    }

    /** Chamado após login/signup bem-sucedido: um logout normal não deve bloquear
     * permanentemente a mesma conta ao fazer login de novo mais tarde no mesmo processo. */
    fun unblockWrites(userId: String) {
        blockedUserIds.remove(userId)
    }

    fun isWriteBlocked(userId: String): Boolean = userId in blockedUserIds

    fun currentUserId(): String {
        val uid = authenticatedUserId()
        if (uid != null) return uid
        Timber.w("currentUserId() chamado sem usuário autenticado — usando id de sessão de fallback")
        return fallbackSessionId
    }

    fun authenticatedUserId(): String? = firebaseAuth.currentUser?.uid

    /** Nome do usuário autenticado (definido no cadastro), ou null se indisponível. */
    fun currentUserName(): String? = firebaseAuth.currentUser?.displayName?.takeIf { it.isNotBlank() }

    /** E-mail do usuário autenticado, ou null se indisponível. */
    fun currentUserEmail(): String? = firebaseAuth.currentUser?.email?.takeIf { it.isNotBlank() }
}
