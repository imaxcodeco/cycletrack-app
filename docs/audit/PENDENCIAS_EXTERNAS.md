# PENDÊNCIAS EXTERNAS — CycleTrack

Itens que dependem de credenciais, acesso a serviços externos, decisão de produto ou revisão
jurídica — nada aqui pode ser resolvido só com código. Classificação por item:
**CONCLUÍDO** / **PARCIAL** / **PENDENTE** / **BLOQUEADO**.

---

## 1. Google Play Billing — chaves de produção — **BLOQUEADO**

**O quê:** `LICENSING_PUBLIC_KEY_BASE64` e `EXPECTED_SIGNING_CERT_SHA256` em
`billing/BillingManager.kt` (linhas 250 e 257) estão vazias. Enquanto vazias, a verificação de
assinatura da compra e a verificação de certificado do APK são puladas (comportamento
documentado no próprio código, não um bug oculto).

**Por que está bloqueado:** requer acesso ao Play Console do desenvolvedor:
- `LICENSING_PUBLIC_KEY_BASE64`: Play Console → Monetizar → Configuração de monetização →
  Licenciamento.
- `EXPECTED_SIGNING_CERT_SHA256`: `keytool -list -v -keystore release.keystore` (requer a
  senha da keystore de release, que não está disponível neste ambiente) ou Play Console →
  Integridade do app → Assinatura do app.

**Responsável:** pessoa com acesso ao Play Console + à keystore de release.

**Não fazer:** não preencher com valores de exemplo/placeholder — isso reintroduziria
exatamente o bug que o PR #11 corrigiu para o certificate pinning (digest incorreto quebrando
uma verificação de segurança real). Deixar vazio (comportamento atual, documentado) é mais
seguro do que preencher errado.

---

## 2. Backend de validação de compra server-side — **DECISÃO DE PRODUTO, NÃO IMPLEMENTADO**

**O quê:** a validação atual de Billing é 100% client-side (certificado do APK + assinatura
RSA da compra). Isso é adequado para o estágio atual (ver justificativa completa em
`DIAGNOSTICO_TECNICO.md` seção 3.4), mas um atacante com controle total do dispositivo (root)
pode contornar qualquer verificação client-side em runtime.

**Decisão recomendada nesta auditoria:** não construir agora. Reavaliar se/quando:
- o volume de assinaturas justificar o investimento em infraestrutura de validação, ou
- houver evidência concreta de fraude em produção (ex.: queda de receita vs. número de
  usuárias "Pro" incompatível com compras reais no Play Console).

**Se decidido construir no futuro:** vai requerer servidor próprio, credenciais de service
account do Google Cloud (armazenadas em secret manager, nunca no app), e endpoint que valida o
`purchaseToken` contra a Google Play Developer API.

---

## 3. Conformidade LGPD — base legal e consentimento — **PENDENTE (requer jurídico)**

**O quê:** não há tela de consentimento específico e destacado para dados sensíveis (Art. 11
LGPD) no onboarding atual. A base legal do tratamento de dados de saúde não está documentada.

**O que esta auditoria NÃO fez (e não deveria fazer):** não implementamos uma tela de
consentimento “genérica” nem redigimos um texto de base legal, porque isso exige decisão de
produto (qual base legal se aplica: consentimento específico? outra hipótese do Art. 11?) e
validação jurídica do texto exato apresentado à usuária. Implementar uma tela errada seria
pior do que não implementar — criaria uma falsa sensação de conformidade.

**Responsável:** PM do produto + assessoria jurídica especializada em LGPD/dados de saúde.

**Lista objetiva do que precisa ser decidido/validado:**
1. Qual a base legal para coleta de dados de saúde sensíveis (Art. 11)?
2. O texto da Política de Privacidade (`docs/legal/privacy-policy.md`) e dos Termos de Uso
   (`docs/legal/terms-of-service.md`) foi revisado por advogado especializado?
3. A exportação JSON/CSV já implementada satisfaz o "direito de acesso" e "portabilidade" da
   LGPD, ou é necessário um formato/fluxo adicional?
4. O texto do diálogo de exclusão de dados (`profile_delete_data_dialog_message`, implementado
   nesta sessão) precisa de revisão jurídica quanto à precisão das limitações declaradas
   (backups do sistema, dados exportados manualmente)?
5. Existe necessidade de nomear um encarregado de dados (DPO) e publicar contato?

---

## 4. Monitoramento de recriação silenciosa do banco Realm em produção — **PENDENTE**

**O quê:** `CycleTrackApplication.kt:42-52` recria o banco do zero (perdendo todos os dados)
se a chave de criptografia não abrir o Realm existente. Hoje isso só ocorreria em instalações
de desenvolvimento anteriores ao hardening — aceitável. **Depois do lançamento, isso nunca
deveria acontecer silenciosamente** (significaria perda total do histórico de saúde da
usuária).

**Recomendação:** antes do lançamento, decidir e implementar uma de:
- Alertar a usuária explicitamente antes de recriar o banco (em vez de fazer silenciosamente).
- Integrar uma ferramenta de monitoramento de erros (seria preciso reativar Sentry ou
  equivalente — hoje comentado em `build.gradle.kts:247-250` — o que é uma decisão de produto
  sobre reintroduzir uma dependência de terceiros, fora do escopo desta sessão).

**Responsável:** decisão de produto + implementação de engenharia numa sessão futura.

---

## 5. `android:allowBackup` e exclusão do Realm do backup — **CONCLUÍDO NESTA SESSÃO**

**O quê:** `android:allowBackup="true"` está ativo (`AndroidManifest.xml:15`) — padrão do
Android, mantido porque não há razão de negócio para desabilitá-lo totalmente. O app já
declarava `data_extraction_rules.xml`/`backup_rules.xml` com a intenção documentada de
excluir dados sensíveis, mas **a regra tinha um bug**: excluía `sharedpref/secure_prefs.xml`
(nome que não corresponde a nenhum arquivo real do app) e nunca excluía o banco Realm em si
(`default.realm`) — ou seja, o comentário dizia "exclui dados sensíveis de saúde" mas a regra,
na prática, não excluía nem a chave de criptografia nem o banco.

**Corrigido:** ambos os arquivos agora excluem `cycletrack_realm_key_prefs.xml` (nome real do
`RealmEncryption.PREFS_NAME`) e `default.realm`/`default.realm.lock`/
`default.realm.management/` (nome padrão do arquivo do Realm, sem `.name()` customizado em
`CycleTrackApplication.kt`) de `cloud-backup` e `device-transfer`.

**Arquivos alterados:** `app/src/main/res/xml/data_extraction_rules.xml`,
`app/src/main/res/xml/backup_rules.xml`.

**Nota:** mesmo sem essa correção, o banco Realm é criptografado com uma chave protegida pelo
Android Keystore, que por padrão da plataforma não é incluída em backup para a nuvem — então o
risco prático de um backup vazar dados *legíveis* já era baixo. A correção fecha a lacuna
mesmo assim, por ser exatamente o que o código já afirmava fazer e não fazia, e por cobrir
também o cenário de transferência direta entre dispositivos (`device-transfer`), onde as
garantias do Keystore são mais variáveis entre fabricantes.

---

## 6. Funcionalidades anunciadas que não existem — decisão de produto — **PENDENTE**

**O quê:** `gradle.properties:43-44` declara `feature.pregnancyMode.enabled=true` e
`feature.perimenopauseMode.enabled=true`, mas nenhuma das duas tem implementação funcional
(ver `DIAGNOSTICO_TECNICO.md` seção 6 — Modo Gravidez é 100% stub sem UI, Modo Perimenopausa
não tem nenhum arquivo). Da mesma forma, Health Connect e Conteúdo Educativo não têm
persistência real.

**Risco se não resolvido antes da publicação:** se a ficha da loja (Play Store) ou qualquer
material de marketing mencionar essas funcionalidades, isso seria uma declaração falsa sobre o
produto.

**Decisão necessária (do PM/founder, não da engenharia):**
- Implementar essas funcionalidades antes do lançamento (fora do escopo desta sessão de
  hardening — são features novas), OU
- Remover qualquer menção a elas da ficha da loja/materiais de marketing até que existam, OU
- Remover as flags/menções do código até a decisão de reimplementar.

**Esta auditoria não tomou essa decisão nem implementou nenhuma das opções** — apenas
documentou o estado real encontrado.

---

## 7. Nota operacional — ambiente desta sessão exigiu heap JVM reduzido

**O quê:** nesta sessão, `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` com a
configuração padrão (`org.gradle.jvmargs=-Xmx2560m` em `gradle.properties`, daemon ativo) foi
interrompido externamente 3 vezes sem erro de compilação — provável limite de memória do
ambiente de execução desta sessão específica (não um problema do projeto). A build só
completou com `-Xmx1024m -XX:MaxMetaspaceSize=384m --no-daemon`.

**Não é uma pendência de código** — não alteramos `gradle.properties` (isso afetaria todas as
outras sessões/máquinas, inclusive CI, onde o valor padrão provavelmente é adequado). Registro
apenas para quem continuar este trabalho num ambiente com restrição de memória semelhante.

---

## Resumo por status

| # | Item | Status |
|---|---|---|
| 1 | Chaves de Billing | BLOQUEADO (requer Play Console + keystore) |
| 2 | Backend de validação server-side | DECISÃO DE PRODUTO — recomendado não fazer agora |
| 3 | Base legal/consentimento LGPD | PENDENTE (requer jurídico) |
| 4 | Monitoramento de recriação do Realm | PENDENTE (decisão + engenharia futura) |
| 5 | Exclusão do Realm/chave do backup em nuvem | CONCLUÍDO (corrigido nesta sessão) |
| 6 | Modo Gravidez/Perimenopausa/Health Connect anunciados sem implementação | PENDENTE (decisão de produto) |
