package com.seuapp.cycletrack.data.session

import com.google.firebase.auth.FirebaseAuth
import timber.log.Timber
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
    private val fallbackSessionId by lazy { "anonymous-${UUID.randomUUID()}" }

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
