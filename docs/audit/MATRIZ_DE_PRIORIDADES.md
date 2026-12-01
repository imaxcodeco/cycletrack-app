# MATRIZ DE PRIORIDADES — CycleTrack

**Data:** 1º de dezembro de 2026  
**Total de itens:** 29 (5 P0, 6 P1, 8 P2, 10 P3)

---

## 🔴 P0 — BLOQUEADORES (5 itens)

### BLOQUEADOR 1: Google Play Billing — Chaves não preenchidas
- **ID:** P0-001
- **Prioridade:** CRÍTICA
- **Impacto:** Fraude de compra, bypass Pro, rejeição na Play Store
- **Complexidade:** BAIXA (configuração, 15 min)
- **Responsável:** Engenheiro Android
- **Checklist:**
  - [ ] Obter LICENSING_PUBLIC_KEY_BASE64 do Play Console
  - [ ] Obter EXPECTED_SIGNING_CERT_SHA256
  - [ ] Preencher BillingManager.kt
  - [ ] Compilar release
  - [ ] Testar com App de Teste da Play
- **Arquivo:** `app/src/main/java/com/seuapp/cycletrack/billing/BillingManager.kt` (linhas 250, 257)
- **Notas:** Implementação já existe, apenas faltam valores reais

---

### BLOQUEADOR 2: Avisos clínicos incompletos
- **ID:** P0-002
- **Prioridade:** CRÍTICA
- **Impacto:** Risco legal, interpretação errada de previsões
- **Complexidade:** BAIXA (textos + UI, 2h)
- **Responsável:** PM + Engenheiro
- **Checklist:**
  - [ ] Adicionar disclaimer em Cycle prediction screen
  - [ ] Adicionar disclaimer em Contraceptive comparison
  - [ ] Adicionar disclaimer em Fertile window
  - [ ] Review com profissional de saúde
- **Arquivo:** `presentation/ui/` (múltiplas telas)
- **Notas:** Componente reusable em Compose

---

### BLOQUEADOR 3: Health Declaration não preenchida
- **ID:** P0-003
- **Prioridade:** CRÍTICA
- **Impacto:** Rejeição automática na Play Store
- **Complexidade:** BAIXA (formulário, 1h)
- **Responsável:** PM + Legal
- **Checklist:**
  - [ ] Play Console > Aplicativo > Privacidade > Health Declaration
  - [ ] Marcar "Sim, este app afirma conformidade"
  - [ ] Descrever funcionalidades de saúde
- **Notas:** Questinário automático do Play Console

---

### BLOQUEADOR 4: Data Safety não preenchido
- **ID:** P0-004
- **Prioridade:** CRÍTICA
- **Impacto:** Rejeição automática na Play Store
- **Complexidade:** BAIXA (formulário, 1h)
- **Responsável:** PM + Legal
- **Checklist:**
  - [ ] Play Console > Aplicativo > Privacidade > Data Safety
  - [ ] Listar dados coletados: ciclos, sintomas, contraceptivos, etc.
  - [ ] Declarar: "NÃO compartilhado com terceiros"
  - [ ] Declarar: "NÃO usado para publicidade"
  - [ ] Declarar: "NÃO vendido"
- **Notas:** Questinário automático do Play Console

---

### BLOQUEADOR 5: Conformidade LGPD — Base legal não documentada
- **ID:** P0-005
- **Prioridade:** CRÍTICA
- **Impacto:** Ilegalidade LGPD, bloqueio de publicação
- **Complexidade:** MÉDIA (legal + engenharia, 1 semana)
- **Responsável:** Legal + Engenheiro
- **Checklist:**
  - [ ] Adicionar tela de consentimento no onboarding
  - [ ] Documentar base legal (interesse legítimo? direito exercício?)
  - [ ] Implementar endpoint de acesso a dados
  - [ ] Testar fluxo de exclusão de conta
  - [ ] Atualizar Política de Privacidade
- **Arquivo:** `presentation/ui/onboarding/`, `docs/legal/`
- **Notas:** Exigirá revisão jurídica

---

## 🟡 P1 — ALTA PRIORIDADE (6 itens)

| ID | Título | Impacto | Complexidade | Timeline |
|---|---|---|---|---|
| P1-001 | Testes de integração Firebase + Billing | Bugs em produção | ALTA | 1 semana |
| P1-002 | Sobrecarga UX — Logging Screen | Abandono na primeira entrada | MÉDIA | 3 dias |
| P1-003 | Modo gravidez — testes e validação | Cálculos incorretos | ALTA | 1 semana |
| P1-004 | Health Connect — testes integração | Duplicatas, inconsistências | ALTA | 1 semana |
| P1-005 | Remover Koin não-utilizado | Cargo inútil, aumenta APK | BAIXA | 2 horas |
| P1-006 | Acessibilidade — TalkBack, contraste | Exclusão de usuários | MÉDIA | 1 semana |

---

## 🟢 P2 — EVOLUÇÃO IMPORTANTE (8 itens)

| ID | Título | Valor | Complexidade |
|---|---|---|---|
| P2-001 | Adicionar fontes aos artigos educativos | Desconfiança ↓ | BAIXA |
| P2-002 | Validar modo escuro (Material3) | Usabilidade | BAIXA |
| P2-003 | Certificate pinning OkHttp | Segurança MITM | MÉDIA |
| P2-004 | Documentar política de retenção de dados | Conformidade | BAIXA |
| P2-005 | Adicionar soft-delete para consentimento | LGPD | MÉDIA |
| P2-006 | Expandir testes de UI com Espresso | Confiabilidade | MÉDIA |
| P2-007 | Corrigir warnings de compilação | Limpeza | BAIXA |
| P2-008 | Validar exportação CSV contra injeção | Segurança | BAIXA |

---

## 🟢 P3 — FUTURO (10 itens)

| ID | Título | Tipo | Valor de Negócio |
|---|---|---|---|
| P3-001 | Correlação de sintomas x fases | Feature | ALTO |
| P3-002 | Histórico longitudinal de trends | Feature | ALTO |
| P3-003 | Relatórios parametrizáveis (Pro) | Monetização | MÉDIO |
| P3-004 | Integração com wearables | Feature | MÉDIO |
| P3-005 | Suporte a múltiplas contas | Feature | MÉDIO |
| P3-006 | Busca por artigos | UX | BAIXO |
| P3-007 | Customização de lembretes | UX | BAIXO |
| P3-008 | Suporte offline avançado | Tech | MÉDIO |
| P3-009 | Sincronização E2E com backend (futuro) | Tech | ALTO |
| P3-010 | Suporte a idiomas adicionais | Expansão | MÉDIO |

---

## ROADMAP DE EXECUÇÃO

### SEMANA 1 (Correções P0)
- [ ] Preencher chaves Billing (P0-001) — 15 min
- [ ] Adicionar disclaimers clínicos (P0-002) — 2h
- [ ] Preencher Health Declaration (P0-003) — 1h
- [ ] Preencher Data Safety (P0-004) — 1h
- [ ] Iniciar conformidade LGPD (P0-005) — 4h (legal review)

### SEMANA 2 (Testes P1 + Polimento)
- [ ] Testes Firebase + Billing (P1-001) — 1 semana
- [ ] Modo gravidez — testes (P1-003) — 1 semana
- [ ] Health Connect — testes (P1-004) — 1 semana
- [ ] Acessibilidade — TalkBack (P1-006) — 1 semana

### SEMANA 3-4 (Publicação)
- [ ] Submissão Play Console
- [ ] Aguardar revisão
- [ ] Lançamento (beta track)
- [ ] Monitoramento e correções urgentes

### MÊS 2 (Evolução + P2)
- [ ] Implementar P2 items
- [ ] Preparar V1.1 com P3 features

---

## LEGENDA

| Status | Significado |
|---|---|
| 🔴 P0 | Bloqueador — impede lançamento |
| 🟡 P1 | Alta prioridade — deve ser feito antes do lançamento |
| 🟢 P2 | Importante — para release 1.0 completo |
| 🟢 P3 | Futuro — versões posteriores (1.1, 2.0) |

---

**Total de esforço estimado:**
- **P0:** 10 horas (90% configuração/documentação)
- **P1:** 5-6 semanas (90% engenharia)
- **P2:** 2-3 semanas (mix)
- **P3:** Roadmap futuro

**Timeline para lançamento:** 3-4 semanas (P0 + P1)
