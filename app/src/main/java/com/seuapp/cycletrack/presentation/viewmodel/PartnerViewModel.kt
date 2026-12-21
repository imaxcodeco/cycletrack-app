package com.seuapp.cycletrack.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.model.PartnerConnection
import com.seuapp.cycletrack.domain.repository.PartnerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class PartnerViewModel @Inject constructor(
    private val partnerRepository: PartnerRepository,
    private val userSession: UserSession
) : ViewModel() {
    private val _partner = MutableStateFlow<PartnerConnection?>(null)
    val partner = _partner.asStateFlow()
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    init {
        loadPartner(userSession.currentUserId())
    }

    fun loadPartner(userId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _partner.value = partnerRepository.getActivePartner(userId)
            } catch (e: Exception) {
                Timber.e(e, "Error loading partner")
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Gera um convite local (sem backend real): cria uma conexao pendente
     * com um codigo de 6 digitos para compartilhar com o parceiro.
     *
     * Achado V11 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): startInvite
     * apaga qualquer conexão existente antes de criar a nova, numa única transação — um
     * toque duplo não deixa duas conexões para trás (a mais antiga "reaparecendo" depois
     * de desconectar a mais recente).
     */
    fun generateInvite() {
        viewModelScope.launch {
            try {
                val code = (100000..999999).random(Random).toString()
                val connection = PartnerConnection(
                    id = UUID.randomUUID().toString(),
                    userId = userSession.currentUserId(),
                    inviteCode = code,
                    status = PartnerConnection.STATUS_PENDING
                )
                partnerRepository.startInvite(connection)
                _partner.value = connection
            } catch (e: Exception) {
                Timber.e(e, "Error generating invite")
            }
        }
    }

    /**
     * Simula a aceitacao do convite pelo parceiro (nao ha segundo
     * dispositivo real nesta sessao de testes).
     */
    fun simulatePartnerAccepted(partnerName: String) {
        viewModelScope.launch {
            try {
                val current = _partner.value ?: return@launch
                val updated = current.copy(
                    partnerId = UUID.randomUUID().toString(),
                    partnerName = partnerName.ifBlank { "Seu parceiro" },
                    status = PartnerConnection.STATUS_CONNECTED,
                    shareLevel = "cycle_summary"
                )
                partnerRepository.upsertPartner(updated)
                _partner.value = updated
            } catch (e: Exception) {
                Timber.e(e, "Error simulating partner connection")
            }
        }
    }

    /** Achado V11: remove TODAS as conexões da usuária, não só a exibida — uma duplicata
     * esquecida não pode "reaparecer" como parceiro ativo depois disso. */
    fun disconnect() {
        if (_partner.value == null) return
        viewModelScope.launch {
            try {
                partnerRepository.hardDeleteAllForUser(userSession.currentUserId())
                _partner.value = null
            } catch (e: Exception) {
                Timber.e(e, "Error disconnecting partner")
            }
        }
    }
}
