# CORREÇÕES IMPLEMENTADAS — CycleTrack

**Branch:** `fix/security-privacy-clinical-hardening`
**Data:** 1º de dezembro de 2026

Cada item lista: problema, evidência, arquivos alterados, solução, testes, riscos residuais.
Nenhum item é marcado como "resolvido" se depender de configuração externa não feita — ver
`PENDENCIAS_EXTERNAS.md` para esses casos.

---

## 1. Logs expondo dados pessoais/clínicos em build debug

**Problema:** `Timber.d()` logava o email da usuária em 3 pontos (`AuthViewModel`) e a
intenção reprodutiva (`goal`) + id do ciclo em 1 ponto (`OnboardingViewModel`). Embora Timber
só escreva em build DEBUG (sem árvore plantada em release — `CycleTrackApplication.kt:24-26`)
e não exista envio remoto de log (sem Sentry/Crashlytics ativo), isso é uma exposição evitável
em qualquer cenário de debug/QA com acesso a logcat.

**Evidência:** `AuthViewModel.kt` (linhas 62, 86, 123 antes da correção);
`OnboardingViewModel.kt` (linha 59 antes da correção).

**Solução:** Removido o conteúdo sensível das mensagens de log, mantendo apenas a confirmação
do evento (ex.: `"Sign-in realizado com sucesso"` em vez de incluir `${user.email}`).

**Arquivos alterados:**
- `presentation/viewmodel/AuthViewModel.kt`
- `presentation/viewmodel/OnboardingViewModel.kt`

**Testes:** Nenhum teste automatizado cobre conteúdo de log (não é prática comum); validado por
inspeção visual do diff.

**Risco residual:** nenhum identificado — mudança estritamente redutora de exposição.

---

## 2. `CycleDao.deleteCycle`/`hardDeleteCycle` eram funções vazias (bug real)

**Problema:** `deleteCycle(cycleId: String) {}` e `hardDeleteCycle(cycleId: String) {}` não
faziam nada — nenhuma exceção, nenhum efeito. Não há chamador hoje na UI (dead code), mas
qualquer fluxo futuro que confiasse nessas funções falharia silenciosamente, incluindo o
próprio fluxo de exclusão de dados que construímos nesta sessão.

**Evidência:** `data/local/realm/dao/CycleDao.kt:103,105` (antes da correção).

**Solução:** Implementadas de fato: `deleteCycle` faz soft-delete real (`deletedAt = now`),
`hardDeleteCycle` remove o registro do Realm (`deleteFromRealm()`). Adicionado também
`hardDeleteAllForUser(userId)` para a exclusão em massa.

**Arquivos alterados:** `data/local/realm/dao/CycleDao.kt`,
`domain/repository/CycleRepository.kt`, `data/repository/CycleRepositoryImpl.kt`.

**Testes:** Cobertura indireta via `DeleteAllUserDataUseCaseImplTest` (verifica que o
repositório é chamado); não há teste de DAO isolado no projeto (padrão já estabelecido —
repositórios são testados via mock do DAO, não o DAO em si contra uma instância real do Realm).

**Risco residual:** os demais métodos stub do mesmo arquivo (`getCyclesInRange`,
`getPredictedCycles`, `getCyclesNeedingSync`, `getCycleStats`, `hasCycleOnDate`,
`CycleRepositoryImpl.getCycles()` retornando `flowOf(emptyList())`) **não foram corrigidos** —
fora do escopo de segurança/privacidade desta sessão, documentado como dívida técnica
pré-existente em `PENDENCIAS_EXTERNAS.md`.

---

## 3. Exclusão de conta não removia nenhum dado clínico (o achado mais grave)

**Problema:** Não existia nenhum fluxo de "excluir minha conta/dados" na UI. A única função
relacionada, `FirebaseAuthRepository.deleteAccount()`, só removia o registro de autenticação
Firebase — todo o histórico de saúde (ciclos, sintomas, perfil clínico, medicações, métodos
contraceptivos, dor, atividade sexual, dados de parceiro) permanecia integralmente no Realm
local, mesmo após "excluir a conta". Além disso, o soft-delete usado em edições individuais
(`deletedAt`) nunca é expurgado — os bytes continuam no arquivo `.realm` para sempre.

**Evidência:** `data/remote/firebase/FirebaseAuthRepository.kt:111-122` (função
`deleteAccount`, sem nenhuma chamada a repositório de dados); ausência de qualquer tela
"excluir conta" em `presentation/ui/**` (busca textual sem resultados).

**Solução — exclusão física real implementada em cada camada:**

1. **DAOs** (`data/local/realm/dao/`): adicionado `hardDeleteAllForUser(userId)` (via
   `.findAll().deleteAllFromRealm()`, remoção física, não soft) em `CycleDao`, `SymptomDao`,
   `MedicationDao`, `ContraceptiveMethodDao`, `ContraceptiveEventDao`, `PartnerDao`. Adicionado
   `ClinicalProfileDao.hardDeleteProfile(userId)` (entidade não tinha NENHUM método de exclusão
   antes).
2. **Repositórios** (`domain/repository/*.kt` + `data/repository/*Impl.kt`): expostos os novos
   métodos dos DAOs através da interface pública de cada repositório
   (`CycleRepository.hardDeleteAllForUser`, `SymptomRepository.hardDeleteAllForUser`,
   `ClinicalRepository.hardDeleteAllForUser`, `ContraceptiveRepository.hardDeleteAllForUser`,
   `PartnerRepository.hardDeleteAllForUser`, `UserProfileRepository.hardDeleteProfile` — este
   último já existia no DAO mas não estava exposto pela interface, outro caso de dead code
   parcial).
3. **Caso de uso unificado** `domain/usecase/DeleteAllUserDataUseCase` +
   `domain/usecase/impl/DeleteAllUserDataUseCaseImpl`: orquestra a exclusão em todos os
   repositórios + a conta de autenticação. Cada etapa é tentada independentemente
   (best-effort) — se uma falhar, as demais ainda são executadas, para que uma falha isolada
   não deixe outros dados igualmente sensíveis intocados. O primeiro erro encontrado (se
   houver) é reportado ao final.
4. **UI** (`presentation/ui/profile/ProfileScreen.kt`): novo item "Excluir minha conta e meus
   dados" na seção de conta, com `AlertDialog` de confirmação explicando exatamente o que será
   excluído e que a ação não pode ser desfeita, antes de qualquer execução.
5. **ViewModel** (`presentation/viewmodel/AuthViewModel.kt`): novo método `deleteAllMyData()`,
   com estados de loading e erro próprios, chamando o caso de uso.
6. **DI** (`di/HiltModules.kt`): novo provider `provideDeleteAllUserDataUseCase`.
7. **i18n**: novas strings em `values/strings.xml` e `values-pt/strings.xml`
   (`profile_delete_data_*`, 7 chaves em cada idioma).

**Arquivos alterados (lista completa):**
- `data/local/realm/dao/CycleDao.kt`, `SymptomDao.kt`, `MedicationDao.kt`,
  `ContraceptiveMethodDao.kt`, `ContraceptiveEventDao.kt`, `PartnerDao.kt`,
  `ClinicalProfileDao.kt`
- `domain/repository/CycleRepository.kt`, `SymptomRepository.kt`, `ClinicalRepository.kt`,
  `ContraceptiveRepository.kt`, `PartnerRepository.kt`, `UserProfileRepository.kt`
- `data/repository/CycleRepositoryImpl.kt`, `SymptomRepositoryImpl.kt`,
  `ClinicalRepositoryImpl.kt`, `ContraceptiveRepositoryImpl.kt`, `PartnerRepositoryImpl.kt`,
  `UserProfileRepositoryImpl.kt`
- `domain/usecase/DeleteAllUserDataUseCase.kt` (novo)
- `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt` (novo)
- `di/HiltModules.kt`
- `presentation/viewmodel/AuthViewModel.kt`
- `presentation/ui/profile/ProfileScreen.kt`
- `app/src/main/res/values/strings.xml`, `values-pt/strings.xml`

**Testes:** `domain/usecase/impl/DeleteAllUserDataUseCaseImplTest.kt` (novo, 5 casos — os 3
originais + 2 adicionados após a correção da seção 6 abaixo: exclusão completa chama todos os
repositórios + conta; falha na exclusão da conta não impede que os dados clínicos já tenham
sido removidos antes; falha num repositório não impede a tentativa nos demais; erro é
sinalizado como "exige reautenticação" só quando apenas a conta falha; erro de dados clínicos
nunca é mascarado como pedido de re-login). **Resultado real da execução** (não presumido):
`BUILD SUCCESSFUL`, 46/46 testes passando (41 pré-existentes + 5 novos), 0 falhas, 0 erros —
ver `TESTES_EXECUTADOS.md` para o comando exato e evidência por timestamp.

**Correção adicional (revisão por advisor nesta sessão):** a primeira versão desta
implementação reportava qualquer falha na exclusão da conta Firebase com a mesma mensagem
genérica de erro — incluindo o caso comum em que o Firebase exige login recente
(`FirebaseAuthRecentLoginRequiredException`) antes de permitir excluir a conta. Como os dados
clínicos já tinham sido removidos nesse ponto, mostrar um erro genérico faria a usuária crer
que nada foi excluído, quando na verdade o histórico de saúde já havia sido apagado e só a
conta continuava ativa. Corrigido: nova exceção dedicada
`AccountDeletionRequiresReauthException` (`domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt`)
sinaliza esse caso especificamente; `AuthViewModel.deleteAllMyData` reconhece esse caso e
executa um sign-out real (não só mudança de estado local) para forçar novo login, com
mensagem explicando exatamente o que aconteceu (`profile_delete_data_reauth_required`).

**O que NÃO prometemos apagar (limite técnico, comunicado na UI):**
- Backups do Android (Auto Backup/Google Drive) já enviados antes da exclusão — fora do
  controle do app depois de feitos. O texto do diálogo de confirmação já avisa isso
  explicitamente (`profile_delete_data_dialog_message`).
- Qualquer cópia que a própria usuária tenha exportado manualmente (JSON/CSV) para fora do
  app — por definição, não está mais sob o controle do app depois de exportada.

**Risco residual:** nenhuma migração de dados é necessária (a correção só adiciona métodos,
não altera entidades existentes nem o schema do Realm).

---

## 4. Verificação de Billing — chaves de produção pendentes (não é bug de código)

**Problema confirmado:** `BillingManager.kt` já separa corretamente verificação de integridade
do APK (`isSigningCertificateTrusted()`) de validação de compra
(`verifyPurchaseSignature()`) — ver `DIAGNOSTICO_TECNICO.md` seção 3. O único problema real é
que `LICENSING_PUBLIC_KEY_BASE64` e `EXPECTED_SIGNING_CERT_SHA256` estão vazias, pulando ambas
as verificações.

**Decisão de arquitetura (documentada, não implementada como código novo):** não construir um
backend de validação neste momento. Justificativa completa em `DIAGNOSTICO_TECNICO.md` seção
3.4 — a defesa client-side (certificado APK + assinatura RSA da compra) é proporcional ao
estágio atual (app local-first, pré-lançamento, sem outra necessidade de backend). Preencher as
duas chaves (ação de configuração, requer acesso ao Play Console) já eleva a proteção ao nível
adequado.

**Esta correção não envolveu mudança de código** — é uma decisão arquitetural documentada +
uma pendência de configuração. Ver `PENDENCIAS_EXTERNAS.md`.

---

## 5. Disclaimers clínicos (ovulação, janela fértil, comparativo contraceptivo)

**Verificação (não é uma correção nova — já estava correto):** confirmado que
`home_predictions_disclaimer` ("Estimates based on your history. Not a contraceptive method
and does not replace medical advice.") já é renderizado na Home (`HomeScreen.kt:432`) logo
abaixo dos cards de ovulação/janela fértil, em PT-BR e en-US. Confirmado que o indicador de
confiança (`ovulation_confidence_no_data/initial/estimate`, baseado em `cycleCount`) já avisa
quando há poucos dados. Confirmado que `contraceptive_comparison_disclaimer` ("It does not
imply the method caused any symptom.") já é renderizado em `ContraceptiveScreen.kt:331` e
replicado no relatório PDF (`ClinicalReportFormatter.kt:242-246`,
`contraceptiveComparisonDisclaimer`).

**Nenhuma alteração de código foi necessária aqui** — os requisitos da seção 6 do pedido já
estavam implementados em sessões anteriores deste mesmo projeto, com texto adequado. Detalhe
completo da verificação em `DIAGNOSTICO_TECNICO.md`.

---

## 6. Regra de backup não excluía de fato o banco Realm nem a chave de criptografia

**Problema:** `data_extraction_rules.xml`/`backup_rules.xml` tinham o comentário "Exclui dados
sensíveis de saúde e credenciais", mas a regra excluía `sharedpref/secure_prefs.xml` — nome que
não corresponde a nenhum arquivo gerado pelo app (a chave do Realm fica em
`cycletrack_realm_key_prefs.xml`, ver `RealmEncryption.kt:16`) — e nunca excluía o arquivo do
banco Realm (`default.realm`, nome padrão já que `CycleTrackApplication.kt` não define
`.name()` customizado). Ou seja, a intenção documentada no comentário não correspondia ao
comportamento real da regra.

**Evidência:** `app/src/main/res/xml/data_extraction_rules.xml` e `backup_rules.xml` (antes da
correção) — `path="secure_prefs.xml"` sem arquivo correspondente; ausência de qualquer
`<exclude domain="file" path="default.realm" />`.

**Solução:** corrigido o nome do sharedpref excluído para o real
(`cycletrack_realm_key_prefs.xml`) e adicionada exclusão explícita do banco Realm
(`default.realm`, `default.realm.lock`, `default.realm.management/`) em `cloud-backup` e
`device-transfer`.

**Arquivos alterados:** `app/src/main/res/xml/data_extraction_rules.xml`,
`app/src/main/res/xml/backup_rules.xml`.

**Risco residual:** baixo mesmo antes da correção (a chave já é protegida pelo Android
Keystore, que a plataforma tipicamente não inclui em backup), mas a correção fecha a lacuna
também para `device-transfer`, onde o comportamento de proteção do Keystore varia mais entre
fabricantes.

---

## Resumo de arquivos novos criados nesta sessão

- `domain/usecase/DeleteAllUserDataUseCase.kt`
- `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt`
- `app/src/test/java/.../domain/usecase/impl/DeleteAllUserDataUseCaseImplTest.kt`
- `docs/audit/DIAGNOSTICO_TECNICO.md`
- `docs/audit/CORRECOES_IMPLEMENTADAS.md` (este arquivo)

## Resumo de arquivos modificados nesta sessão

Ver lista completa no item 3 acima, mais `AuthViewModel.kt` e `OnboardingViewModel.kt` (logs,
item 1).
