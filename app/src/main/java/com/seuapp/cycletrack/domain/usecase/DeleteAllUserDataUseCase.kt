package com.seuapp.cycletrack.domain.usecase

/**
 * Exclusão definitiva de todos os dados da usuária (ciclos, sintomas, perfil clínico,
 * medicações, métodos/eventos contraceptivos, gravidez, parceiro, perfil) + conta de
 * autenticação.
 *
 * Diferente do soft-delete usado nas telas de edição (que só oculta um registro individual
 * das consultas), esta operação remove os bytes do Realm (`deleteFromRealm`) — não há como
 * desfazer. Usada apenas pelo fluxo de "excluir minha conta e meus dados" (ver
 * `ProfileViewModel.deleteAllMyData`), sempre precedido de confirmação explícita na UI.
 *
 * Não remove: backups do sistema Android feitos antes da exclusão (fora do controle do app
 * depois de enviados), nem dados em serviços de terceiros que a usuária não configurou aqui.
 */
interface DeleteAllUserDataUseCase {
    suspend operator fun invoke(): Result<Unit>
}
