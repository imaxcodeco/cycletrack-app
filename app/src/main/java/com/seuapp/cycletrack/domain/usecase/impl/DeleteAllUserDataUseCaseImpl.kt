package com.seuapp.cycletrack.domain.usecase.impl

import com.seuapp.cycletrack.data.session.UserSession
import com.seuapp.cycletrack.domain.repository.AuthRepository
import com.seuapp.cycletrack.domain.repository.ClinicalRepository
import com.seuapp.cycletrack.domain.repository.ContraceptiveRepository
import com.seuapp.cycletrack.domain.repository.CycleRepository
import com.seuapp.cycletrack.domain.repository.PartnerRepository
import com.seuapp.cycletrack.domain.repository.PregnancyRepository
import com.seuapp.cycletrack.domain.repository.SymptomRepository
import com.seuapp.cycletrack.domain.repository.UserProfileRepository
import com.seuapp.cycletrack.domain.usecase.DeleteAllUserDataUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Os dados clínicos (Realm) já foram excluídos com sucesso quando esta exceção é lançada —
 * só a exclusão da CONTA de autenticação falhou (ex.: Firebase exige login recente antes de
 * excluir uma conta, [com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException]).
 * A UI deve comunicar isso de forma diferente de uma falha total, para não sugerir à usuária
 * que nada foi excluído quando na verdade o histórico de saúde já foi removido.
 */
class AccountDeletionRequiresReauthException(cause: Throwable) : Exception(cause)

class DeleteAllUserDataUseCaseImpl @Inject constructor(
    private val cycleRepository: CycleRepository,
    private val symptomRepository: SymptomRepository,
    private val clinicalRepository: ClinicalRepository,
    private val contraceptiveRepository: ContraceptiveRepository,
    private val pregnancyRepository: PregnancyRepository,
    private val partnerRepository: PartnerRepository,
    private val userProfileRepository: UserProfileRepository,
    private val authRepository: AuthRepository,
    private val userSession: UserSession,
) : DeleteAllUserDataUseCase {

    override suspend fun invoke(): Result<Unit> {
        val userId = userSession.currentUserId()

        // Cada passo é tentado independentemente (best-effort): se um repositório falhar,
        // os demais ainda são tentados, para que uma única falha não deixe outros dados
        // clínicos igualmente sensíveis intocados. O primeiro erro encontrado é reportado
        // ao final, mas só depois de tentar todos os passos.
        var firstError: Exception? = null

        suspend fun runStep(step: String, block: suspend () -> Unit) {
            try {
                block()
            } catch (e: Exception) {
                Timber.e(e, "Erro ao excluir dados ($step)")
                if (firstError == null) firstError = e
            }
        }

        runStep("ciclos") { cycleRepository.hardDeleteAllForUser(userId) }
        runStep("sintomas") { symptomRepository.hardDeleteAllForUser(userId) }
        runStep("perfil clínico/medicações") { clinicalRepository.hardDeleteAllForUser(userId) }
        runStep("contraceptivos") { contraceptiveRepository.hardDeleteAllForUser(userId) }
        runStep("gravidez") { pregnancyRepository.hardDeleteAllForUser(userId) }
        runStep("parceiro") { partnerRepository.hardDeleteAllForUser(userId) }
        runStep("perfil de usuária") { userProfileRepository.hardDeleteProfile(userId) }

        // Se algum passo de dados clínicos já falhou, a conta nem é tentada: o erro
        // reportado deve ser o da exclusão de dados, não um erro de autenticação que
        // mascararia o problema real.
        val dataDeletionFailed = firstError != null

        // Conta de autenticação por último: os dados clínicos (mais sensíveis sob a LGPD)
        // já foram removidos nas tentativas acima, mesmo que esta etapa final falhe. O
        // Firebase pode exigir login recente para excluir a conta
        // (FirebaseAuthRecentLoginRequiredException) — nesse caso os dados já se foram, mas
        // a conta continua ativa, o que precisa ficar claro para a usuária.
        try {
            authRepository.deleteAccount().getOrThrow()
        } catch (e: Exception) {
            Timber.e(e, "Erro ao excluir dados (conta de autenticação)")
            if (!dataDeletionFailed) {
                firstError = AccountDeletionRequiresReauthException(e)
            } else if (firstError == null) {
                firstError = e
            }
        }

        return firstError?.let { Result.failure(it) } ?: Result.success(Unit)
    }
}
