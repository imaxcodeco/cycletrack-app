# MAPA DE DADOS E PRIVACIDADE — CycleTrack

**Método:** Cada linha tem evidência de código (arquivo). Nenhuma resposta de Data Safety ou
declaração de conformidade é presumida — este documento serve de insumo para quem for
preencher o formulário no Play Console, não substitui essa etapa.

---

## Tabela de fluxo de dados

| Categoria | Coletado? | Onde é armazenado | Criptografado em repouso? | Transmitido? | Compartilhado com terceiros? | Finalidade | Evidência |
|---|---|---|---|---|---|---|---|
| Ciclo menstrual (datas, duração) | Sim | Realm local | Sim (AES-256, ver abaixo) | Não | Não | Funcionalidade core do app | `CycleRealm.kt`, `CycleTrackApplication.kt:35` |
| Sintomas (categoria, valor, data) | Sim | Realm local | Sim | Não | Não | Funcionalidade core | `SymptomRealm.kt` |
| Dor (escala, data) | Sim | Realm local (como Symptom, categoria `pain`) | Sim | Não | Não | Funcionalidade core | `ClinicalCatalog.CAT_PAIN` |
| Atividade sexual/libido | Sim | Realm local (como Symptom) | Sim | Não | Não | Funcionalidade core | `ClinicalCatalog` |
| Perfil clínico (condições: endometriose, SOP, etc.) | Sim | Realm local | Sim | Não | Não | Personalizar blocos de registro | `ClinicalProfileRealm.kt` |
| Medicações de uso contínuo | Sim | Realm local | Sim | Não | Não | Relatório clínico | `MedicationRealm.kt` |
| Métodos contraceptivos + eventos | Sim | Realm local | Sim | Não | Não | Acompanhamento contraceptivo | `ContraceptiveMethodRealm.kt`, `ContraceptiveEventRealm.kt` |
| Conexão com parceiro (nome, código convite) | Sim | Realm local | Sim | Não | Não | Modo parceiro | `PartnerRealm.kt` |
| Gravidez (data, semana) | **Não, na prática** | N/A — `PregnancyDao`/`PregnancyRepositoryImpl` são 100% stub, nunca persistem nada | N/A | Não | Não | — (feature não funcional) | `PregnancyRepositoryImpl.kt` — todas as funções retornam `null`/`emptyList()`/`{}` |
| Email, nome, senha (autenticação) | Sim | **Firebase Auth (Google Cloud)**, não no Realm local | Padrão de criptografia do Google (gerenciado pelo Firebase) | **Sim** — para o Firebase | Sim — com o Google/Firebase, como processador de autenticação | Login/cadastro | `FirebaseAuthRepository.kt` |
| Status de assinatura (Pro) | Sim | Google Play Billing (lado do Google) + estado em memória no app (`BillingManager._isPro`) | Gerenciado pelo Google Play | Sim — consulta ao Google Play | Sim — com o Google, como processador de pagamento | Controle de acesso a features Pro | `BillingManager.kt` |
| Dados de saúde do Health Connect | **Não** | N/A — não há integração real (ver abaixo) | N/A | Não | Não | — (feature não implementada) | Ausência de `androidx.health.connect:connect-client` em `build.gradle.kts`; `HealthDataPointRepositoryImpl` 100% stub |
| Conteúdo educativo lido | **Não, na prática** | N/A — `ContentRepositoryImpl` é 100% stub | N/A | Não | Não | — | `ContentRepositoryImpl.kt` |
| Exportações (JSON/CSV) geradas | Sim, temporariamente | Arquivo escolhido pela própria usuária via Storage Access Framework (fora do controle do app depois de salvo) | Depende de onde a usuária salva (fora do controle do app) | Não (sem envio automático) | Não | Direito de acesso/portabilidade LGPD | `ProfileScreen.kt:118-135`, `ExportViewModel` |
| Notificações/lembretes agendados | Sim | WorkManager (interno ao sistema Android) | Gerenciado pelo Android | Não | Não | Lembretes locais | `reminders/*` |
| Logs de erro (Timber) | Sim, só em build DEBUG | Logcat (não persiste após reboot/limpeza) | N/A (não gravado em arquivo pelo app) | **Não** — sem Sentry/Crashlytics ativo | Não | Depuração em desenvolvimento | `CycleTrackApplication.kt:24-26` — `Timber.plant()` só roda se `BuildConfig.DEBUG` |
| Analytics/Telemetria | **Não** | — | — | Não | Não | — (não implementado) | Nenhuma dependência de Analytics em `build.gradle.kts`; Sentry comentado (linhas 247-250) |

---

## Resumo por destino

### 1. Nunca saem do dispositivo (Realm local, criptografado)
Ciclo, sintomas, dor, atividade sexual, perfil clínico, medicações, métodos contraceptivos,
eventos contraceptivos, dados de parceiro. **Confirmado por ausência de chamadas de rede** nos
repositórios correspondentes (nenhum `Retrofit`/`OkHttp` referenciado em
`CycleRepositoryImpl`, `SymptomRepositoryImpl`, `ClinicalRepositoryImpl`,
`ContraceptiveRepositoryImpl`, `PartnerRepositoryImpl`).

### 2. Saem do dispositivo — Firebase (Google Cloud)
Email, nome, senha (hash gerenciado pelo Firebase, nunca em texto puro no app), UID. **Não
inclui nenhum dado clínico** — confirmado por inspeção de `FirebaseAuthRepository.kt`, que só
manipula `email`, `password`, `name`, `idToken` (Google Sign-In), `photoUrl`.

### 3. Saem do dispositivo — Google Play Billing (Google Cloud)
Token de compra, ID do produto (`cycletrack_pro`), estado da assinatura. Gerenciado
integralmente pela infraestrutura do Google Play — o app só consulta.

### 4. Funcionalidades que coletariam dados mas não fazem nada hoje (não é um risco de
privacidade, é uma lacuna funcional)
Health Connect, Gravidez, Conteúdo educativo, Notificações genéricas, Exportação genérica —
ver `DIAGNOSTICO_TECNICO.md` seção 6 para detalhe completo.

---

## Criptografia em repouso — detalhe técnico

Confirmado em `RealmEncryption.kt` e `CycleTrackApplication.kt:28-40`:
- Algoritmo: AES-256 + HMAC-SHA256 (exigência do próprio Realm para a chave de 64 bytes).
- Geração da chave: `SecureRandom()` (CSPRNG), uma vez por instalação.
- Armazenamento da chave: `EncryptedSharedPreferences` (biblioteca oficial AndroidX Security),
  protegida pelo Android Keystore (`MasterKey.KeyScheme.AES256_GCM`) — a chave de criptografia
  do Realm nunca fica em texto puro em disco, nem hardcoded no app.
- Falha ao abrir o banco com a chave armazenada → banco é recriado do zero (perda de dados
  aceitável apenas em ambiente de desenvolvimento pré-lançamento, ver `PENDENCIAS_EXTERNAS.md`
  para o requisito de monitoramento em produção).

## Criptografia em trânsito

- `cleartextTrafficPermitted="false"` globalmente (`network_security_config.xml:18`) — nenhuma
  chamada HTTP sem TLS é permitida.
- Validação via cadeia de confiança do sistema Android (sem certificate pinning — ver
  justificativa em `DIAGNOSTICO_TECNICO.md` seção 2).
- Toda comunicação de rede do app hoje é com domínios do Google (`*.googleapis.com`,
  `firebaseinstallations.googleapis.com` e o próprio Google Play Billing) — não há domínio
  próprio em produção.

---

## Pontos que exigem decisão de produto/jurídico (não resolvidos aqui)

Ver lista completa e sem presunção de conformidade em `DIAGNOSTICO_TECNICO.md` seção 5 e
`PENDENCIAS_EXTERNAS.md`.
