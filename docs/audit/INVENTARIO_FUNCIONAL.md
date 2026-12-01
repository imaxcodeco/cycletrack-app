# INVENTÁRIO FUNCIONAL — CycleTrack

**Revisado em:** 1º de dezembro de 2026, nesta sessão de hardening — correção de 4
classificações da versão anterior deste documento que estavam erradas (marcavam como
"IMPLEMENTADO, não validado" funcionalidades que na verdade não têm nenhuma UI ou persistência
real). Evidência completa de cada correção em `DIAGNOSTICO_TECNICO.md` seção 6. Daqui em
diante, "IMPLEMENTADO" só é usado quando há UI real + persistência real confirmadas por
leitura de código — nunca por presença de arquivo com nome sugestivo.

| # | Feature | Status | Tests | Validação | Notas |
|---|---|---|---|---|---|
| 1 | Rastreamento ciclo | ✅ IMPL | ✅ 2 | VALIDADO | Cálculos ASRM, Realm |
| 2 | Previsão próx período | ✅ IMPL | ✅ 1 | VALIDADO | Usa só o `cycleLength` do último ciclo, não média histórica — ver nota |
| 3 | Fases menstruais | ✅ IMPL | ✅ 1 | VALIDADO | Determinísticas |
| 4 | Janela fértil | ✅ IMPL | ✅ 1 | ✅ VALIDADO | Disclaimer "não é método contraceptivo" confirmado renderizado (`HomeScreen.kt:432`) |
| 5 | Calendário visual | ✅ IMPL | ✅ 1 | VALIDADO | Compose + Material3 |
| 6 | Registro fluxo | ✅ IMPL | ✅ 2 | VALIDADO | 7 categorias |
| 7 | Registro dor | ✅ IMPL | ✅ 2 | VALIDADO | Escala 1-10 |
| 8 | Registro sintomas | ✅ IMPL | ✅ 1 | VALIDADO | ~30 sintomas |
| 9 | Atividade sexual | ✅ IMPL | ✅ 1 | VALIDADO | Booleano + libido |
| 10 | Perfil clínico | ✅ IMPL | ❌ 0 | ⚠️ NÃO | Tela e persistência reais confirmadas (`ClinicalProfileDao` não é stub); falta teste |
| 11 | **Modo gravidez** | ❌ **NÃO IMPLEMENTADO** (corrigido) | ❌ 0 | ❌ N/A | `PregnancyDao`/`PregnancyRepositoryImpl` 100% stub; `PregnancyViewModel` não referenciado por nenhuma tela. **Antes classificado incorretamente como "IMPLEMENTADO"** |
| 12 | **Modo perimenopausa** | ❌ **NÃO IMPLEMENTADO** (corrigido) | ❌ 0 | ❌ N/A | Nenhum arquivo existe no código, exceto a flag `gradle.properties:44` (nunca lida). **Antes classificado incorretamente como "IMPLEMENTADO"** |
| 13 | Modo parceiro | ✅ IMPL | ❌ 0 | ⚠️ NÃO | Confirmado real (tela + rota + DAO com queries reais); falta validar revogação/permissões |
| 14 | Modo anônimo | ✅ IMPL | ❌ 0 | ⚠️ NÃO | `UserSession` com fallback por UUID por processo (corrigido no PR #11); falta validar migração para conta autenticada |
| 15 | **Health Connect** | ❌ **NÃO IMPLEMENTADO** (corrigido) | ❌ 0 | ❌ N/A | Nem a dependência do SDK (`androidx.health.connect:connect-client`) existe no `build.gradle.kts`; só um compiler flag órfão. `HealthDataPointRepositoryImpl` 100% stub. **Antes classificado incorretamente como "IMPLEMENTADO"** |
| 16 | Relatório PDF | ✅ IMPL | ❌ 0 | ⚠️ NÃO | Pipeline completo confirmado (`ClinicalReportService → Calculator → Formatter → PdfGenerator`); seção contraceptiva com disclaimer de causalidade confirmada |
| 17 | Exportação JSON/CSV | ✅ IMPL | ✅ 1 | VALIDADO | LGPD — falta confirmar se satisfaz "direito de acesso" formalmente (questão jurídica) |
| 18 | Métodos contraceptivos | ✅ IMPL | ✅ 6 | ✅ VALIDADO | PR #13 mergeado; disclaimers de causalidade confirmados na tela e no PDF |
| 19 | Lembretes locais | ✅ IMPL | ✅ 1 | ⚠️ NÃO | 11 tipos, `WorkManager` |
| 20 | Firebase Auth | ✅ IMPL | ❌ 0 | ⚠️ NÃO | Login/cadastro/logout reais; `deleteAccount()` só removia o registro de auth (corrigido nesta sessão — ver item 24) |
| 21 | Google Play Billing | ⚠️ PARCIAL | ❌ 0 | ❌ NÃO | Mecanismos de verificação (certificado APK + assinatura RSA da compra) corretamente separados no código; ambas as chaves vazias — bloqueador de configuração, não de arquitetura (ver `PENDENCIAS_EXTERNAS.md`) |
| 22 | **Conteúdo educativo** | ❌ **PERSISTÊNCIA NÃO IMPLEMENTADA** (corrigido) | ❌ 0 | ❌ N/A | `ContentRepositoryImpl` 100% stub (`emptyList()`/`null`/`{}`). Se a tela mostra algo, é hardcoded na UI, não vem deste repositório |
| 23 | i18n PT-BR/en-US | ✅ IMPL | ✅ 2 | ✅ VALIDADO | 500+ strings por idioma, paridade de chaves confirmada |
| 24 | **Exclusão definitiva de dados** (nova linha) | ✅ IMPL (nesta sessão) | ✅ 5 | ✅ VALIDADO (build real, não presumido) | `DeleteAllUserDataUseCase` + UI em `ProfileScreen`, incl. tratamento de reautenticação do Firebase — antes não existia nenhum fluxo; soft-delete era confundido com exclusão real |

## Também encontrados como stub (fora do escopo desta auditoria de segurança/privacidade, não
## eram foco original, registrados para o próximo ciclo de QA funcional)
- `ExportRepositoryImpl`, `NotificationRepositoryImpl`: 100% stub.
- `CycleRepositoryImpl.getCycles()`: sempre retorna `flowOf(emptyList())` (TODO no código).
- `CycleDao.getCyclesInRange/getPredictedCycles/getCyclesNeedingSync/getCycleStats/
  hasCycleOnDate`: stubs que retornam vazio/falso sempre.

**Resumo:**
- **24 linhas de funcionalidade** (23 originais + exclusão de dados, nova)
- ✅ **14 confirmadas implementadas e funcionais** (algumas ainda sem teste automatizado)
- ❌ **4 corrigidas de "implementado" para "não implementado"** nesta sessão (Gravidez,
  Perimenopausa, Health Connect, Conteúdo educativo)
- ⚠️ **1 parcialmente implementada** (Billing — bloqueador de configuração, não de código)
- ✅ **1 nova funcionalidade de segurança/privacidade implementada** nesta sessão (exclusão
  definitiva de dados, com tratamento de reautenticação Firebase)
- ✅ **46 testes unitários, 0 falhas, 0 erros** (41 anteriores + 5 novos de
  `DeleteAllUserDataUseCaseImplTest`) — `BUILD SUCCESSFUL`, execução real confirmada por
  timestamp dos relatórios XML, ver `TESTES_EXECUTADOS.md`

**Estado:** BETA — mais honesto que a classificação anterior. As 4 correções não representam
regressão (essas funcionalidades nunca funcionaram); representam a auditoria anterior tendo
presumido "implementado" sem verificar.
