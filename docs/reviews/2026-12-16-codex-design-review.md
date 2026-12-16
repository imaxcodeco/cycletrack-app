# Revisão de design visual e UI/UX — CycleTrack

16/12/2026 · Android · Jetpack Compose

## Resumo executivo

Priorizar o acesso às ações de entrada e configuração inicial, a leitura do modo Parceiro e a identificação dos controles de duração do ciclo. A revisão é estática, sobre `app/src/main/java/com/seuapp/cycletrack/presentation/ui`. As referências de navegação e ViewModel ficam em pastas irmãs. Sem build ou execução em dispositivo. Cortes são riscos inferidos pelas restrições de layout. Contrastes foram calculados pela razão de luminâncias relativas sRGB, com referência de 4,5:1 para texto comum e 3:1 para texto grande e ícones essenciais.

# 1. Legibilidade, toque e acesso às ações

## 🔴 Alto impacto

### 1.1. [ALTO] Objetivos podem ficar ilegíveis na grade inicial

**Evidências** — `OnboardingComponents.kt:191-232`, `OnboardingModels.kt:99-102`, `res/values-pt/strings.xml:326-329`.

Em 320 dp, descontados 48 dp de margens e 12 dp de intervalo, cada quadrado tem 130 dp. Sobram 30 dp de altura e 98 dp de largura para o texto após padding de 32 dp, ícone de 56 dp e espaço de 12 dp. “Monitorar minha menstruação” e “Acompanhar minha gravidez” podem perder linhas justamente na escolha que define a trilha.

**Recomendação** — Retirar `aspectRatio(1f)`, deixar os cartões crescerem com o texto e usar uma coluna quando a largura útil por cartão ficar abaixo de 144 dp. Preservar o rótulo completo em `labelLarge`, sem reticências.

### 1.2. [ALTO] Etapas do onboarding podem deixar Avançar fora do alcance

**Evidências** — `OnboardingScreen.kt:66-94`, `OnboardingComponents.kt:276-355,370-469,475-518`.

O cabeçalho consome cerca de 84 dp. Em paisagem com 360 dp de altura, os 220 dp dos seletores e os 56 dp do botão já esgotam o restante antes de título, unidades e margens. Só as listas de números rolam. O calendário de até seis semanas e a preparação de notificações também usam colunas sem rolagem externa. A usuária pode ficar sem espaço para continuar.

**Recomendação** — Separar uma barra inferior com botão de altura mínima `buttonHeightLg` e reservar o restante para conteúdo rolável. Limitar a altura das listas internas, manter o calendário inteiro rolável e reduzir a ilustração em paisagem. Testar seis semanas, fonte a 200% e navegação por gestos.

### 1.3. [ALTO] Login pode ocultar a ação de entrar com o teclado aberto

**Evidências** — `SignInScreen.kt:46-133`, `SignUpScreen.kt:68-74`.

Logo de 96 dp, textos, dois campos, erro e ações disputam uma coluna centralizada sem rolagem. Com teclado ou fonte ampliada, a usuária pode perder acesso ao erro, a Entrar ou ao cadastro.

**Recomendação** — Usar rolagem vertical como no cadastro, acomodar os insets do teclado e manter o campo focado visível. Permitir que o botão cresça a partir de 48 dp.

### 1.4. [ALTO] Texto e seta de retorno perdem contraste no modo Parceiro

**Evidências** — `PartnerScreen.kt:52,94-122,160-165,239-244,297-316`, `Theme.kt:317-319`.

Branco sobre turquesa `#1EC4BC` resulta em **2,17:1** nos dois temas. A dificuldade afeta a explicação do compartilhamento, o botão de vincular, a seta e os valores das datas que o parceiro pode ver.

**Recomendação** — Definir `onBrandTeal` com `#103E3C` (5,45:1 sobre o turquesa) e aplicá-lo a texto e ícones dessas áreas. Para o código sobre fundo translúcido em `PartnerScreen.kt:197-206`, usar o par opaco `brandTealContainer/onBrandTealContainer`.

### 1.5. [ALTO] Os controles de duração do ciclo não identificam a ação para o leitor de tela

**Evidências** — `CycleSettingsScreen.kt:211-237`.

Cada sinal é o único conteúdo de uma caixa clicável de 36 dp com `contentDescription = null`. Sem nome, não se distingue aumentar de diminuir nem qual duração será alterada. A área visual pequena também dificulta ajustes repetidos.

**Recomendação** — Usar `IconButton` de 48 dp com círculo interno de 36 dp. Nomear cada ação com o campo, por exemplo “Diminuir duração do ciclo em um dia”, e anunciar o novo valor com unidade.

## 🟠 Médio impacto

### 1.6. [MÉDIO] Mensagens de erro pequenas têm pouco contraste no tema claro

**Evidências** — `Theme.kt:49-58,81-90,174-178`, `SignInScreen.kt:101-107`, `SignUpScreen.kt:139-146`.

O erro em `bodySmall` de 12 sp usa vermelho sobre o fundo da tela. A razão é 3,61:1 no claro e 7,16:1 no escuro. A orientação para corrigir credenciais ou consentimento fica mais difícil de ler no claro.

**Recomendação** — Aplicar `onErrorContainer` sobre `errorContainer` (5,30:1 no claro), com 12 dp de padding e texto em `bodyMedium`. Posicionar erros locais junto ao campo correspondente.

### 1.7. [MÉDIO] A faixa semanal desalinha o dia atual e o anel tem pouco espaço interno

**Evidências** — `HomeComponents.kt:91-132`, `HomeScreen.kt:491-530`, `Theme.kt:130-135,192-196`.

Só hoje ganha uma linha extra de 8 sp, abaixo do mínimo de 11 sp do tema. Isso desloca o círculo em relação aos outros dias. No anel de 104 dp, o traço de 10 dp deixa 84 dp internos para número e legenda, cujas linhas somam 52 sp antes da ampliação. A leitura pode invadir o arco.

**Recomendação** — Reservar a linha de `labelSmall` nas sete colunas, usar `bodyMedium` para números e alinhar os círculos. Dimensionar o anel pelo conteúdo medido ou deslocar a legenda para fora quando faltar espaço.

### 1.8. [MÉDIO] Em telas estreitas, ações de datas competem pelo mesmo espaço

**Evidências** — `PregnancyScreen.kt:107-116,128-135`, `PartnerScreen.kt:302-316,334-344`.

Editar datas e encerrar a gestação têm o mesmo contorno e metade da linha cada. A segunda ação parece tão rotineira quanto a primeira. Na prévia do parceiro, duas datas longas disputam a linha com o nome da janela fértil.

**Recomendação** — Dar largura inteira a Editar datas e mover Encerrar para um `TextButton` separado, com confirmação. Exibir intervalos abaixo do rótulo em largura compacta, permitindo a quebra entre datas.

### 1.9. [MÉDIO] A rota de registro por atalho perde as duas referências visuais de saída

**Evidências** — `navigation/CycleTrackApp.kt:134-140,194-218,251-259`, `LoggingScreen.kt:300-324`.

A barra inferior depende da correspondência com a rota raiz. O atalho abre `LOGGING_SECTION` com o mesmo título de Registro e sem seta. Quem veio da Home ou de Contracepção depende do comando de sistema para voltar.

**Recomendação** — Passar `onBack` apenas na rota parametrizada e renderizar seta com `cd_back` ao lado do título nessa variante. Preservar a raiz sem seta.

# 2. Estados de dados e feedback

## 🟠 Médio impacto

### 2.1. [MÉDIO] Ausência de registros e leitura incompleta têm a mesma aparência

**Impacto** — No Calendário e em Registro, a usuária pode interpretar dados ainda indisponíveis como um dia sem registros. Em Contracepção e Gravidez, falta um estado visual próprio para falhas. As recomendações abaixo tratam do que a interface exibe.

| Tela e evidência | Vazio e próxima ação | Carregamento e erro | Ajuste proposto |
|---|---|---|---|
| Calendário · `CalendarScreen.kt:74-103,110-131` | Grade e legenda sem convite inicial | Atualiza sem indicador ou mensagem de falha | Acima do mês visível, mostrar “Registre sua primeira menstruação” e botão Registrar. Manter a grade e sinalizar atualização ou falha com Recarregar. |
| Registro · `LoggingScreen.kt:230-244,278-291,370-390`, `viewmodel/SymptomViewModel.kt:231-274` | Formulário em branco já permite começar. Ilustração dispensável | Sem progresso na troca de dia. Snackbar para o início menstrual, sem aviso equivalente para falha de leitura dos sintomas | Mostrar progresso junto à data e mensagem com Tentar novamente quando o dia não carregar. Preservar a data selecionada. |
| Contracepção · `ContraceptiveScreen.kt:110-119,188-215` | Título, explicação e Adicionar método, sem ilustração. Ação clara | Indicador circular centralizado com 24 dp de respiro. Sem erro dedicado | Manter o convite para ausência confirmada. Em falha, mostrar “Não conseguimos consultar seu método” com Recarregar. |
| Gravidez · `PregnancyScreen.kt:71-103,162-170,200-206` | Formulário com instrução e Salvar, sem ilustração. Útil para começar | Indicador circular solto no início do item. Sem mensagem própria para falha | Centralizar como em Contracepção e apresentar erro com Recarregar antes de oferecer novo cadastro. |

### 2.2. [MÉDIO] Insights e Relatórios deixam a usuária sem uma próxima ação

| Tela e evidência | Vazio e erro | Carregamento | Ajuste proposto |
|---|---|---|---|
| Insights · `InsightsScreen.kt:89-99,228-232` | Textos simples, sem ilustração ou CTA. O erro só entra no bloco de carregamento ou ausência de dados | Circular centralizado sem o respiro interno de Relatórios | Usar ícone de tendência, explicar quais registros faltam e oferecer Registrar. Em erro, Tentar novamente e aviso discreto se houver dados anteriores. |
| Relatórios · `ReportsScreen.kt:190-221` | Relatório nulo mostra apenas indisponibilidade, sem ilustração ou recuperação | Circular centralizado com 24 dp de padding | Para período vazio, usar ícone de calendário e Alterar período. Para falha, oferecer Gerar novamente. |

**Impacto** — É difícil decidir entre aguardar, completar os registros ou mudar o intervalo. Compartilhar o bloco centralizado de Relatórios para cargas iniciais nas seis telas. Em atualizações parciais, manter os dados visíveis e indicar progresso junto ao conteúdo afetado.

## 🟡 Baixo impacto

### 2.3. [BAIXO] A personalização exibe precisão artificial

**Evidências** — `OnboardingComponents.kt:522-559`, `OnboardingModels.kt:229-252`, `OnboardingScreen.kt:55-62`.

O percentual avança em 30 passos temporizados antes das ilustrações finais. Isso sugere uma medida de trabalho efetivo e ocupa 140 dp. Usar uma transição curta sem percentual e reservar o indicador indeterminado para a espera real de conclusão.

# 3. Componentes e consistência entre telas

## 🟠 Médio impacto

### 3.1. [MÉDIO] Títulos equivalentes mudam de tamanho e peso entre etapas

**Evidências** — `Theme.kt:102-199`, `OnboardingComponents.kt:85-122,138-171,193-195,229-231,247-260,277-290,371-395,403-447,495-516,550-558`, `OnboardingScreen.kt:89`.

Introdução e conclusão usam 26 sp Bold, escolha única, grade, lista de opções e medidas usam 24 sp Bold, calendário e notificações usam 22 sp Bold. A mudança sugere níveis diferentes para passos equivalentes. Os seletores também mudam de 15 para 20 sp ao selecionar, deslocando a lista.

**Recomendação** — Usar `headlineSmall` (24/32, SemiBold) nos passos, `headlineMedium` (28/36) nas ilustrações de abertura e conclusão, `bodyMedium` para subtítulos, `labelLarge` para os 13 sp e `labelMedium` no contador. Nas medidas, manter linhas de 48 dp e alternar `bodyLarge/titleMedium` com o mesmo tamanho. A lista de opções já rola e usa 16 sp, equivalente a `bodyLarge`.

**Cobertura** — As declarações diretas de tamanho nas telas revisadas concentram-se nesses dois arquivos e em `HomeComponents.kt:98-130,182` (11, 8, 14 e 12 sp). Para a legenda de 12 sp, usar `bodySmall`. As demais telas usam estilos ou herdam o tamanho. O artigo em `ArticleDetailScreen.kt:82-83` reforça `headlineSmall` com Bold, enquanto Conteúdo em `ContentScreen.kt:61-62` usa SemiBold. Manter Bold apenas se for uma distinção editorial deliberada.

### 3.2. [MÉDIO] Botões de confirmação variam de altura e formato e podem comprimir rótulos

**Evidências** — `Theme.kt:204-209,428-434,451-453` e inventário abaixo.

A altura exata de 52 dp em Registro e Assinatura não acompanha a escala 40/48/56 dp. O preço localizado e a ação menstrual com ícone podem precisar de duas linhas. As caixas clicáveis de Salvar e Enviar também não oferecem automaticamente o papel de botão.

**Recomendação** — Aplicar `heightIn(min = buttonHeightLg)` às confirmações principais, `buttonHeightMd` às secundárias e reservar `buttonHeightSm` para conteúdo compacto com área interativa de 48 dp. Usar `MaterialTheme.shapes.medium` (12 dp) nos formulários e `CircleShape` nas pílulas. Preferir `Button` para caixas que confirmam ações. Permitir duas linhas sem truncar preço ou verbo.

#### Inventário de ações e cabeçalhos

As referências são linhas do arquivo indicado. “Padrão” indica altura e forma herdadas do Material 3. As setas são `IconButton` no início do cabeçalho, salvo indicação específica. As telas de lista mantêm o título e os botões no fluxo da rolagem, sem `TopAppBar` fixa.

| Tela | Cabeçalho e ações observadas | Decisão visual recomendada |
|---|---|---|
| `OnboardingScreen.kt:77-94`, `OnboardingComponents.kt:110-124,148,208,256,344-355,458-469,507-517` | Voltar após o primeiro passo. Introdução e conclusão com botão no scroll, escolhas por toque, calendário e medidas com botão inferior e notificação centralizada. 56 dp e raio 28 | Manter uma ação por passo e posição inferior estável nas confirmações. |
| `SignInScreen.kt:62-66,117-133`, `SignUpScreen.kt:84-88,178-219`, `AuthScreen.kt:32-55` | Títulos centralizados, modos alternados por botão de texto. Entrar e cadastrar com 48 dp e forma padrão. Termos e política em texto | Preservar a hierarquia e reservar a altura do botão durante a troca pelo indicador. |
| `HomeScreen.kt:163-178,198-203,284-358`, `HomeComponents.kt:161-182,229-235` | Raiz sem seta, título inicial, cartões de gravidez, crise, relatórios, método e atalhos. Registro anterior em pílula de 56 dp | Adicionar indicação de abertura ao cartão de gravidez clicável, pois a mesma peça aparece como conteúdo em Gravidez. |
| `CalendarScreen.kt:110-129,166-173,285-294`, `InsightsScreen.kt:66-95` | Raízes sem seta. Calendário abre com legenda e mês centralizado, Insights com título inicial. Dias clicáveis e nenhum botão principal em Insights | Preservar mês centralizado como cabeçalho da grade. Incluir ações contextuais da seção 2. |
| `LoggingScreen.kt:319-320,371-385,561` | Título inicial, botão preenchido de 52 dp e raio 12, expansão contornada padrão no scroll | Preservar o peso secundário da expansão e adaptar a seta conforme a rota. |
| `ContentScreen.kt:51-62,97-106`, `ArticleDetailScreen.kt:56-83` | Raiz sem seta, cartões clicáveis com pares de cores de conteúdo. Detalhe com seta e título abaixo | Manter o título longo em linha própria e permitir quebra. |
| `ProfileScreen.kt:153-183,369-390,417-432` | Raiz com nome e logo, linhas clicáveis, confirmação e cancelamento em texto no diálogo, progresso de 16 dp | Preservar o nome multilinha e a largura da confirmação durante a espera. |
| `CycleSettingsScreen.kt:101-107,174-186,215-237`, `LanguageSettingsScreen.kt:63-69,159-162`, `RemindersScreen.kt:88-94,178` | Setas e títulos iniciais. Salvar em caixa de raio 16 e padding vertical de 16 no fim da lista. Idioma por rádio e lembretes por linha | Usar botão de confirmação em Ciclo e manter seleção direta nos demais. |
| `ClinicalProfileScreen.kt:91-97,179,213,249-265` | Seta, remover por ícone, adicionar medicamento contornado padrão e cartões marcáveis | Manter Adicionar secundário. Aplicar uma única ação de seleção por cartão. |
| `ReportsScreen.kt:142-148,214-221,302,361-371`, `SubscriptionScreen.kt:74-80,140-165` | Setas. PDF preenchido e CSV contornado padrão, desbloqueio preenchido, aplicar e cancelar em texto no diálogo. Assinar com 52 dp e raio 12, ação de depuração em texto | Preservar prioridade de PDF e permitir preço multilinha na assinatura. |
| `ContraceptiveScreen.kt:99-105,210-215,268-288,411-415,474-490`, `AddContraceptiveMethodScreen.kt:110-120,263-300`, `DateField.kt:72-86` | Setas. Adicionar padrão, editar e trocar contornados, encerrar em texto, três registros contornados em fluxo. Salvar evento e método com 56 dp. Diálogos com ações de texto | Dar mais peso a Editar que a Trocar e adotar altura mínima de 56 dp também no convite inicial. |
| `PregnancyScreen.kt:78-84,110-135,200-206` | Seta, editar e encerrar contornados, confirmação em texto no diálogo. Cancelar contornado e Salvar preenchido padrão no formulário | Preservar a prioridade de Salvar e separar Encerrar conforme 1.8. |
| `PartnerScreen.kt:97-105,160-165,187-190,239-253,278-281,323-327` | Seta acima do título de abertura e ao lado nos demais estados. Ações turquesa em caixas de raio 16, cancelar e desconectar em texto clicável | Usar botões de texto com área mínima de 48 dp para cancelar e desconectar. |
| `MessagesScreen.kt:53-75`, `ChatScreen.kt:77-99,112-157`, `navigation/CycleTrackApp.kt:103-111,295-300` | Mensagens está fora da barra atual. Lista sem seta, conversa com Fechar e Enviar em caixa de raio 16 abaixo do scroll | Se aberta como detalhe, a lista precisa de Voltar. Manter Fechar na conversa e garantir rolagem das respostas em pouca altura. |

### 3.3. [MÉDIO] Controles compactos deixam pouco espaço entre ações adjacentes

**Evidências** — `ReportsScreen.kt:320-336,382-393`, `OnboardingComponents.kt:319-334,415-447`, `ChatScreen.kt:119-137`, `HomeComponents.kt:121-125`, `CalendarScreen.kt:285-294`.

O filtro sem selo soma 16 dp de linha e 16 dp de padding. As datas usam círculos de 34 dp e as respostas do chat ficam perto de 40 dp. O Compose pode ampliar o toque fora dos limites visuais, mas controles vizinhos disputam esse espaço. O filtro e o selo PRO já usam corretamente `primary/onPrimary` nos dois temas.

**Recomendação** — Reservar 48 dp de altura por linha e mover o clique para a célula externa das datas, preservando o círculo. Em larguras úteis abaixo de 336 dp, dividir igualmente o espaço entre sete dias sem sobrepor alvos. Verificar os limites efetivos com inspeção de semântica.

## 🟡 Baixo impacto

### 3.4. [BAIXO] Alguns estados são duplicados visualmente ou dependem apenas de cor

**Evidências** — `ClinicalProfileScreen.kt:240-265`, `MessagesScreen.kt:94-114`, `ChatScreen.kt:123-137`.

O perfil clínico mostra borda, fundo, checkbox e outra marca de seleção, reduzindo a largura do subtítulo. Em Mensagens, o ponto de 10 dp é a única indicação de resposta pendente, e o ícone de rádio do chat troca de desenho sem anunciar seleção.

**Recomendação** — Remover o segundo check e aplicar `toggleable` ao cartão com checkbox passivo. Anunciar “Resposta pendente” na linha, usar `selectable` com papel de rádio nas opções e `TextOverflow.Ellipsis` na prévia já limitada a duas linhas. Em `MessagesScreen.kt:109` e `ChatScreen.kt:141`, trocar a largura do espaçador por altura para separar itens verticais.

### 3.5. [BAIXO] Duas metas diferentes repetem a mesma ilustração e o mesmo nome é lido duas vezes

**Evidências** — `OnboardingModels.kt:99-102`, `OnboardingComponents.kt:220-231`.

“Engravidar” e “Entender meu corpo” compartilham `goal_body`. A descrição da imagem repete o rótulo visível e pode duplicar o anúncio. Usar arte distinta para a intenção de engravidar e deixar a imagem decorativa com descrição nula dentro da opção nomeada. O mesmo critério justifica manter nulos o coração junto à legenda em `CalendarScreen.kt:117-123` e o cadeado junto ao texto em `ContraceptiveScreen.kt:385-388`.
