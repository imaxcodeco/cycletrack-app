# Revisão de produto e engenharia — CycleTrack

Realizei a revisão estática do código em `app/src/main/java/com/seuapp/cycletrack/`, incluindo navegação, telas, ViewModels, repositórios, DAOs Realm, casos de uso, recursos de tradução e testes existentes.

**Nenhum arquivo foi modificado.** Não executei o aplicativo nem o Gradle, respeitando a revisão somente leitura. As avaliações de layout e acessibilidade foram feitas a partir do código Compose. O comportamento em dispositivos reais ainda precisa de validação visual.

## Resumo executivo

O CycleTrack tem uma boa base funcional, especialmente na personalização clínica, nos registros locais e na geração de relatórios. O principal problema é que os módulos cresceram de maneira relativamente independente, criando inconsistências entre aquilo que a pessoa informa, aquilo que o aplicativo exibe e aquilo que efetivamente persiste.

Encontrei problemas que considero mais urgentes que uma reformulação visual.

| Área | Avaliação | Principal risco |
|---|---|---|
| UX e fluxos | Precisa de revisão importante | Onboarding descarta respostas e registros podem apresentar informações inconsistentes |
| Design System | Base sólida, aplicação parcial | Contraste insuficiente e componentes incompatíveis com o modo escuro |
| Layout | Funcional, porém denso | Ações importantes competem com informações secundárias |
| Arquitetura | Boa estrutura inicial, integração incompleta | Falhas silenciosas de persistência e regras de negócio duplicadas |

**Minha recomendação é priorizar a confiabilidade dos dados antes de investir em novas funcionalidades Pro.** Para um produto de saúde, uma previsão incoerente ou um registro aparentemente salvo que desaparece compromete diretamente a confiança.

---

# 1. UX e fluxos

## 🔴 Alto impacto

### 1.1. O Calendário apresenta dias da semana deslocados

**Evidência:** `CalendarScreen.kt:179-195`, função `MonthSection()`.

O cabeçalho começa no domingo.

```kotlin
val sunday = DayOfWeek.SUNDAY
```

Entretanto, o deslocamento do primeiro dia do mês é calculado usando segunda-feira.

```kotlin
val offset =
    (first.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
```

Consequentemente, um mês que começa na segunda-feira tem o dia 1 colocado na coluna de domingo.

**Impacto:** a pessoa pode interpretar incorretamente a data de uma menstruação, relação sexual ou previsão.

**Recomendação:** utilizar a mesma referência de início da semana no cabeçalho e no cálculo do deslocamento. Compartilhar essa lógica com o calendário do onboarding, que já utiliza uma fórmula compatível com domingo em `OnboardingComponents.kt:279-293`.

Adicionar testes para meses iniciados em cada um dos sete dias da semana.

---

### 1.2. A previsão menstrual do Calendário está incorreta

**Evidências:**

- `CalendarScreen.kt:363-373`, `buildCycleDays()`
- `HomeComponents.kt:74-82`, `classifyWeek()`
- `Cycle.kt:37-44`, `createManual()`
- `HomeViewModel.kt:162-191`, `applyCycle()`

O Calendário calcula o próximo período assim.

```kotlin
val nextStart = cycle.endDate.plusDays(1)
val nextEnd = nextStart.plusDays((cycle.cycleLength - 1).toLong())
```

O problema é que `endDate` representa o último dia da menstruação. O código também utiliza a duração do ciclo inteiro para determinar a extensão do período previsto.

Para um ciclo iniciado em 1º de dezembro, com duração de 28 dias e fluxo de 5 dias, o resultado é:

| Informação | Resultado |
|---|---|
| Menstruação registrada | 1 a 5 de dezembro |
| Próximo início calculado pela Home | 29 de dezembro |
| Intervalo tratado como previsto pelo Calendário | 6 de dezembro a 2 de janeiro |
| Intervalo esperado pela própria lógica da Home | 29 de dezembro a 2 de janeiro |

Alguns dias do intervalo incorreto são sobrepostos pelas marcações de fertilidade e ovulação.

**Impacto:** grande parte do mês pode aparecer como período previsto. A faixa semanal da Home possui o mesmo problema.

**Recomendação:** criar uma única função de domínio para gerar as projeções.

- Próximo início calculado a partir de `startDate + cycleLength`.
- Fim previsto calculado a partir do próximo início e de `periodLength`.
- Mesma projeção consumida pela Home, Calendário e lembretes.

Considero este um **bloqueador de publicação**.

---

### 1.3. O onboarding descarta informações importantes

**Evidências:**

- `OnboardingModels.kt:125-227`
- `OnboardingScreen.kt:94-127`
- `OnboardingViewModel.kt:14-57`

O onboarding pergunta sobre:

- Uso de contraceptivos.
- SOP e endometriose.
- Semana de gravidez.
- Tempo tentando engravidar.
- Conhecimento sobre dias férteis.
- Uso de vitaminas pré-natais.

Entretanto, `OnboardingAnswers` não possui campos para essas respostas. Os handlers de `SingleChoice` persistem apenas `goal`, enquanto o `WheelPicker` ignora `semanaGravidez`.

Uma pessoa pode informar que possui SOP, concluir o onboarding e entrar no aplicativo sem os blocos clínicos correspondentes.

**Impacto:** esforço desperdiçado, falsa expectativa de personalização e necessidade de responder novamente no Perfil.

**Recomendação:**

| Resposta | Comportamento esperado |
|---|---|
| SOP ou endometriose | Inicializar o Perfil Clínico com confirmação |
| Uso de contraceptivo | Oferecer cadastro complementar do método |
| Acompanhamento de gravidez | Abrir configuração de gravidez |
| Tentando engravidar | Personalizar atalhos e informações da Home |
| Perguntas educativas sem utilização | Tornar opcionais ou remover |

A personalização prometida precisa ser perceptível na primeira abertura da Home.

---

### 1.4. O modo gravidez não altera a experiência principal

**Evidências:**

- `CycleTrackApp.kt:220-239`
- `HomeScreen.kt:106-160`
- `PregnancyViewModel.kt:24-90`
- `CycleReminderManager.kt:30-56`

A gravidez ativa é carregada pelo `PregnancyViewModel`, mas a Home não observa esse estado.

Mesmo com gravidez cadastrada, a interface principal continua preparada para exibir:

- Próxima menstruação.
- Ovulação.
- Janela fértil.
- Alerta de atraso.
- Atalhos relacionados à menstruação.

Os lembretes de ciclo também não consultam a gravidez ativa.

**Impacto:** a experiência pode ser inadequada e emocionalmente desconfortável, inclusive durante transições relacionadas ao encerramento da gravidez.

**Recomendação:** criar um estado de acompanhamento compartilhado que determine a composição da Home e os lembretes aplicáveis.

| Contexto | Informação principal |
|---|---|
| Acompanhamento menstrual | Dia do ciclo e próxima menstruação |
| Tentando engravidar | Estimativas de fertilidade e registros relevantes |
| Gravidez ativa | Semana gestacional e data prevista |
| Ciclo irregular ou perimenopausa | Histórico e sintomas, com menor destaque para previsões |

Ao encerrar a gravidez, permitir que a pessoa escolha quando retomar o acompanhamento menstrual.

---

### 1.5. Insights pode informar que não existem sintomas mesmo com registros salvos

**Evidências:**

- `InsightsScreen.kt:51-74,88-89,247-252`
- `SymptomViewModel.kt:29-59`
- `CycleTrackApp.kt:219`

`InsightsScreen` recebe uma instância de `SymptomViewModel` e observa `symptoms`.

Esse StateFlow começa vazio. A tela de Insights não chama um carregamento de histórico, e `loadSymptoms()` busca somente uma data específica.

Também existem valores padrão de 28 e 5 dias usados como médias quando não há ciclos em `InsightsScreen.kt:78-87`.

**Impacto:** indicadores de dias registrados, sintomas anotados e sintomas frequentes podem permanecer zerados. As médias padrão podem parecer resultados pessoais.

**Recomendação:** criar um `InsightsViewModel` próprio, com carregamento do intervalo analisado, agregações e estados explícitos de carregamento, ausência de histórico e erro.

Quando não houver dados suficientes, mostrar “Ainda não há registros suficientes” no lugar de médias inventadas.

---

### 1.6. O fluxo de registro permite combinações contraditórias

**Evidências:**

- `LoggingScreen.kt:389-406,449-464,575-592`
- `SymptomViewModel.kt:66-90`
- `ContraceptiveViewModel.kt:184-211`
- `ClinicalReportCalculator.kt:217-221`

Todos os chips genéricos utilizam alternância independente. Isso permite selecionar simultaneamente opções como:

- Nenhum fluxo e fluxo intenso.
- Teste positivo e negativo.
- Não fiz sexo e sexo com proteção.
- Tomei a pílula e esqueci a pílula.

O relatório resolve parte das contradições de fluxo selecionando o registro mais intenso.

**Impacto:** histórico ambíguo e relatórios potencialmente inconsistentes com a intenção da pessoa.

**Recomendação:** definir regras de seleção por categoria no domínio.

| Categoria | Comportamento sugerido |
|---|---|
| Fluxo diário | Seleção única |
| Resultado de um teste | Seleção única por teste |
| Sintomas | Seleção múltipla |
| Sexo | Seleção múltipla, com exclusividade para “Não fiz sexo” |
| Pílula | Estado por dose e método, permitindo correção |

A regra deve ser aplicada também na persistência, evitando que outras telas criem estados incompatíveis.

---

### 1.7. O registro automático pode sobrescrever entradas durante a digitação

**Evidências:**

- `LoggingScreen.kt:277-285,470-480,539-549,601-619`
- `SymptomViewModel.kt:130-154,173-198`

Cada caractere digitado em notas, peso e temperatura inicia uma gravação.

Quando `symptoms` muda, um `LaunchedEffect` sobrescreve todos os campos locais com os valores persistidos.

Além disso, uma conversão numérica inválida produz `null`, que `saveMeasurement()` interpreta como exclusão.

**Impacto:** risco de interrupção da digitação, perda de casas decimais, sobrescrita de notas e remoção involuntária de uma medida anterior.

**Recomendação:**

- Manter o texto em edição separado do valor persistido.
- Aplicar `debounce` nas notas.
- Validar medidas antes de gravar.
- Diferenciar campo vazio de entrada inválida.
- Exibir “Salvando…”, “Salvo” ou “Não foi possível salvar”.
- Serializar gravações relacionadas ao mesmo campo e data.

---

### 1.8. A exclusão de dados pode falhar sem comunicar corretamente o resultado

**Evidências:**

- `DeleteAllUserDataUseCaseImpl.kt:40-84`
- `AuthViewModel.kt:156-188`
- `ProfileScreen.kt:351-397`
- `CycleDao.kt:132-142`
- `SymptomDao.kt:104-114`

O aplicativo possui uma confirmação de exclusão bem estruturada. Entretanto, encontrei três problemas posteriores à confirmação.

1. Os DAOs capturam falhas de exclusão sem propagá-las.
2. O caso de uso tenta excluir a conta de autenticação mesmo quando uma etapa clínica falhou.
3. O diálogo é fechado independentemente do resultado, inclusive quando a mensagem de erro deveria permanecer visível.

Também não encontrei cancelamento global dos lembretes agendados no fluxo de saída ou exclusão. `ReminderWorker.kt:16-21` exibe a notificação usando os dados recebidos pelo WorkManager.

**Impacto:** a pessoa pode acreditar que apagou todos os dados e continuar recebendo notificações ou manter registros locais residuais.

**Recomendação:** tratar a exclusão como uma operação auditável, com confirmação por etapa, cancelamento de lembretes, limpeza das preferências associadas e comunicação explícita de sucesso parcial.

Para um aplicativo que utiliza privacidade como diferencial, considero esse fluxo prioritário.

---

## 🟠 Médio impacto

### 1.9. Seis abas são excessivas para a estrutura atual

**Evidência:** `CycleTrackApp.kt:101-112,138-159`.

Minha recomendação é reduzir para **cinco destinos principais**.

| Aba atual | Decisão | Justificativa |
|---|---|---|
| Início | Manter | Consulta diária |
| Calendário | Manter | Histórico e interação por data |
| Registrar | Manter | Principal ação recorrente |
| Conteúdo | Consolidar | Pode compartilhar espaço com Insights |
| Insights | Ampliar | Análises, relatórios e educação |
| Perfil | Manter | Conta, preferências e personalização |

A navegação proposta seria:

```text
 Início    Calendário    Registrar    Insights    Perfil
                            ＋
```

Dentro de Insights, utilizaria três seções.

```text
 Meus dados    Relatórios    Aprender
```

`ContentScreen.kt:42-84` já organiza os artigos em categorias, facilitando essa transferência.

A aba Registrar deve permanecer acessível diretamente, com destaque visual moderado. Evitaria colocar gravidez ou contraceptivos como abas permanentes, pois sua relevância depende do perfil individual.

---

### 1.10. Os atalhos para Sexo, Teste e Sintomas foram corrigidos, mas continuam frágeis

**Evidências:**

- `HomeComponents.kt:151-164`
- `LoggingSection.kt:10-17`
- `CycleTrackApp.kt:194-218`
- `LoggingScreen.kt:243-270`

A correção existente está coerente no código atual.

| Atalho | Destino encontrado | Avaliação |
|---|---|---|
| Sintomas | `LoggingSection.SYMPTOMS` | Correto |
| Sexo | `LoggingSection.SEX` | Correto |
| Teste | `LoggingSection.PREGNANCY_TEST` | Correto |
| Editar menstruação | Registro genérico | Incompleto |
| Registrar dor ou crise | Registro genérico | Incompleto |

O problema estrutural é que `flatItemKeys` reproduz manualmente a ordem dos elementos da `LazyColumn`. O próprio comentário nas linhas 246-248 alerta sobre essa dependência.

Uma nova seção pode deslocar todos os índices posteriores.

Há também uma diferença de navegação. `Routes.LOGGING_SECTION` não está em `bottomItems()`, portanto a barra inferior desaparece quando o registro é aberto por um atalho.

**Recomendação:**

- Utilizar uma única representação das seções visíveis.
- Gerar a lista e o índice de rolagem a partir dessa representação.
- Adicionar destinos `PERIOD`, `PAIN` e `FLOW`.
- Tratar `logging/{section}` como parte da aba Registrar.
- Criar testes de navegação para cada combinação de atalhos e condições clínicas.

---

### 1.11. “Mostrar todos os sintomas” expande conteúdo demais

**Evidências:** `LoggingScreen.kt:93-213,484-595`.

A tela reúne:

- Blocos básicos.
- Sete blocos clínicos.
- Temperatura basal.
- Nove categorias adicionais.
- Peso e temperatura.
- Registro condicional de pílula.

`showAll` habilita simultaneamente todas as categorias e todos os blocos clínicos, inclusive os que não fazem parte do perfil da pessoa.

Ao entrar pelo atalho Sexo, por exemplo, também são reveladas seções relacionadas a endometriose, SOP, TDPM e perimenopausa.

**Impacto:** rolagem excessiva, dificuldade de localização e possível interpretação de que aquelas condições se aplicam à pessoa.

**Recomendação:** substituir o controle binário por divulgação progressiva.

```text
Registrar hoje
────────────────────────────
Menstruação e fluxo
Dor
Sintomas frequentes
Meu método contraceptivo

Outros registros
  Humor                  >
  Sexo e libido           >
  Testes                  >
  Medidas corporais       >
  Mais sintomas           >

Personalizar meu registro
```

Os blocos clínicos habilitados pelo Perfil devem aparecer diretamente. Um atalho deve abrir somente sua categoria correspondente.

---

### 1.12. O onboarding é longo e possui restrições incompatíveis com o público

**Evidências:**

- `OnboardingModels.kt:73-121,125-255`
- `OnboardingComponents.kt:235-258,267-345,508-519`
- `OnboardingScreen.kt:48-64`

O fluxo possui entre **14 e 16 etapas**, dependendo do objetivo escolhido.

Problemas concretos:

- Ano de nascimento limitado a 1950–2010, excluindo parte do público adolescente em 2026.
- Ciclo limitado a 21–40 dias.
- Duração menstrual limitada a 3–7 dias.
- Calendário de última menstruação restrito ao mês atual.
- Data inicial preselecionada como três dias atrás.
- Seleção de altura e peso com valores predefinidos.
- Carregamento percentual artificial de aproximadamente 1,65 segundo.
- Duas telas consecutivas de conclusão.

`WheelPickerScreen()` apresenta uma lista vertical de opções. A escolha do ano de nascimento pode exigir uma rolagem longa.

**Recomendação:** reduzir o caminho essencial para aproximadamente seis etapas.

1. Boas-vindas e privacidade.
2. Objetivo.
3. Última menstruação, com opção “Não lembro”.
4. Características do ciclo, incluindo “Irregular” e “Não sei”.
5. Personalização opcional.
6. Resumo e entrada no aplicativo.

Altura, peso e informações complementares podem ser solicitados posteriormente, quando forem úteis.

---

### 1.13. Registrar ciclos anteriores e editar menstruação são promessas incompletas

**Evidências:**

- `HomeScreen.kt:438-443`
- `HomeComponents.kt:154,232-238`
- `LoggingScreen.kt:342-352,370-385`
- `SymptomViewModel.kt:215-275`

“Registrar ciclos anteriores” leva à tela que oferece somente os últimos 14 dias.

“Editar menstruação” abre o mesmo fluxo de registro, cujo botão principal registra um início. Não encontrei nessa tela uma operação explícita para corrigir a data de um ciclo existente.

O preenchimento retroativo também compara a data somente com o ciclo mais recente e cria um novo identificador.

**Impacto:** dificuldade para corrigir erros e completar o histórico necessário às previsões. Existe risco de ciclos duplicados ao repetir um registro anterior.

**Recomendação:** criar um fluxo dedicado de edição menstrual com calendário mensal, início, término, edição e exclusão com confirmação. Para inserções históricas, recalcular os intervalos usando os ciclos imediatamente anterior e posterior.

---

### 1.14. Trocar de conta pode pular o onboarding

**Evidências:** `OnboardingPrefs.kt:5-18`, `CycleTrackApp.kt:130,165-188`, `UserProfileRepositoryImpl.kt:45-57`.

O estado de conclusão do onboarding é uma preferência global do aparelho. O perfil já possui `onboardingCompleted` associado ao usuário.

**Impacto:** uma segunda conta pode entrar diretamente na Home sem ter configurado seu ciclo.

**Recomendação:** utilizar `UserProfile.onboardingCompleted` como fonte de verdade por usuário e atualizar o estado quando a autenticação mudar.

---

### 1.15. O modo Parceiro ainda contém uma simulação acessível

**Evidências:** `ProfileScreen.kt:289-294`, `PartnerScreen.kt:197-244`, `PartnerViewModel.kt:44-80`.

A interface oferece um convite, mas a aceitação é simulada localmente. O texto informa que se trata de uma simulação, o que reduz a ambiguidade.

**Impacto:** uma funcionalidade experimental aparece entre os recursos principais de um aplicativo que promete privacidade.

**Recomendação:** restringir a simulação a builds de desenvolvimento e ocultar a entrada na versão comercial até existir um fluxo completo de compartilhamento.

---

# 2. Design e Design System

## 🔴 Alto impacto

### 2.1. O modo escuro está implementado no tema, porém incompleto nas telas

**Evidências:**

- `Theme.kt:36-98,215-268,294-319`
- `MainActivity.kt:22-28`
- `OnboardingComponents.kt:56-60,193-225,247-255,310-329`
- `OnboardingScreen.kt:40-87`

O aplicativo possui `LightColorScheme`, `DarkColorScheme` e integração com `isSystemInDarkTheme()`. Essa fundação está correta.

O problema está na aplicação das cores.

```kotlin
private val CardGray = Color(0xFFF5F5F5)
private val LightRose = Color(0xFFF9E3EC)
```

No `WheelPickerScreen`, o fundo é quase branco e o texto herda a cor do tema. Em modo escuro, o texto pode ficar quase branco sobre um fundo igualmente claro.

O calendário do onboarding utiliza `Color.Black` sobre fundo transparente para dias não selecionados.

**Recomendação:** substituir as cores locais pelos pares semânticos do tema.

| Atual | Substituição sugerida |
|---|---|
| `CardGray` | `surfaceVariant` |
| `Color.Gray` | `onSurfaceVariant` |
| `Color.Black` | `onSurface` |
| `LightRose` | `primaryContainer` |
| Branco fixo em botões | `onPrimary` |
| Rosa local | `primary` |

Criar variantes específicas para cores de fase, categorias e trimestres nos dois temas.

---

### 2.2. Contraste insuficiente no Calendário

**Evidências:** `CalendarScreen.kt:267-303`, `Theme.kt:264-268,294-297`, `HomeComponents.kt:113-135`.

Calculei o contraste das cores declaradas no código, considerando texto branco e, para a transparência, a superfície branca do tema claro.

| Elemento | Cor de fundo | Contraste aproximado |
|---|---|---:|
| Menstruação | `#CC1262` | 5,48:1 |
| Janela fértil | `#4BAF4F` | 2,78:1 |
| Ovulação | `#F59E0B` | 2,15:1 |
| Período previsto | Rosa com 35% de opacidade | 1,85:1 |

Os três últimos resultados são especialmente problemáticos para números pequenos.

**Impacto:** pessoas com baixa visão ou utilizando o celular sob iluminação intensa podem ter dificuldade para identificar os dias.

**Recomendação:** criar cores de conteúdo específicas para cada fase, utilizar texto escuro nos fundos claros e distinguir previsões por contorno ou padrão visual.

O estado de um dia também deve ser compreensível sem depender exclusivamente da cor.

---

### 2.3. Chips e datas têm acessibilidade semântica insuficiente

**Evidências:**

- `LoggingScreen.kt:680-695`, `LogChip()`
- `CalendarScreen.kt:275-304`, `DayCell()`
- `HomeComponents.kt:124-136`, `WeeklyDateStrip()`
- `OnboardingComponents.kt:314-329`

Os dias utilizam círculos de 34 dp. Os chips são implementados com `Box.clickable`, sem semântica explícita de seleção.

Embora o Compose possa ampliar a área efetiva de toque em determinadas situações, o código não garante uma distribuição confortável entre controles adjacentes.

Também não há uma descrição completa como “15 de dezembro, terça-feira, período previsto”.

**Recomendação:**

- Buscar alvos de toque de 48 dp sempre que possível.
- Manter o círculo visual menor dentro de uma célula interativa maior.
- Utilizar `FilterChip`, `selectable` ou `toggleable`.
- Informar estado selecionado e descrição contextual ao TalkBack.
- Adicionar semântica acessível aos gráficos desenhados com `Canvas`.

O uso de `contentDescription = null` em ícones decorativos acompanhados de texto é adequado. O foco deve estar nos elementos interativos e informativos.

---

## 🟠 Médio impacto

### 2.4. O Design System existe, mas ainda não funciona como contrato visual

**Evidências:** `Theme.kt:245-325,418-472`, `OnboardingComponents.kt`, `PartnerScreen.kt:52-111`, `HomeComponents.kt:151-188`.

`CycleTrackColors` e `CycleTrackDimens` já cobrem boa parte das necessidades visuais. Home, Registro e telas clínicas utilizam esses componentes com frequência.

As principais exceções são:

| Tela | Inconsistência |
|---|---|
| Onboarding | Paleta própria, espaçamentos e fontes fixos |
| Parceiro | `partnerTeal` definido localmente |
| Home | Diversos tamanhos fixos de texto e componentes |
| Assinatura | Altura de botão definida diretamente |
| Registro | Chips personalizados e alturas específicas |

Por exemplo, `partnerTeal` em `PartnerScreen.kt:52` repete uma cor já existente como `brandTeal` em `Theme.kt:317`.

**Recomendação:** consolidar componentes compartilhados para os padrões que se repetem.

```text
CycleTrackTopBar
CycleTrackSectionCard
CycleTrackPrimaryButton
CycleTrackSelectionChip
CycleTrackEmptyState
CycleTrackDateCell
CycleTrackStatusBanner
```

Priorizar padrões realmente recorrentes para evitar uma camada excessiva de abstrações.

---

### 2.5. Cabeçalhos e navegação de retorno são inconsistentes

**Evidências:**

- `ClinicalProfileScreen.kt:89-99`
- `ReportsScreen.kt:140-150`
- `SubscriptionScreen.kt:72-82`
- `ContraceptiveScreen.kt:97-107`
- `PregnancyScreen.kt:76-84`
- `CycleSettingsScreen.kt:99-109`

As telas secundárias repetem uma `Row` com `IconButton` e título dentro da lista rolável.

Isso permite que o botão Voltar desapareça durante a rolagem. Algumas telas usam `Icons.Filled.ArrowBack`, enquanto Gravidez e Onboarding já utilizam `Icons.AutoMirrored.Filled.ArrowBack`.

**Recomendação:** adotar uma `TopAppBar` compartilhada com o ícone `AutoMirrored`, título consistente, tratamento de insets e comportamento de rolagem definido.

Migrar primeiro Relatórios, Perfil Clínico, Contraceptivo e Assinatura.

---

### 2.6. Os atalhos da Home são frágeis com fontes ampliadas

**Evidência:** `HomeComponents.kt:160-188`.

Cada rótulo recebe dimensões fixas.

```kotlin
Modifier.size(width = 72.dp, height = 32.dp)
```

“Editar menstruação” já é um texto relativamente longo em português. O aumento da fonte do sistema pode provocar truncamento ou sobreposição.

**Recomendação:** usar distribuição por `weight(1f)`, altura adaptável e rótulos curtos. Validar a Home com fontes ampliadas e telas pequenas.

---

## 🟡 Baixo impacto

### 2.7. Há inconsistências de localização

**Evidência:** `SymptomViewModel.kt:231-274`.

Mensagens como “Menstruação registrada” e “Ciclo anterior registrado” estão escritas diretamente em português dentro do ViewModel.

O restante da interface utiliza predominantemente `stringResource()`.

**Recomendação:** retornar eventos tipados, como `PeriodAlreadyLogged` e `PeriodCreated`, resolvendo a tradução na apresentação.

---

# 3. Layout e posicionamento

## 🔴 Alto impacto

### 3.1. A Home possui informação redundante e um estado vazio tardio

**Evidências:** `HomeScreen.kt:172-475`, `HomeViewModel.kt:111-119`.

A ordem atual é aproximadamente:

1. Saudação e data.
2. Faixa semanal.
3. Anel com dia do ciclo.
4. Atalhos.
5. Alertas condicionais.
6. Relatórios.
7. Método contraceptivo.
8. Ovulação e janela fértil.
9. Título de previsões.
10. Outro card de ovulação.
11. Aviso sobre previsões.
12. Estado de histórico insuficiente.

A ovulação é exibida duas vezes. Quando não existem ciclos, o estado do ViewModel continua com `dayOfCycle = 1`, e a interface pode apresentar “Dia 1 do ciclo” antes da explicação sobre a ausência de histórico.

**Impacto:** excesso de informação para usuários recorrentes e orientação insuficiente para quem está começando.

**Proposta de organização da Home:**

```text
┌─────────────────────────────────┐
│ Hoje, 15 de dezembro            │
│ D   S   T   Q   Q   S   S       │
│ 13  14  15  16  17  18  19      │
├─────────────────────────────────┤
│                                 │
│   Dia 15 do ciclo               │
│   Próxima menstruação estimada  │
│   29 de dezembro                │
│                                 │
├─────────────────────────────────┤
│ + Menstruação  Sintomas  Sexo   │
│                 Testes          │
├─────────────────────────────────┤
│ Meu acompanhamento              │
│ Método ativo / ação do dia      │
├─────────────────────────────────┤
│ Previsões                       │
│ Ovulação e janela fértil        │
│ Nível de confiança              │
├─────────────────────────────────┤
│ Relatórios e análises         › │
└─────────────────────────────────┘
```

Para pessoas sem histórico, substituir o card principal por um estado orientado à primeira ação.

---

### 3.2. Selecionar uma data na Home não produz uma ação útil

**Evidências:** `HomeScreen.kt:144-145,187-193,254-256`, `HomeComponents.kt:87-139`.

A Home mantém `selectedDay`, mas o componente `WeeklyDateStrip` não utiliza o parâmetro `selected` para destacar a escolha.

O registro aberto pelos atalhos também começa em `LocalDate.now()`.

**Impacto:** uma pessoa pode tocar em ontem, acreditar que está registrando sintomas de ontem e acabar salvando informações de hoje.

**Recomendação:** destacar a data selecionada, atualizar o resumo correspondente e enviar a data como argumento para o Registro.

Nunca permitir que a data visualmente selecionada e a data de gravação sejam diferentes sem indicação explícita.

---

### 3.3. O método contraceptivo ativo fica atrás de uma oferta de relatório

**Evidência:** `HomeScreen.kt:299-362`.

O card de relatórios aparece antes do método contraceptivo, independentemente do contexto de uso.

Para alguém que acompanha diariamente uma pílula, a ação relacionada ao método provavelmente possui maior frequência de utilização.

**Recomendação:** quando houver método ativo, colocar a ação relevante imediatamente após os atalhos.

- Pílula — registrar dose.
- Injetável — próxima aplicação cadastrada.
- DIU ou implante — data importante registrada.

Manter o card de relatórios mais abaixo ou dentro de Insights.

---

### 3.4. O histórico contraceptivo desaparece quando não há método ativo

**Evidência:** `ContraceptiveScreen.kt:116-159`.

A renderização do histórico está dentro do ramo em que existe um método ativo.

```kotlin
if (active == null) {
    // Estado vazio
} else {
    // Método ativo
    // Histórico
}
```

Se a pessoa encerrar seu último método, o histórico deixa de ser apresentado nessa tela, mesmo existindo registros anteriores.

**Impacto:** impressão de perda de dados e comprometimento do valor de uma funcionalidade Pro.

**Recomendação:** renderizar o histórico independentemente da existência de um método ativo.

```text
Método atual
  Nenhum método ativo
  + Adicionar método

Histórico
  DIU — encerrado
  Pílula — encerrada
  Ver histórico completo · Pro
```

---

## 🟠 Médio impacto

### 3.5. O Calendário abre no mês anterior e oferece pouca interação

**Evidências:** `CalendarScreen.kt:87-110,134-151,226-255`.

A lista contém um primeiro item para a legenda, seguido pelos meses. O código chama `scrollToItem(MONTHS_BACK)`, ignorando esse item adicional.

O índice do mês atual deveria considerar a legenda.

Além disso, o detalhe de cada dia apresenta data, dia do ciclo e classificação, mas não oferece registro ou edição.

**Recomendação:**

- Corrigir o índice inicial.
- Exibir mês e ano.
- Incluir botão “Hoje”.
- Manter a legenda acessível sem exigir rolagem até o início do histórico.
- Exibir os registros reais do dia selecionado.
- Adicionar “Registrar neste dia” e “Editar registros”.

O calendário oferece 12 meses anteriores, mas `HomeViewModel.kt:62-79` carrega apenas seis ciclos recentes. Separaria a consulta do histórico da consulta usada para calcular previsões.

---

### 3.6. O Perfil mistura acompanhamento de saúde com configurações

**Evidências:** `ProfileScreen.kt:163-331`, `CycleTrackApp.kt:220-236`.

Há uma nuance importante em relação à descoberta. **Relatórios e método contraceptivo já possuem atalhos diretos na Home.** Gravidez e Perfil Clínico continuam dependentes principalmente do Perfil.

A seção “Preferências” reúne funcionalidades com finalidades bastante diferentes.

Minha proposta:

| Grupo | Itens |
|---|---|
| Meu acompanhamento | Objetivo, ciclo, gravidez, método contraceptivo |
| Saúde | Perfil clínico, condições, medicações |
| Relatórios e dados | Relatório clínico, exportação, assinatura |
| Preferências | Lembretes, idioma, unidades |
| Conta e privacidade | Conta, privacidade, sair, excluir dados |

Incluir um acesso contextual a “Personalizar meu registro” na tela Registrar, levando diretamente ao Perfil Clínico.

A exclusão de dados deve permanecer no final, visualmente separada das ações comuns.

---

### 3.7. A tela de Gravidez possui boa hierarquia interna, mas precisa de validações

**Evidências:** `PregnancyScreen.kt:92-130,139-207,212-258`.

A ordem do card ativo faz sentido. Semana gestacional, progresso e data prevista aparecem antes dos controles administrativos.

A confirmação para encerrar a gravidez também é um ponto positivo.

Os principais problemas são:

- A tela depende do Perfil para ser descoberta.
- O formulário aceita qualquer combinação de datas não nulas.
- O progresso utiliza a data inicial mesmo quando a data prevista foi corrigida manualmente.
- A edição é fechada antes da confirmação de persistência.

**Recomendação:** manter a estrutura do card, validar a coerência entre datas, comunicar qual data orienta os cálculos e aguardar o resultado da gravação antes de fechar a edição.

Dar menor destaque visual à ação de encerramento em relação à edição rotineira.

---

### 3.8. O paywall de relatórios está razoavelmente posicionado, mas a promessa precisa ser mais clara

**Evidências:**

- `ReportsScreen.kt:153-226,257-307`
- `SubscriptionScreen.kt:45-49,104-169`
- `ClinicalReportFormatter.kt:120-139`
- `res/values-pt/strings.xml:31-32,97-109,167-174`

Pontos positivos:

- Resumo gratuito de 30 dias.
- Períodos Pro identificados antes da seleção.
- Conteúdo detalhado com CTA contextual.
- Ausência de interrupção comercial no registro diário.

O problema começa na Home, que promete “Gere seu relatório clínico em PDF” sem indicar previamente que o recurso exige assinatura.

A assinatura oferece “Exportação em CSV dos seus registros”, enquanto o CSV atualmente contém a matriz de sangramento e dor dos dias considerados relevantes.

O histórico contraceptivo também não aparece na lista de benefícios da assinatura.

**Recomendação:**

| Local | Texto ou comportamento sugerido |
|---|---|
| Home | “Veja seu resumo de saúde” |
| Relatórios | “Resumo gratuito dos últimos 30 dias” |
| PDF | “Gerar relatório clínico · Pro” |
| CSV | “Exportar histórico de sangramento e dor · Pro” |
| Assinatura | Incluir histórico completo de métodos contraceptivos |

A proposta comercial ficará mais transparente sem aumentar a quantidade de CTAs.

---

### 3.9. O estado da assinatura pode causar uma experiência frustrante

**Evidências:** `BillingManager.kt:49-54,98-108,126-149`, `SubscriptionScreen.kt:139-160`, `ContraceptiveViewModel.kt:31-53`.

O botão de assinatura pode permanecer habilitado sem preço carregado. Quando `productDetails` é nulo, `launchPurchase()` inicia uma consulta e retorna sem abrir a compra.

O preço apresentado também utiliza apenas `formattedPrice` da primeira fase disponível.

Outro problema é que o `ContraceptiveViewModel` observa `isPro`, mas a inicialização do Billing está nos ViewModels de Relatórios e Assinatura.

**Impacto:** toque aparentemente sem resultado e possível bloqueio temporário do histórico para assinantes que entram diretamente em Contraceptivos.

**Recomendação:** centralizar a inicialização da assinatura e expor estados explícitos.

- Consultando assinatura.
- Gratuito.
- Pro ativo.
- Produto indisponível.
- Erro de conexão.

Exibir preço, periodicidade e eventuais condições promocionais antes de habilitar a compra.

---

### 3.10. Falta feedback nas exportações

**Evidências:** `ProfileScreen.kt:126-142`, `ReportsScreen.kt:104-128`.

A exportação JSON registra falhas no log sem informar o usuário. PDF e CSV não apresentam feedback explícito de conclusão ou tratamento local de erro de escrita.

O botão “Gerar e compartilhar PDF” utiliza `CreateDocument`, que oferece o fluxo de salvar arquivo.

**Recomendação:** separar “Salvar PDF” e “Compartilhar”, apresentar progresso e confirmar a conclusão.

Também informar que o arquivo exportado contém dados pessoais e passa a ficar disponível no destino escolhido.

---

# 4. Arquitetura

## 🔴 Alto impacto

### 4.1. Os DAOs Realm ocultam falhas de persistência

**Evidências:**

- `CycleDao.kt:14-26,87-100,132-142`
- `SymptomDao.kt:43-55,74-114`
- `ContraceptiveMethodDao.kt:47-79`
- `ClinicalProfileDao.kt:27-46`
- `PregnancyDao.kt:61-92`

O padrão encontrado repetidamente é:

```kotlin
try {
    realm.executeTransaction {
        it.insertOrUpdate(entity)
    }
} catch (e: Exception) {
    // Falha silenciosa
}
```

Consultas também convertem exceções em `emptyList()`, `null` ou zero.

**Impacto:** a apresentação recebe uma aparência de sucesso mesmo quando o Realm falha.

Por exemplo, `SymptomViewModel.kt:83-84` adiciona o sintoma ao StateFlow depois da chamada ao repositório, independentemente de a persistência ter funcionado.

Isso pode produzir o seguinte fluxo:

```text
Usuária seleciona sintoma
          ↓
DAO tenta gravar e falha
          ↓
Exceção é descartada
          ↓
ViewModel mostra sintoma selecionado
          ↓
Usuária reabre o aplicativo
          ↓
Registro desaparece
```

**Recomendação:**

- Propagar falhas de persistência.
- Diferenciar ausência de dados de erro de leitura.
- Mapear exceções em erros de domínio.
- Atualizar a UI após confirmação da gravação.
- Preservar o cancelamento das coroutines.

É a melhoria de engenharia com maior impacto transversal no aplicativo.

---

### 4.2. As instâncias do Realm não são fechadas adequadamente

**Evidências:** `CycleDao.kt:11-23`, `SymptomDao.kt:11-23`, `PregnancyDao.kt:12-25`, `ContraceptiveMethodDao.kt:12-25`.

Os nove DAOs seguem o padrão de aquisição de uma instância mediante propriedade calculada.

```kotlin
private val realm: Realm
    get() = Realm.getDefaultInstance()
```

Pontos positivos:

- Operações de banco executadas predominantemente em `Dispatchers.IO`.
- Uso de `copyFromRealm()` nas consultas analisadas.
- Conversão para modelos de domínio nos repositórios.

O problema é a ausência de `close()` ou `use` correspondente às aquisições.

**Impacto:** retenção de instâncias e recursos do banco, especialmente relevante em uma tela que executa gravações a cada caractere.

**Recomendação:** encapsular a aquisição, utilização e fechamento dentro do mesmo contexto de execução.

```kotlin
withContext(ioDispatcher) {
    Realm.getDefaultInstance().use { realm ->
        // Consulta, cópia ou transação
    }
}
```

Manter objetos gerenciados restritos ao bloco e retornar somente objetos desvinculados.

---

### 4.3. O estado não é sincronizado adequadamente entre destinos

**Evidências:**

- `CycleTrackApp.kt:194-280`
- `ClinicalProfileViewModel.kt:34-50`
- `ContraceptiveViewModel.kt:52-78`
- `AddContraceptiveMethodScreen.kt:291-296`
- `HomeScreen.kt:118-129`

Os ViewModels são obtidos por `hiltViewModel()` em destinos diferentes. Os dados clínicos e contraceptivos são carregados principalmente no `init`.

A Home atualiza o ciclo ao retornar ao primeiro plano, mas não atualiza explicitamente as condições clínicas nem o método contraceptivo.

No cadastro de método, a tela dispara a gravação e imediatamente chama `onBack()`.

**Impacto:** o método recém-cadastrado pode não aparecer imediatamente. Alterações no Perfil Clínico podem demorar a refletir na Home e no Registro. A gravação iniciada no ViewModel da tela encerrada também fica sujeita ao cancelamento de seu escopo.

**Recomendação:** implementar observação reativa dos dados persistidos.

```text
Realm
  ↓
Repository.observeActiveMethod()
  ↓
ViewModel.stateIn(...)
  ↓
collectAsStateWithLifecycle()
```

Como solução intermediária, aguardar o resultado da gravação antes de navegar e recarregar os dados do destino anterior mediante resultado de navegação.

---

### 4.4. As regras de previsão estão espalhadas por vários componentes

**Evidências:**

- `Cycle.kt:30-48`
- `HomeViewModel.kt:162-191`
- `HomeComponents.kt:54-83`
- `CalendarScreen.kt:334-374`
- `PredictNextPeriodUseCaseImpl.kt:11-14`
- `CalculateOvulationDateUseCaseImpl.kt:11-16`
- `CycleReminderManager.kt:30-56`

Há diversas implementações relacionadas à previsão.

| Componente | Referência utilizada |
|---|---|
| HomeViewModel | Média de até seis ciclos |
| PredictNextPeriodUseCase | Duração do ciclo mais recente |
| Calendário | Fim da menstruação e duração do ciclo |
| Faixa semanal | Mesma lógica do Calendário |
| Lembretes | Dados do ciclo mais recente |

Além disso, `HomeViewModel.applyCycle()` altera a duração na cópia do ciclo atual, mas mantém os campos derivados de ovulação e fertilidade originalmente armazenados nesse objeto.

**Impacto:** nomeadamente a Home, o Calendário e uma notificação podem apresentar datas diferentes.

**Recomendação:** consolidar as regras em um serviço puro de domínio, por exemplo `CyclePredictionCalculator`, com uma saída única para:

- Dia do ciclo.
- Fase.
- Próxima menstruação estimada.
- Janela fértil.
- Ovulação estimada.
- Qualidade dos dados disponíveis.
- Política de exibição de alertas.

A regra `ClinicalProfile.suppressLateCycleAlerts`, já existente em `ClinicalProfile.kt:19-22`, deve ser reutilizada na Home.

---

### 4.5. O relatório pode contabilizar uma nota comum como crise grave

**Evidências:**

- `ClinicalReportCalculator.kt:182-204`
- `ReportsScreen.kt:284-286`
- `ClinicalPdfGenerator.kt:145-168`
- `ClinicalReportCalculatorTest.kt:127-135`

O cálculo inclui em `crisisEvents` qualquer dia com nota preenchida, mesmo quando não existe dor severa ou impacto classificado como crise.

A tela exibe a quantidade total de eventos com o rótulo “Crises graves registradas”.

Uma anotação como “Hoje viajei e dormi melhor” pode aumentar esse contador.

**Impacto:** distorção de uma informação apresentada como clínica.

**Recomendação:** separar notas livres de crises, mantendo ambas disponíveis no documento e calculando a quantidade de crises pelos critérios correspondentes.

Também revisaria a inclusão de notas privadas no PDF, oferecendo uma opção explícita de inclusão antes da exportação.

---

## 🟠 Médio impacto

### 4.6. A Clean Architecture está parcialmente respeitada

A estrutura de pacotes é adequada e os repositórios realizam conversões para modelos de domínio.

**Não encontrei entidades Realm sendo utilizadas diretamente pelos Composables ou pelos ViewModels analisados.** Esse é um ponto positivo.

Entretanto, existem dependências invertidas.

| Arquivo | Dependência problemática |
|---|---|
| `ClinicalReportService.kt:3` | Domínio importa `data.session.UserSession` |
| `DeleteAllUserDataUseCaseImpl.kt:3` | Domínio importa `UserSession` |
| `Pregnancy.kt:3-4` | Modelo de domínio depende de recursos Android |
| `ContraceptiveMethodType.kt:3-4` | Modelo importa `R` e `StringRes` |
| `ContraceptiveEventType.kt:3-4` | Mesmo acoplamento com apresentação |
| `CycleTrackApp.kt:40` | Navegação acessa preferências da camada Data |

**Recomendação:** definir uma interface de sessão no domínio e implementá-la na camada Data. Mover os mapeamentos de enums para recursos Android para a apresentação.

A direção desejada das dependências fica assim:

```text
Presentation ──────► Domain ◄────── Data
                         ▲
                         │
                Regras e contratos
```

O domínio deve poder executar seus testes sem depender de recursos Android ou Firebase.

---

### 4.7. Existem contratos de repositório incompletos

**Evidências:** `CycleRepositoryImpl.kt:16-18`, `CycleDao.kt:58-60,79-85,145-161`.

| Método | Implementação atual |
|---|---|
| `getCycles()` | `flowOf(emptyList())` |
| `getCyclesInRange()` | `emptyList()` |
| `getPredictedCycles()` | `emptyList()` |
| `getCyclesNeedingSync()` | `emptyList()` |
| `getCycleStats()` | `emptyMap()` |
| `hasCycleOnDate()` | `false` |

`SymptomRepositoryImpl.kt:16-18` retorna um Flow que emite uma única consulta, sem acompanhar alterações posteriores.

**Impacto:** um desenvolvedor pode consumir um contrato aparentemente funcional e receber dados vazios sem indicação de implementação pendente.

**Recomendação:** implementar as consultas necessárias ao produto atual e remover os contratos sem finalidade prevista. Priorizar `observeCycles()`, histórico por intervalo e verificação de ciclo por data.

---

### 4.8. ViewModels utilizam StateFlow, mas o estado é fragmentado

**Evidências:** `HomeViewModel.kt:24-60`, `ContraceptiveViewModel.kt:34-50`, `SymptomViewModel.kt:29-43`.

O uso de `asStateFlow()` e `collectAsStateWithLifecycle()` é consistente nas principais telas, o que é positivo.

O problema aparece quando uma mesma operação atualiza vários fluxos independentes. A Home possui estados separados para ciclo, fase, previsão, janela fértil, dia, quantidade de ciclos, carregamento e erro.

**Impacto:** possibilidade de estados intermediários incoerentes e aumento da complexidade dos Composables.

**Recomendação:** consolidar o estado de cada tela.

```kotlin
data class HomeUiState(
    val isLoading: Boolean = true,
    val cycleSummary: CycleSummary? = null,
    val pregnancy: Pregnancy? = null,
    val activeMethod: ContraceptiveMethod? = null,
    val error: UiError? = null
)
```

Tratar eventos transitórios de confirmação e navegação separadamente.

---

### 4.9. Há casos de uso registrados no Hilt sem consumo efetivo

**Evidências:**

- `di/HiltModules.kt:18-115`
- `data/di/UseCaseModule.kt:29-86`
- `data/di/FirebaseModule.kt:22-59`

A configuração Hilt está organizada de forma compreensível. Não identifiquei bindings duplicados para os principais repositórios.

Contudo, não encontrei consumidores de produção fora das declarações e módulos para diversos casos de uso.

- `CalculateCycleDayUseCase`
- `CalculateFertileWindowUseCase`
- `CalculateOvulationDateUseCase`
- `PredictNextPeriodUseCase`
- `GetCurrentCyclePhaseUseCase`
- `GetCycleStatsUseCase`
- `GetSymptomInsightsUseCase`
- `GetSymptomHistoryUseCase`
- `LogSymptomUseCase`

As mesmas responsabilidades são executadas diretamente por ViewModels ou Composables.

`CoroutineModule` também fornece dispatchers nomeados, enquanto os DAOs utilizam `Dispatchers.IO` diretamente.

**Recomendação:**

1. Consolidar os casos de uso de previsão.
2. Reaproveitar ou retirar os casos de uso de Insights.
3. Utilizar os dispatchers injetados.
4. Preferir `@Binds` para interfaces cujas implementações já possuem construtor `@Inject`.

Não faria uma reescrita geral do Hilt.

---

### 4.10. O relatório clínico e o registro genérico utilizam taxonomias diferentes

**Evidências:**

- `LoggingScreen.kt:143-213`
- `ClinicalCatalog.kt:85-100`
- `ClinicalReportCalculator.kt:161-178`

As nove categorias genéricas não participam do cálculo de sintomas frequentes no relatório clínico.

Assim, uma pessoa pode registrar “Cólicas”, “Dor de cabeça” ou “Fadiga” pelo atalho Sintomas e não encontrar esses registros no ranking do relatório.

**Impacto:** percepção de que registros foram perdidos ou de que o relatório Pro não contempla o histórico informado.

**Recomendação:** definir uma taxonomia compartilhada com identificadores estáveis, indicando quais categorias participam de cada análise. Explicar o escopo do relatório na interface.

---

### 4.11. Os testes de interface estão desalinhados com a implementação

**Evidências:**

- `app/src/androidTest/.../LoggingScreenTest.kt:9`
- `app/src/androidTest/.../HomeScreenTest.kt:11`
- `app/src/androidTest/.../CalendarScreenTest.kt:10`
- `app/src/androidTest/.../InsightsScreenTest.kt:8`
- `app/src/androidTest/.../OnboardingFlowTest.kt:10`

Os testes importam classes de `presentation.state`, enquanto os ViewModels atuais estão em `presentation.viewmodel`.

`LoggingScreenTest`, por exemplo, depende de `LoggingViewModel`, mas a implementação atual utiliza `SymptomViewModel`.

Existem testes unitários relevantes de gravidez, relatórios, exclusão e registro menstrual. A cobertura de navegação aparenta estar desatualizada.

**Recomendação:** recuperar primeiro os testes instrumentados dos fluxos críticos.

| Teste | Resultado esperado |
|---|---|
| Home → Sexo | Seção Sexo e libido visível |
| Home → Teste | Seção Testes de gravidez visível |
| Home → Sintomas com SOP | Seção correta apesar dos blocos adicionais |
| Registrar → voltar → Insights | Registro aparece nas estatísticas |
| Calendário mensal | Dia 1 na coluna correta |
| Cadastro de método → voltar | Método ativo atualizado |
| Falha de gravação | Erro visível, sem falsa confirmação |
| Exclusão parcial | Usuário recebe informação precisa |
| Gravidez ativa | Home adaptada e lembretes revisados |

---

## 🟡 Baixo impacto

### 4.12. Há código experimental e rotas sem uso

**Evidências:** `CycleTrackApp.kt:88-90,107-109,294-299`.

`MessagesScreen` e `ChatScreen` possuem rotas registradas, embora tenham sido removidas da navegação principal.

Também existem contratos de sincronização que não parecem necessários ao posicionamento atual de armazenamento local.

**Recomendação:** mover funcionalidades experimentais para uma configuração de desenvolvimento ou remover os caminhos sem uso. Isso reduz o custo de manutenção e deixa o escopo funcional mais evidente.

---

# Top 5 melhorias de maior impacto

Esta seria minha ordem de execução.

| Prioridade | Melhoria | Impacto | Esforço estimado |
|---|---|---|---|
| **1** | Corrigir o Calendário e unificar previsões | Muito alto | Médio |
| **2** | Eliminar falhas silenciosas do Realm e garantir exclusão confiável | Muito alto | Médio/alto |
| **3** | Simplificar o Registro e garantir integridade dos dados | Muito alto | Médio/alto |
| **4** | Refazer o onboarding e personalizar a Home por objetivo | Muito alto | Alto |
| **5** | Reduzir a navegação para cinco abas e reorganizar Insights | Alto | Médio |

## 1º — Confiabilidade das previsões

- Corrigir o deslocamento dos dias da semana.
- Corrigir o intervalo menstrual previsto.
- Centralizar os cálculos no domínio.
- Utilizar as mesmas previsões em todas as telas e lembretes.
- Cobrir os cálculos com testes unitários.

**Critério de conclusão:** Home, Calendário e lembretes apresentam datas coerentes para o mesmo histórico.

## 2º — Persistência e privacidade

- Fechar corretamente as instâncias Realm.
- Propagar falhas dos DAOs.
- Confirmar gravações antes de atualizar a interface.
- Corrigir a exclusão parcial.
- Cancelar lembretes associados à conta.
- Separar conclusão de onboarding por usuário.

**Critério de conclusão:** nenhum fluxo comunica sucesso quando uma operação de persistência falhou.

## 3º — Registro diário

- Eliminar a dependência de `flatItemKeys` mantida manualmente.
- Substituir `showAll` por categorias expansíveis independentes.
- Permitir seleção e edição de qualquer data histórica.
- Impedir combinações contraditórias.
- Melhorar o salvamento de notas e medidas.
- Corrigir Insights e a classificação de crises nos relatórios.

**Critério de conclusão:** registrar um sintoma frequente a partir da Home exige no máximo dois ou três toques e o resultado aparece corretamente nas análises correspondentes.

## 4º — Onboarding e personalização

- Reduzir o fluxo de 14–16 etapas para aproximadamente seis.
- Persistir efetivamente as respostas utilizadas.
- Criar uma experiência específica para gravidez.
- Adaptar a experiência para ciclos irregulares.
- Remover carregamento artificial e telas redundantes.

**Critério de conclusão:** a primeira Home já reflete o objetivo e as preferências informadas.

## 5º — Navegação, hierarquia e acabamento visual

- Consolidar Conteúdo e Insights.
- Reduzir a barra inferior para cinco destinos.
- Eliminar duplicações de cards na Home.
- Destacar o acompanhamento ativo.
- Padronizar cabeçalhos.
- Corrigir contraste, modo escuro e acessibilidade.
- Tornar os benefícios Pro transparentes.

**Critério de conclusão:** as principais tarefas diárias ficam acessíveis sem exploração extensa do Perfil, inclusive em telas pequenas e com fontes ampliadas.

---

## Conclusão

O maior diferencial potencial do CycleTrack é combinar **registro diário simples, privacidade e histórico clínico útil**.

A arquitetura atual permite evoluir nessa direção sem uma reconstrução completa. Eu preservaria Kotlin, Compose, Material 3, Hilt e a organização geral das camadas nesta etapa.

A prioridade imediata seria fazer com que cada informação registrada tenha um destino previsível, cada previsão seja consistente e cada confirmação corresponda a uma operação realmente concluída.

Com essa base resolvida, a simplificação da Home, do onboarding e da navegação terá um efeito muito maior sobre a retenção e a percepção de valor da assinatura Pro.