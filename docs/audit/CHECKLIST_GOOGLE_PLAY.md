# CHECKLIST GOOGLE PLAY — CycleTrack

## ANTES DA PUBLICAÇÃO

### Configuração da Loja

- [ ] **App Name:** "CycleTrack" (ou nome real)
- [ ] **Package ID:** `com.lamax.cycletrack` ✅ Correto
- [ ] **Category:** Health & Fitness
- [ ] **Target SDK:** 35 ✅ Atualizado
- [ ] **Min SDK:** 26 ✅ Android 8.0+
- [ ] **Supported Languages:** PT-BR, en-US ✅ Implementados

### Descrição & Metadados

- [ ] **Short Description:** <80 caracteres
- [ ] **Full Description:** Explicar funcionalidades principais
- [ ] **What's New:** Listar features da versão
- [ ] **Developer Name:** Seu nome/empresa
- [ ] **Email Support:** suporte@cycletrack.app (ou similar)
- [ ] **Privacy Policy URL:** Link da política completa
- [ ] **Terms URL:** Link dos termos

### Capturas de Tela & Ícone

- [ ] **Icon 512x512:** 32-bit PNG
- [ ] **Phone Screenshots:** 5-8 imagens (1080x1920 ou 1440x2560)
  - Tela principal (ciclo)
  - Registro diário
  - Calendário
  - Relatório
  - Método contraceptivo
- [ ] **Tablet Screenshots** (opcional)
- [ ] **Feature Graphic:** 1024x500 PNG

### Conformidade & Privacidade

- [ ] **Privacy Policy:** ✅ Existe em `docs/legal/privacy-policy.md`
  - Precisa confirmar: PT-BR completo?
  - Precisa listar: Dados coletados, retenção, direitos
- [ ] **Terms of Service:** ✅ Existe em `docs/legal/terms-of-service.md`
  - Precisa validar com legal
- [ ] **Classificação Indicativa:** PEGI 3 (presumível)
- [ ] **Restrição Geográfica:** Nenhuma (ou verificar LGPD)

### Conformidade de Saúde (CRÍTICO)

- [ ] **Health Declaration** ⚠️ **FALTA**
  - Questão 1: "Este app afirma ser compatível com Google Play's requirements for health apps?"
  - Responder: **SIM**
  - Questão 2: "Que tipo de funcionalidade de saúde este app possui?"
  - Marcar: Reproductive health (menstruação, contraceptivos)
  - Questão 3: "Este app coleta ou armazena dados de saúde do usuário?"
  - Responder: **SIM** (ciclo, sintomas, contraceptivos)
  - Questão 4: "Este app segue as políticas de saúde do Google Play?"
  - Responder: **SIM** (revisar https://support.google.com/googleplay/answer/9859455)

- [ ] **Data Safety** ⚠️ **FALTA**
  - Seção 1: "Que dados este app coleta?"
    - [x] Personal info (email)
    - [x] Health and fitness (ciclos, sintomas)
    - [x] Device info (presumível)
  - Seção 2: "Por que coleta esses dados?"
    - [x] App functionality (100%)
    - [ ] Não usar para publicidade
    - [ ] Não vender dados
  - Seção 3: "Dados são compartilhados?"
    - Responder: **NÃO** (local-first, Realm criptografado)
  - Seção 4: "Dados são criptografados?"
    - Responder: **SIM** (Realm + AES-256)
  - Seção 5: "Política de retenção?"
    - Responder: Enquanto app instalado (ou conforme LGPD)

### Conformidade de Pagamento

- [ ] **Google Play Billing** ✅ Integrado
  - Precisa preencher: `LICENSING_PUBLIC_KEY_BASE64` e `EXPECTED_SIGNING_CERT_SHA256`
- [ ] **Product ID:** `cycletrack_pro` ✅ Configurado em código
  - Falta criar em Play Console: Monetizar > Assinaturas > Novo > cycletrack_pro

### Conformidade de Dados (LGPD - Brasil)

- [ ] **Base Legal Documentada:** ⚠️ FALTA
  - Adicionar em Política de Privacidade
  - Opções: Necessidade/interesse legítimo/direito exercício
- [ ] **Direito de Acesso:** ⚠️ FALTA
  - Implementar endpoint ou formulário
- [ ] **Direito de Exclusão:** ✅ Soft-delete via deletedAt
- [ ] **Direito de Portabilidade:** ✅ Exportação JSON/CSV
- [ ] **Consentimento Explícito:** ⚠️ FALTA
  - Adicionar tela no onboarding

### Assinatura & Build

- [ ] **Signing Config:** ✅ Configurado
  ```gradle
  signingConfigs {
    create("release") {
      storeFile = file("../keystore/release.keystore")
      storePassword = System.getenv("KEYSTORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS")
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }
  ```
- [ ] **Keystore:** ✅ Existe em `keystore/release.keystore`
  - Certificado válido? (expiração >25 anos após lançamento)
  - Backup seguro? ⚠️ **NUNCA perder a chave privada**
- [ ] **App Bundle (AAB):** ✅ Compilável via `./gradlew bundleRelease`
  - Testar: `bundletool validate --bundle-path=app/release/app-release.aab`
- [ ] **ProGuard/R8:** ✅ Ativo em release
  - Verificar: `app/proguard-rules.pro` contém regras certas

### Testes de Lançamento

- [ ] **Build Debug:** `./gradlew assembleDebug` ✅ OK
- [ ] **Build Release:** `./gradlew bundleRelease` ✅ OK
- [ ] **Testes Unitários:** `./gradlew testDebugUnitTest` ✅ 41 testes OK
- [ ] **Linting:** `./gradlew detekt ktlintCheck` ⚠️ Falta confirmar
- [ ] **OWASP Check:** ⚠️ Falta confirmar (dependências)

### Preparação Final

- [ ] **Version Code:** Incrementar (atual: 3)
- [ ] **Version Name:** Atualizar (atual: 1.0.2 → 1.0.3?)
- [ ] **Build Config:** Verificar que DEBUG não está ativo em release
- [ ] **Hardcoded Secrets:** Verificar nenhuma API key em código
- [ ] **Network Security Config:** ⚠️ FALTA certificate pinning

---

## DURANTE A PUBLICAÇÃO

- [ ] Upload AAB ao Play Console
- [ ] Preencher todas as seções acima
- [ ] Revisar screenshots e descrição
- [ ] Confirmar Health & Data Safety
- [ ] Enviar para revisão em **Internal Testing** primeiro
- [ ] Testar em dispositivo real via link interno
- [ ] Corrigir problemas de revisão
- [ ] Publicar em **Closed Beta** (testers selecionados)
- [ ] Monitorar crashes e feedback por 1 semana
- [ ] Se tudo OK, publicar em **Open Beta** (público limitado)
- [ ] Final: Publicar em **Production**

---

## APÓS O LANÇAMENTO

- [ ] Monitorar crashes no Play Console
- [ ] Responder reviews e ratings
- [ ] Rastrear installs, DAU, churn
- [ ] Recolher feedback de usuários
- [ ] Planejar V1.1 com melhorias (P2)

---

**BLOQUEADORES ENCONTRADOS:** 5 (Health Declaration, Data Safety, Privacy Policy PT-BR, Chaves Billing, Conformidade LGPD)

**TIMELINE:** Após correções P0, estima-se 2-3 dias para publicação (review ~24-48h)

---

**Atualizado:** 1º de dezembro de 2026
