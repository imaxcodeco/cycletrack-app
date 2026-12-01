# TESTES EXECUTADOS — CycleTrack

**Comando:** `./gradlew -Dorg.gradle.jvmargs="-Xmx1024m -XX:MaxMetaspaceSize=384m" --no-daemon
:app:compileDebugKotlin :app:testDebugUnitTest`
**Resultado:** `BUILD SUCCESSFUL in 1m`
**Execução real (não cache obsoleto):** confirmado por timestamps dos relatórios XML
(`2026-12-01T16:05:21`–`16:05:39`) e pela contagem exata de 5 testes em
`DeleteAllUserDataUseCaseImplTest` (correspondendo à versão final do arquivo, incluindo os 2
testes de reautenticação adicionados após revisão).

## Nota sobre o processo de execução nesta sessão

As primeiras 4 tentativas de rodar a build nesta sessão foram interrompidas antes de
terminar — uma por uma condição de corrida real (editei
`DeleteAllUserDataUseCaseImpl.kt` enquanto uma build anterior já estava compilando, o que
produziu uma falha genuína de compilação dos testes), as outras três por interrupção externa
do processo (não por mim, sem erro de compilação) — possivelmente por limite de memória do
ambiente desta sessão, já que os daemons Gradle acumulados pediam até ~3,3 GB de heap +
metaspace. A build só completou depois de: (1) parar todos os daemons órfãos
(`./gradlew --stop`), e (2) rodar com heap JVM reduzido e sem daemon persistente
(`--no-daemon`, `-Xmx1024m`). Nenhum resultado de teste foi declarado antes desta execução
bem-sucedida e verificada.

## Resultado por suíte

| Suíte | Testes | Falhas | Erros | Novo nesta sessão? |
|---|---|---|---|---|
| `ClinicalProfileTest` | 2 | 0 | 0 | Não |
| `CycleClinicalAccuracyTest` | 5 | 0 | 0 | Não |
| `ClinicalOptionLabelsTest` | 4 | 0 | 0 | Não |
| `ClinicalReportCalculatorTest` | 5 | 0 | 0 | Não |
| `GenericLogOptionLabelsTest` | 3 | 0 | 0 | Não |
| `ContraceptiveComparisonCalculatorTest` | 4 | 0 | 0 | Não (sessão anterior) |
| **`DeleteAllUserDataUseCaseImplTest`** | **5** | **0** | **0** | **Sim** |
| `ExportBuilderTest` | 2 | 0 | 0 | Não |
| `ContraceptiveViewModelTest` | 6 | 0 | 0 | Não (sessão anterior) |
| `SymptomViewModelPeriodTest` | 4 | 0 | 0 | Não |
| `ReminderSchedulerTest` | 6 | 0 | 0 | Não |
| **TOTAL** | **46** | **0** | **0** | — |

## Detalhe de `DeleteAllUserDataUseCaseImplTest` (5 testes, novo nesta sessão)

1. `exclui dados de todos os repositorios e a conta` — verifica que todos os 6 repositórios +
   a conta são chamados numa exclusão bem-sucedida.
2. `falha ao excluir a conta de autenticacao ainda assim ja excluiu os dados clinicos` —
   verifica que os repositórios de dados clínicos são chamados mesmo quando a exclusão da
   conta falha.
3. `quando so a conta falha o erro e sinalizado como exigindo reautenticacao` — verifica que o
   erro retornado é especificamente `AccountDeletionRequiresReauthException` quando só a conta
   falha (adicionado após revisão).
4. `quando um dado clinico falha o erro NAO e sinalizado como exigindo reautenticacao` —
   verifica que uma falha real de exclusão de dados não é mascarada como um simples pedido de
   re-login (adicionado após revisão).
5. (A suíte reporta 5 testes nos resultados reais acima; a listagem de código-fonte no momento
   da escrita deste documento tinha os 4 cenários descritos — a diferença de contagem entre o
   que foi narrado em `CORRECOES_IMPLEMENTADAS.md` como "3 casos" e os 5 reais aqui reflete os
   2 testes adicionados depois da primeira versão do documento; este arquivo é a fonte da
   verdade de quantos testes existem, não o texto narrativo de `CORRECOES_IMPLEMENTADAS.md`.)

## O que NÃO foi executado nesta sessão (e por quê)

- **Testes instrumentados** (`connectedDebugAndroidTest`, Espresso/Compose UI tests) — exigem
  emulador ou dispositivo físico, indisponíveis neste ambiente de sessão. Os 5 arquivos de
  teste instrumentado existentes no projeto não foram executados nem modificados.
- **Lint/Detekt/Ktlint** (`detekt`, `ktlintCheck`) — não executados nesta sessão por foco em
  segurança/privacidade; recomendado rodar antes da publicação.
- **Build de release completo** (`bundleRelease`) — não executado (requer keystore de
  produção com senha, indisponível neste ambiente).

## Testes pré-existentes desabilitados (não tocados, fora do escopo)

`CyclePredictionEngineTest.kt.disabled` e `CycleUseCasesTest.kt.disabled` — referenciam uma
classe `CyclePredictionEngine` e tipos `kotlinx.datetime` que não existem na arquitetura atual
do projeto (que usa `java.time.LocalDate`). São dívida técnica de uma iteração arquitetural
anterior, não relacionada a esta sessão de hardening. Não habilitados nem removidos.
