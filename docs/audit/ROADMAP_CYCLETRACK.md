# ROADMAP EXECUTIVO — CycleTrack

**Data:** 1º de dezembro de 2026  
**Versão Atual:** 1.0.2  
**Próxima Release:** 1.0.3 (correções P0) + 1.1 (features)  
**Timeline:** 3-4 semanas até lançamento

---

## FASE 0 — CORREÇÕES CRÍTICAS (Semanas 1-2)

**Objetivo:** Remover bloqueadores de publicação na Play Store

### 1.0.3 — Hardening para Publicação

#### Sprint 1 (Semana 1)
- **Google Play Billing** ✅ Preencher chaves
  - Obter LICENSING_PUBLIC_KEY_BASE64 (Play Console)
  - Obter EXPECTED_SIGNING_CERT_SHA256 (keytool)
  - Atualizar BillingManager.kt
  - Compilar + testar com app de teste
  - **Responsável:** Engenheiro Android
  - **Timeline:** 2-4 horas

- **Disclaimers Clínicos** ✅ Adicionar avisos
  - "Previsões não devem ser usadas como método contraceptivo"
  - "Consulte profissional para diagnóstico"
  - "Dados baseados em registros próprios, sem causalidade"
  - Implementar componente reutilizável em Compose
  - Adicionar em: Cycle, Contraceptive, Fertile Window screens
  - **Responsável:** UX + Engenheiro
  - **Timeline:** 2-4 horas

- **Health & Data Safety (Play Console)** ✅ Preencher formulários
  - Health Declaration: marcar app de saúde, listar funcionalidades
  - Data Safety: listar dados, confirmar sem compartilhamento
  - **Responsável:** PM + Legal
  - **Timeline:** 2-3 horas

#### Sprint 2 (Semana 2)
- **Conformidade LGPD** ✅ Documentar base legal
  - Adicionar tela de consentimento no onboarding
  - Listar base legal em Política de Privacidade
  - Implementar endpoint "meus dados"
  - Validar fluxo de exclusão de conta
  - **Responsável:** Legal + Engenheiro
  - **Timeline:** 1 semana

- **Testes de Integração** ✅ Cobertura mínima
  - Firebase Auth: testes de login/logout
  - Google Play Billing: testes de compra/restore
  - Health Connect: testes de sincronização
  - **Responsável:** QA
  - **Timeline:** 3-5 dias

**Saída:** App 1.0.3 pronto para publicação

---

## FASE 1 — LANÇAMENTO BETA (Semana 3-4)

**Objetivo:** Publicar em beta na Play Store e coletar feedback

### Publicação
- [ ] Criar release tag: `v1.0.3`
- [ ] Build AAB de release via CI/CD
- [ ] Upload ao Play Console
- [ ] Submeter para revisão em Internal Testing
- [ ] Testar em dispositivos reais (mínimo 3)
- [ ] Publicar em Closed Beta (testers selecionados)
- [ ] Monitorar por 1 semana: crashes, ANRs, reviews
- [ ] Se OK, expandir para Open Beta
- [ ] Se tudo bem, publicar em Production

### Monitoramento
- [ ] Crashes (expect <0.5%)
- [ ] ANRs (expect <0.1%)
- [ ] Rating ≥4.0 stars
- [ ] Install rate ≥50% de downloads
- [ ] DAU/MAU ratio ≥10%

---

## FASE 2 — CONSOLIDAÇÃO & EVOLUÇÃO (Mês 2)

**Objetivo:** Estabilizar produto e adicionar features de diferenciação

### 1.1 — Primeira Grande Update

#### Features P2 Selecionadas
1. **Correlação de sintomas x fases** ⭐ ALTO VALOR
   - Dashboard: "Seus sintomas mais frequentes por fase"
   - Insight: "Sangramento intenso na menstruação (histórico 3+ ciclos)"
   - **Timeline:** 1 semana

2. **Histórico longitudinal** ⭐ DIFERENCIAÇÃO
   - Gráficos: Padrão de dor, fluxo, sintomas ao longo do tempo
   - Alertas: "Seu ciclo ficou mais longo (mudança -2 dias)"
   - **Timeline:** 1 semana

3. **Relatórios parametrizáveis (Pro)** ⭐ MONETIZAÇÃO
   - Permitir escolher período de análise
   - Incluir análise de contraceptivos
   - Exportar em diferentes formatos
   - **Timeline:** 1 semana

#### Polimento P1
- [ ] Corrigir warnings de compilação
- [ ] Remover Koin não-utilizado
- [ ] Expandir testes com Espresso
- [ ] Validar acessibilidade com TalkBack
- [ ] Corrigir injeção CSV

**Saída:** App 1.1 com diferenciação clara

---

## FASE 3 — FUTURO (Q2-Q3 2027)

### Roadmap Longo Prazo

#### 2.0 — Backend & Sincronização
- [ ] Implementar backend (Firebase + API custom)
- [ ] Sincronização de dados entre dispositivos
- [ ] Backup automático em nuvem
- [ ] Compartilhamento com profissional de saúde (médico)
- **Timeline:** Q2 2027 (3-4 meses)

#### 2.1 — Integrações
- [ ] Wearables (Apple Watch, Fitbit, Samsung Health)
- [ ] Importação de dados históricos (apps concorrentes)
- [ ] Relatórios em PDF avançados
- **Timeline:** Q3 2027

#### 3.0 — IA & Personalization
- [ ] IA para predição de ciclo (beyond simples ASRM)
- [ ] Recomendações personalizadas
- [ ] Análise de padrões de saúde
- **Timeline:** Q4 2027+

---

## INVESTIMENTO

| Fase | Semanas | Engenheiros | QA | PM | Legal | Total |
|---|---|---|---|---|---|---|
| **P0** | 2 | 0.5 | 0.5 | 0.5 | 0.5 | **2 FTE** |
| **Beta** | 1 | 0.25 | 0.75 | 0.5 | - | **1.5 FTE** |
| **1.1** | 4 | 1 | 0.5 | 0.5 | - | **2 FTE** |
| **2.0** | 12 | 2 | 1 | 1 | 0.25 | **4.25 FTE** |

---

## KPIs & METAS

| Métrica | V1.0 | V1.1 | V2.0 |
|---|---|---|---|
| **Install Base** | 10K | 50K | 500K |
| **DAU** | 1K | 10K | 100K |
| **Rating** | 4.0+ | 4.3+ | 4.5+ |
| **Churn (30d)** | <30% | <25% | <20% |
| **Pro conversion** | 2% | 5% | 10% |
| **Revenue** | <$1K/mês | $5-10K/mês | $100K+/mês |

---

## DECISÃO

### Status Atual: **PRONTO APÓS CORREÇÕES P0**

**Recomendação:** Executar Fase 0 imediatamente, publicar em 3-4 semanas

**Risco:** Sem correções P0, app será rejeitado pela Play Store

**Upside:** Beta launch abre validação de market, coleta feedback para 1.1

---

**Próxima revisão:** 15 de janeiro de 2027 (pós-lançamento beta)
