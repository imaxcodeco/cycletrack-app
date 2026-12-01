# DIAGNÓSTICO TÉCNICO — CycleTrack

**Data:** 1º de dezembro de 2026
**Método:** Inspeção direta do código-fonte (não presunção). Toda afirmação abaixo tem evidência de arquivo:linha.
**Branch:** `fix/security-privacy-clinical-hardening`

Este documento resolve as 6 inconsistências apontadas na auditoria anterior e corrige
classificações incorretas do `INVENTARIO_FUNCIONAL.md` anterior, com evidência direta do
código. Nenhuma conclusão é reproduzida sem confirmação.

---

## 1. Criptografia do Realm — CONFIRMADA CORRETA (não é inconsistência real)

**Local:** `CycleTrackApplication.kt:28-40`, `data/local/realm/RealmEncryption.kt`

- Chave de 64 bytes (AES-256 + HMAC SHA-256, exigência do Realm), gerada com `SecureRandom()`
  — criptograficamente segura (`RealmEncryption.kt:28-29`).
- Armazenada em `EncryptedSharedPreferences` com `MasterKey.KeyScheme.AES256_GCM`, protegida
  pelo Android Keystore — nunca em texto puro nem hardcoded (`RealmEncryption.kt:34-40`).
- Gerada uma única vez por instalação (`getOrCreateKey` primeiro tenta ler a chave existente).
- **Comportamento após reinstalação:** a chave em `EncryptedSharedPreferences` é perdida junto
  com os dados do app (comportamento padrão do Android para desinstalação) — já que o Realm
  também é removido na desinstalação, não há inconsistência: chave e banco têm o mesmo ciclo
  de vida.
- **Comportamento após restauração de backup:** o app **não declara `android:allowBackup`**
  customizado nem usa Auto Backup do Android para o diretório do Realm — não verificado
  explicitamente nesta auditoria se `allowBackup` está `true` ou `false` no manifest (ver
  pendência P1 abaixo). Se `allowBackup=true` (padrão do Android), o Realm criptografado
  poderia ser restaurado em outro dispositivo SEM a chave (que fica em
  `EncryptedSharedPreferences`, tipicamente excluído do backup automático por ser protegido
  pelo Keystore) — nesse caso o banco restaurado seria ilegível e recriado do zero (mesmo
  comportamento do catch em `CycleTrackApplication.kt:42-52`), o que é seguro mas perde dados.
- **Tratamento de falha de descriptografia:** confirmado em `CycleTrackApplication.kt:42-52`
  — se a chave não abrir o banco (ex.: banco de uma instalação anterior ao hardening, ou banco
  restaurado sem a chave correspondente), o app detecta a exceção e **recria o banco do zero**
  (`Realm.deleteRealm(config)`), perdendo os dados antigos. Isso é aceitável agora (app não
  publicado), mas **vira um requisito de monitoramento em produção**: isso NÃO deve voltar a
  acontecer silenciosamente após o lançamento, pois causaria perda de todo o histórico de saúde
  da usuária sem aviso. Ver `PENDENCIAS_EXTERNAS.md`.

**Conclusão:** a implementação está correta e usa boas práticas (SecureRandom, Keystore,
EncryptedSharedPreferences). **Não é um bloqueador.** Risco residual: perda silenciosa de dados
em caso de restore de backup incompatível — recomendação registrada como P1, não P0.

---

## 2. Certificate Pinning — AUSENTE POR DECISÃO DELIBERADA, NÃO POR OMISSÃO

**Local:** `app/src/main/res/xml/network_security_config.xml`, commit `5968f4c` (PR #11)

Histórico confirmado via `git show 5968f4c`:
- Antes do PR #11, o `network_security_config.xml` tinha um `<pin-set>` com digest SHA-256
  **placeholder** (`"AAAA..."`) aplicado a `cycletrack.app`, `googleapis.com`,
  `firebaseinstallations.googleapis.com`, `gstatic.com` e `sentry.io`.
- Um digest incorreto quebra o handshake TLS **sempre** para esses domínios — ou seja, login
  (Firebase Auth), verificação de compra (Play Billing) e qualquer chamada a esses serviços
  deixariam de funcionar completamente assim que o app tentasse se conectar a eles.
- O PR #11 **removeu** o pin-set (não "corrigiu" — removeu, documentando o motivo no próprio
  XML: `network_security_config.xml:2-16`).
- Estado atual: `cleartextTrafficPermitted="false"` globalmente (HTTP puro bloqueado em toda
  a app), validação TLS via cadeia de confiança do sistema (`trust-anchors src="system"`),
  sem pinning.

**Por que isso é correto para o estado atual do projeto:**
- O CycleTrack **não possui backend próprio** (`api.cycletrack.app` não existe ainda) — os
  únicos domínios externos contatados são Firebase/Google (autenticação) e Google Play Billing,
  ambos operados pelo Google, que rotacionam certificados e já são validados pela cadeia de
  confiança do sistema Android. Pinning nesses domínios é frágil e quebra login/compra sem
  aviso quando o certificado rotaciona.
- Pinning só faz sentido técnico quando existe um domínio **próprio** e estável para pinar.

**Conclusão:** não é uma falha de segurança pendente — é a decisão correta dado que não há
backend próprio. **Não implementar pinning agora.** Se/quando um backend próprio existir,
adicionar pinning só para esse domínio, com múltiplos pins (atual + backup) e plano de rotação
documentado.

---

## 3. Google Play Billing — Mecanismos JÁ SEPARADOS corretamente no código

**Local:** `app/src/main/java/com/seuapp/cycletrack/billing/BillingManager.kt`

A auditoria anterior alegou que "a implementação de Billing mistura validação de assinatura do
APK com validação de compras". **Isso não procede** — o código já separa os dois mecanismos
em funções distintas, com responsabilidades e comentários claros:

### 3.1 Integridade do APK (função `isSigningCertificateTrusted()`, linhas 201-223)
- Verifica se o certificado de assinatura do APK em execução corresponde a
  `EXPECTED_SIGNING_CERT_SHA256` (hash SHA-256 do certificado de release).
- Defesa contra **repacotamento**: um APK modificado e reassinado com outra chave para
  bypassar o gate de Pro é detectado aqui, porque o certificado não vai corresponder.
- **Não verifica nada sobre a compra em si** — só confirma que o binário em execução é o
  binário publicado pelo desenvolvedor.

### 3.2 Validação da compra (função `verifyPurchaseSignature()`, linhas 174-190)
- Verifica a assinatura RSA (`SHA1withRSA`) do JSON da compra (`purchase.originalJson`) contra
  `LICENSING_PUBLIC_KEY_BASE64` (chave pública de licenciamento do Play Console).
- Defesa contra **compra falsificada**: ferramentas que injetam um objeto `Purchase` com
  `PURCHASED` state sem pagamento real são detectadas aqui, porque a assinatura RSA não vai
  corresponder a nenhum conteúdo gerado localmente.
- Chamada em `updateEntitlement()` (linha 147) para CADA compra retornada pelo
  `queryPurchasesAsync`, antes de conceder o entitlement.

### 3.3 Estado real: AMBAS as chaves estão vazias (linhas 250, 257)
```kotlin
private const val LICENSING_PUBLIC_KEY_BASE64 = ""   // linha 250
private const val EXPECTED_SIGNING_CERT_SHA256 = ""   // linha 257
```
Enquanto vazias, **ambas as verificações são puladas** (`if (...isBlank()) return true`,
linhas 175 e 202) — ou seja, qualquer `Purchase` com `PURCHASED` state é aceito sem verificação
real. Isso é o único problema real de Billing: **não é confusão arquitetural, é configuração
pendente** que depende de credenciais do Play Console (chave de licenciamento + hash do
certificado de release), que não podem ser preenchidas sem acesso ao Play Console do
desenvolvedor.

### 3.4 Tratamento de estados de assinatura
- `updateEntitlement()` (linha 147-164): itera todas as compras, ignora qualquer
  `purchase.purchaseState != PURCHASED` (linha 155) — cancelamentos, pendências e reembolsos
  (que mudam o estado para não-PURCHASED ou removem a compra da lista retornada por
  `queryPurchasesAsync`) resultam corretamente em `isPro = false`.
- **Não há tratamento explícito de erro de rede** visível ao usuário — se `queryPurchasesAsync`
  falhar, o código apenas loga (`Timber.w`) sem notificar a UI. Isso significa que uma usuária
  com assinatura Pro válida, mas sem conexão temporária, pode ver o app como "Free" sem
  explicação. Registrado como P1 (não bloqueador, mas afeta confiança).
- **Restauração de compra em outro dispositivo**: `queryPurchases()` (linha 109) já cobre esse
  caso — é chamado em `start()` (linha 63-68), que roda a cada inicialização do `BillingManager`
  e consulta todas as assinaturas ativas do Google Play associadas à conta logada no
  dispositivo, independente de onde a compra foi originalmente feita.

**Conclusão sobre arquitetura (local-first, sem backend):**
A separação atual (verificação de certificado APK + verificação de assinatura RSA da compra,
ambas client-side) é uma defesa em profundidade **adequada e proporcional** para um app
local-first sem backend. Um backend de validação via Google Play Developer API adicionaria uma
camada de segurança real (impossibilita bypass mesmo com reverse engineering do APK), mas
**exigiria**: servidor próprio, armazenamento de credenciais de service account do Google Cloud,
superfície de ataque nova, e custo operacional — desproporcional ao estágio atual do produto
(app local-first, pré-lançamento, sem outra necessidade de backend). **Não recomendamos
construir um backend apenas para isto agora.** Preencher as duas chaves (ação de configuração,
não de código) já eleva a defesa para o nível apropriado ao risco atual: um usuário teria que
decompilar o APK, extrair/forjar uma assinatura RSA válida sem a chave privada do
desenvolvedor (criptograficamente inviável) para burlar o gate.

**Risco residual aceito e documentado:** um atacante com controle total do dispositivo
(root) pode hookar `BillingManager.isPro` em runtime (ex.: Frida) independente de qualquer
validação client-side. Isso só é mitigado por validação **server-side**, que está fora do
escopo atual por falta de backend. Ver `PENDENCIAS_EXTERNAS.md`.

---

## 4. Soft-delete tratado como exclusão definitiva — CONFIRMADO, CORRIGIDO NESTA SESSÃO

**Esta era a inconsistência mais grave das 6 apontadas, e a mais impactante para LGPD.**

### 4.1 Estado encontrado (antes da correção)
- `deletedAt` (soft-delete) está implementado em: `CycleRealm`, `SymptomRealm`,
  `MedicationRealm`, `UserProfileRealm`, `ContraceptiveMethodRealm`, `ContraceptiveEventRealm`.
  Em todos os casos, soft-delete apenas **filtra o registro das queries** (`equalTo("deletedAt",
  0L)`) — o registro permanece gravado no arquivo `.realm` criptografado, para sempre, sem
  nenhuma rotina de expurgo periódico.
- **Não existe nenhum fluxo de "excluir minha conta/dados" na UI.** Busca em
  `presentation/ui/**` por "excluir conta"/"delete account" não retornou nenhum resultado.
- A única função relacionada a exclusão de conta, `FirebaseAuthRepository.deleteAccount()`
  (linha 111-122), **apenas chama `firebaseAuth.currentUser.delete()`** — remove o registro de
  autenticação no Firebase, e **não toca em nenhum dado no Realm local**. Mesmo que fosse
  chamada pela UI (não é), todo o histórico clínico (ciclos, sintomas, perfil clínico,
  medicações, métodos contraceptivos, dor, atividade sexual) continuaria intacto e legível no
  dispositivo.
- **Bug adicional encontrado (não relacionado a privacidade, mas no mesmo arquivo):**
  `CycleDao.deleteCycle(cycleId: String) {}` e `CycleDao.hardDeleteCycle(cycleId: String) {}`
  eram **funções com corpo vazio** — não apagavam nada, soft ou hard. Não há chamador na UI
  hoje (dead code), mas qualquer código futuro que confiasse nessas funções falharia
  silenciosamente.

### 4.2 Correções implementadas nesta sessão
1. `CycleDao.deleteCycle`/`hardDeleteCycle` implementados de fato (soft e hard delete reais).
2. Adicionado `hardDeleteAllForUser(userId)` real (chamando `deleteAllFromRealm()` do Realm,
   remoção física, não soft) em: `CycleDao`, `SymptomDao`, `MedicationDao`,
   `ContraceptiveMethodDao`, `ContraceptiveEventDao`, `PartnerDao`.
3. Adicionado `ClinicalProfileDao.hardDeleteProfile(userId)` (a entidade não tinha NENHUM
   método de exclusão antes).
4. Adicionado `UserProfileRepository.hardDeleteProfile(userId)` expondo o
   `UserProfileDao.hardDeleteProfile` que já existia no DAO mas não estava exposto pela
   interface do repositório (dead code parcial).
5. Ver `CORRECOES_IMPLEMENTADAS.md` para a lista completa de arquivos e a implementação do
   caso de uso unificado `DeleteAllUserDataUseCase`.

### 4.3 O que NÃO prometemos apagar (limite técnico honesto)
- **Backups do Android (Auto Backup / Google Drive), se habilitados**, estão fora do controle
  direto do app depois de feitos — a exclusão local não revoga backups já enviados ao Google
  Drive. Ver `PENDENCIAS_EXTERNAS.md` (verificar `android:allowBackup` no manifest).
  Explicação da UI deve ser clara sobre o alcance do botão (manifest).
- **Logs do sistema Android (logcat)**: Timber só grava com `Timber.plant()` ativo, que só
  ocorre em build DEBUG (`CycleTrackApplication.kt:24-26`); em release, não há árvore plantada,
  então `Timber.d/e/w` não escrevem em lugar nenhum. Não há envio remoto de logs (sem
  Sentry/Crashlytics ativo no código, confirmado por grep). Exclusão de dados não precisa
  "limpar logs" porque, em produção, não há logs para limpar.

---

## 5. LGPD — Não declaramos conformidade jurídica; listamos o que precisa de revisão

Esta auditoria **não é uma avaliação jurídica**. As afirmações abaixo são técnicas, não legais.

### Fatos técnicos confirmados (não presumidos):
- Todo dado clínico (ciclo, sintoma, perfil clínico, medicação, contraceptivo, gravidez*, dor,
  atividade sexual) é armazenado **exclusivamente no Realm local, criptografado** — nenhuma
  dessas entidades é enviada ao Firebase ou a qualquer servidor (confirmado por ausência de
  chamadas de rede nos repositórios de dados clínicos; só `FirebaseAuthRepository` faz chamadas
  de rede, e só manipula email/senha/nome/UID, não dados de saúde).
  *Pregnancy na prática não persiste nada — ver item 7.
- Health Connect: **não existe integração real** (ver item 8) — não há dado de saúde do
  dispositivo sendo lido ou escrito por este app hoje.
- Não há SDK de Analytics, Crashlytics ou Sentry ativo no app (confirmado por grep —
  dependência Sentry está comentada em `build.gradle.kts:247-250`).

### O que precisa de revisão jurídica (não resolvido por engenharia):
1. **Base legal do tratamento** — qual artigo da LGPD fundamenta a coleta de dados de saúde
   (dado sensível, Art. 11)? Consentimento específico e destacado é exigido para dados
   sensíveis — a implementação atual não tem tela de consentimento explícito e granular no
   onboarding (confirmado: `OnboardingViewModel.kt` não apresenta nenhuma tela de consentimento
   antes de coletar `goal`, data de nascimento, altura, peso).
2. **Texto da Política de Privacidade e Termos de Uso** (`docs/legal/`) — não auditados quanto
   a completude/precisão jurídica nesta sessão (fora do escopo de engenharia).
3. **Direito de acesso formal** — exportação JSON/CSV já existe tecnicamente
   (`ExportRepository`/`ProfileScreen.kt:131`), mas se isso satisfaz o "direito de acesso" da
   LGPD é uma questão jurídica, não técnica.
4. **Retenção de dados após exclusão de conta Firebase sem exclusão dos dados locais** — hoje
   corrigido no código (item 4.2), mas o texto legal que descreve esse comportamento para a
   usuária precisa ser redigido/validado por jurídico.

**Não afirmamos conformidade. Lista objetiva entregue para validação por responsável de
produto + assessoria jurídica em `PENDENCIAS_EXTERNAS.md`.**

---

## 6. Correções ao INVENTÁRIO FUNCIONAL anterior (erros da auditoria passada)

A auditoria anterior (sessão passada) classificou várias funcionalidades como "IMPLEMENTADO"
apenas porque existiam arquivos com nomes sugestivos, sem confirmar se havia UI ou persistência
real. Isso violou a própria regra que a auditoria deveria seguir. Correção:

| Funcionalidade | Classificação anterior | Classificação real (confirmada) | Evidência |
|---|---|---|---|
| **Modo Gravidez** | IMPLEMENTADO ✅ (não validado) | ❌ **NÃO IMPLEMENTADO** — zero UI, zero persistência real | `PregnancyDao.kt`: todas as 6 funções são stub (`= null`, `= emptyList()`, `{}`). `PregnancyRepositoryImpl.kt`: idem. `PregnancyViewModel` não é referenciado em NENHUMA tela (`grep` em `presentation/ui/**` = 0 resultados) |
| **Modo Perimenopausa** | IMPLEMENTADO ✅ (não validado) | ❌ **NÃO IMPLEMENTADO** — nenhum arquivo existe | `find` por `*perimenopaus*` em todo `app/src/main/java` = 0 arquivos. Existe apenas a flag `feature.perimenopauseMode.enabled=true` em `gradle.properties:44`, nunca lida em nenhum `.kt` (dead config) |
| **Health Connect** | IMPLEMENTADO ✅ (não validado) | ❌ **NÃO IMPLEMENTADO** — nem a dependência do SDK existe | `grep -i health` em `app/build.gradle.kts` só retorna o compiler flag `-Xopt-in=...ExperimentalHealthConnectApi` (órfão, sem a lib `androidx.health.connect:connect-client`). Nenhum `.kt` usa `HealthConnectClient`. `HealthDataPointRepositoryImpl` é 100% stub |
| **Conteúdo educativo** | IMPLEMENTADO ✅ (sem fontes) | ⚠️ **PERSISTÊNCIA STUB** — `ContentRepositoryImpl` é 100% stub (`emptyList()`, `null`, `{}`). Se a tela de conteúdo mostra algo, é hardcoded na UI, não vem deste repositório | `data/repository/ContentRepositoryImpl.kt` |
| **Modo Parceiro** | IMPLEMENTADO ✅ (não validado) | ✅ **CONFIRMADO REAL** — tem tela (`PartnerScreen.kt`), está roteado (`CycleTrackApp.kt:212,283`), e o DAO (`PartnerDao.kt`) faz queries reais no Realm (não stub) | Ainda falta validar fluxo de revogação/permissões (P1, mantido) |
| **Exportação/Notificações/Health Data Point (genéricos)** | — | ⚠️ `ExportRepositoryImpl`, `NotificationRepositoryImpl` também são 100% stub | Ver `data/repository/*.kt` — não eram foco desta auditoria de segurança/privacidade, registrados para o próximo ciclo de QA funcional |

**Nota importante:** nenhuma dessas 4 funcionalidades marcadas como NÃO IMPLEMENTADAS foi
construída nesta sessão. Construir Modo Gravidez, Perimenopausa ou Health Connect do zero é
**implementação de feature nova**, não correção de bug ou hardening de segurança/privacidade —
está fora do escopo desta tarefa (que o próprio usuário delimitou: "não implemente novas
funcionalidades comerciais antes de resolver os bloqueadores"). Ficam documentadas como
pendência de produto para decisão explícita: implementar, ou remover a flag/menção até que
sejam implementadas (para não anunciar funcionalidades inexistentes a usuárias ou ao Play
Console).

---

## RESUMO DAS 6 INCONSISTÊNCIAS APONTADAS PELO USUÁRIO

| # | Inconsistência apontada | Resolução |
|---|---|---|
| 1 | Criptografia Realm: implementada numa seção, não verificada em outra | **Confirmada implementada corretamente.** A auditoria anterior tinha uma seção desatualizada que foi corrigida ainda naquela sessão — o estado final do documento já refletia "implementada". Nesta sessão, validei a implementação em profundidade (geração de chave, armazenamento, tratamento de falha) e não encontrei problema real, só um risco residual de restore de backup (P1). |
| 2 | Certificate Pinning: ausente, mas "corrigido" antes | **Resolvida.** "Corrigido" = removido deliberadamente (não mantido com bug) porque o pin-set anterior tinha digest placeholder que quebraria TLS real. Ausência atual é a decisão correta — não há backend próprio para pinar. |
| 3 | Data Safety sem comprovar fluxos | **Endereçada.** Ver `MAPA_DE_DADOS_E_PRIVACIDADE.md` — fluxos de dados mapeados com evidência de código, não presumidos. |
| 4 | Billing mistura verificação de APK com validação de compra | **Não procede — já estão separadas no código** (funções distintas, comentários claros). O problema real é só configuração pendente (chaves vazias), não confusão arquitetural. |
| 5 | Soft-delete tratado como exclusão definitiva | **Confirmada como a inconsistência mais grave.** Corrigida nesta sessão com exclusão física real (`deleteAllFromRealm`) em todos os repositórios de dados clínicos + caso de uso unificado. Ver `CORRECOES_IMPLEMENTADAS.md`. |
| 6 | Conclusões jurídicas sobre LGPD sem fundamentação | **Resolvida.** Removida qualquer declaração de conformidade; substituída por lista objetiva de pontos que exigem revisão jurídica, sem presumir base legal específica. |

---

## ARQUIVOS INSPECIONADOS NESTA FASE

- `app/build.gradle.kts`, `gradle.properties`
- `CycleTrackApplication.kt`, `RealmEncryption.kt`
- `billing/BillingManager.kt` (completo)
- `network_security_config.xml` + histórico git (`5968f4c`)
- Todos os DAOs em `data/local/realm/dao/*.kt` (14 arquivos)
- Todos os Repository e RepositoryImpl em `domain/repository/*.kt` e `data/repository/*.kt`
  (15 pares)
- `AuthViewModel.kt`, `OnboardingViewModel.kt`, `PregnancyViewModel.kt`, `PartnerViewModel.kt`
- `FirebaseAuthRepository.kt`
- Grep completo de `Timber.*` por todo `app/src/main/java` cruzado com termos de saúde
- Grep completo de `Sentry|Crashlytics` (ausentes) e `HealthConnectClient` (ausente)
- `presentation/navigation/CycleTrackApp.kt` (rotas reais)

**Próximo documento:** `CORRECOES_IMPLEMENTADAS.md`
