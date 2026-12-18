# Auditoria completa de correção, segurança e integridade — CycleTrack

18/12/2026 · Revisão estática do HEAD `55d68e0`

## Sumário executivo

| Severidade | Achados |
|---|---:|
| CRÍTICO | 5 |
| ALTO | 26 |
| MÉDIO | 25 |
| BAIXO | 4 |
| **Total** | **60** |

Prioridades imediatas: eliminar a recriação destrutiva do Realm, impedir a exclusão da conta quando ainda restarem dados, isolar efetivamente sessões e estados de navegação, restabelecer o WorkManager, tornar atômicas as alterações clínicas, corrigir a portabilidade dos dados e reconciliar as assinaturas com o Google Play.

### Método e escopo

Foram percorridos os 99 arquivos Kotlin dos diretórios solicitados em `app/src/main/java/com/seuapp/cycletrack/`, além dos pontos de entrada das telas, modelos, configuração do aplicativo, manifest, regras XML e testes. As referências abaixo são relativas a essa raiz Kotlin, salvo quando outro caminho é indicado. A severidade classifica o efeito de cada cenário. A reprodução é por rastreamento estático do fluxo e exemplos de entrada, portanto os cenários dependentes de falhas de I/O, ciclo de vida ou concorrência ainda precisam de reprodução instrumental. Nenhum build, Gradle, teste executável, commit ou alteração de código-fonte foi realizado.

Foram consultadas as quatro revisões de 15 e 16/12/2026. A revisão atual aprofunda problemas com causa ou consequência adicional comprovável. Os vazamentos antigos de instância Realm foram corrigidos com `use`; os hard deletes por usuário agora relançam exceções. Os problemas de design, o posicionamento das abas, o calendário deslocado, os stubs já inventariados, a simulação de parceiro, o onboarding global e as contradições entre chips já foram reportados e foram excluídos da contagem. Não se presume que todo problema anteriormente relatado foi resolvido.

O código ativo está em `src/main`. Room, integração Health Connect e infraestrutura de rede mais extensa aparecem em `src/legacy/kotlin`, fora dos source sets padrão (não há configuração incluindo esse diretório em `app/build.gradle.kts`). Portanto as conclusões de segurança e integridade dizem respeito ao aplicativo efetivamente configurado no checkout. A publicação e a configuração remota da Play Store/Firebase não foram inspecionadas.

## 1. Casos de uso e cálculos (usecase)

### U01 [ALTO] Duração média do fluxo confunde registros parciais com duração real

**Evidência** `domain/usecase/clinical/ClinicalReportCalculator.kt:119-136`.

**Problema.** A presença de apenas um dia com fluxo faz abandonar as durações registradas em todos os ciclos e calcular a média somente sobre os dias anotados.

**Cenário.** Dois ciclos com menstruação registrada de cinco dias; a paciente anotou fluxo moderado apenas no primeiro dia do segundo ciclo. O relatório informa duração média de 1,0 dia, mesmo com dois ciclos de cinco dias no histórico. Um intervalo personalizado que começa no meio do fluxo também corta a contagem. Dias anteriores ao primeiro ciclo conhecido são reunidos em uma chave nula, como se pertencessem ao mesmo ciclo.

**Correção.** Diferenciar duração registrada do ciclo e número de dias de fluxo anotado. Calcular a duração por ciclos completos, tratar a cobertura parcial explicitamente e identificar dias não atribuíveis a um ciclo.

### U02 [ALTO] Estimativas são apresentadas como estatísticas clínicas observadas

**Evidência** `domain/usecase/clinical/ClinicalReportCalculator.kt:86-98`, `domain/usecase/clinical/ClinicalReportFormatter.kt:74-82`.

**Problema.** Quando não há dois inícios consecutivos no histórico, a duração estimada do ciclo é utilizada como média, mínimo e máximo sem identificação da fonte.

**Cenário.** Uma nova usuária que nunca mediu um ciclo informa 28 dias no onboarding. O PDF mostra média 28, mínimo 28 e máximo 28 dias como resumo estatístico, ainda que nenhum intervalo entre dois inícios tenha sido observado.

**Correção.** Expor contagem de intervalos efetivamente observados e valores estimados separadamente. Exibir dados insuficientes para estatísticas observadas vazias.

### U03 [ALTO] Comparativo contraceptivo produz zeros e compara janelas de extensões incompatíveis

**Evidência** `domain/usecase/contraceptive/ContraceptiveComparisonCalculator.kt:21-60`, `domain/usecase/clinical/ClinicalReportFormatter.kt:220-239`.

**Problema.** A janela anterior abrange 90 dias, a posterior pode ter apenas um dia e a apresentação mostra contagens brutas, omitindo os dias observados. Quando não há registro durante o uso, os indicadores são zero.

**Cenário.** DIU inserido ontem; dez dias de sangramento anotados nos 90 dias anteriores e nenhum registro desde a inserção. O comparativo mostra 10 contra 0 dias de sangramento, sugerindo redução sem evidência de registros durante o método.

**Correção.** Incluir datas, dias com registros e extensão de cada janela, usar janelas comparáveis ou métricas normalizadas pela cobertura e representar ausência de observações em ambos os lados.

### U04 [MÉDIO] Comparativo do PDF usa dados fora do intervalo selecionado

**Evidência** `domain/usecase/clinical/ClinicalReportService.kt:28-39`, `domain/usecase/clinical/ClinicalReportCalculator.kt:36-51`.

**Problema.** O comparativo é calculado em relação ao método ativo hoje e a todos os sintomas, independentemente do período do relatório.

**Cenário.** Selecionar relatório de janeiro a março e inserir DIU em novembro do mesmo ano. O serviço calcula o comparativo de novembro e o anexa ao relatório anterior, se houver histórico contraceptivo no período. O PDF pode apresentar estatísticas posteriores à data final anunciada.

**Correção.** Restringir o método e os dados ao intervalo ou identificar explicitamente a seção longitudinal com suas próprias datas.

### U05 [MÉDIO] Semana gestacional e dias dentro da semana ficam inconsistentes após o limite

**Evidência** `domain/usecase/pregnancy/PregnancyMath.kt:26-34`, `presentation/ui/pregnancy/PregnancyScreen.kt:227-229`.

**Problema.** As semanas são limitadas a 42, enquanto os dias continuam representando o resto do intervalo real.

**Cenário.** DUM 01/01/2026 e hoje 05/11/2026 (44 semanas completas). A interface informa 42 semanas e 0 dias, omitindo duas semanas; a cada sete dias posteriores retorna a 42s 0d.

**Correção.** Derivar semanas e dias de uma única duração e explicitar quando a data está fora do intervalo aceito, preservando o dado original para correção.

### U06 [MÉDIO] Casos de uso aceitam datas futuras e ciclos menores que a fase lútea

**Evidência** `domain/usecase/impl/CalculateCycleDayUseCaseImpl.kt:13-15`, `GetCurrentCyclePhaseUseCaseImpl.kt:14-25`, `CalculateOvulationDateUseCaseImpl.kt:12-16`, `CalculateFertileWindowUseCaseImpl.kt:12-18` (mesmo diretório), `domain/model/Cycle.kt:37-59`.

**Problema.** Não há contrato de validade para um ciclo usado nessas fórmulas. Esses casos de uso atualmente não têm consumidor de UI, mas o construtor de ciclo é usado pelas telas.

**Cenário.** Início amanhã → dia do ciclo 0 e fase menstrual. Ciclo de 10 dias com fase lútea de 14 → ovulação cinco dias antes do início e janela fértil anterior ao ciclo. Valores abaixo de 14 podem surgir de intervalos observados aceitos no registro.

**Correção.** Validar datas e parâmetros; retornar estado desconhecido ou ausência de previsão para uma combinação incoerente, centralizando a regra no domínio.

## 2. Repositórios e operações compostas (repository)

### R01 [ALTO] Troca de contraceptivo pode encerrar o método anterior e perder o novo

**Evidência** `presentation/viewmodel/ContraceptiveViewModel.kt:104-139`, `data/repository/ContraceptiveRepositoryImpl.kt:28-41`.

**Problema.** Encerramento, evento e criação do novo método são três transações independentes; a leitura do método anterior usa estado em memória e não o estado transacional do banco.

**Cenário.** Trocar DIU por injetável; o encerramento e o evento SWITCH persistem, mas a terceira escrita falha ou o processo morre. O banco tem DIU encerrado, evento que referencia o ID inexistente e nenhum método ativo. Dois toques rápidos também podem criar dois ativos.

**Correção.** Implementar operação de troca no repositório, verificando o ativo e encerrando-o, inserindo método e evento na mesma transação, com data válida e resultado de sucesso antes de reagendar.

### R02 [ALTO] Registro de nova menstruação fecha o ciclo anterior sem garantir o novo

**Evidência** `presentation/viewmodel/SymptomViewModel.kt:238-258`, `data/repository/CycleRepositoryImpl.kt:53-60`.

**Problema.** O fechamento do ciclo e a inserção do próximo acontecem em escritas separadas, embora o DAO já ofereça upsert em lote.

**Cenário.** Ciclo de 01/11 registrado com 28 dias; registrar novo início em 01/12. O ciclo anterior passa a 30 dias e o processo termina antes da inserção seguinte. A menstruação de dezembro falta, mas o histórico anterior foi alterado. Dois registros simultâneos leem o mesmo último ciclo e podem criar UUIDs distintos para a mesma data.

**Correção.** Efetuar leitura e atualização do histórico em uma transação, com restrição de unicidade lógica (usuário e início) e operação idempotente.

### R03 [ALTO] Falha de exclusão do perfil clínico impede tentativa de apagar medicações

**Evidência** `data/repository/ClinicalRepositoryImpl.kt:37-40`, `data/repository/ContraceptiveRepositoryImpl.kt:47-50`, `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:46-61`.

**Problema.** Os passos best-effort encapsulam dois DAOs por repositório, de forma que a exceção do primeiro interrompe o segundo.

**Cenário.** `hardDeleteProfile` lança uma exceção de Realm; nenhuma medicação é sequer tentada. De modo análogo, a falha na remoção dos métodos impede a remoção dos eventos contraceptivos. Isso contradiz a garantia de tentativa independente dos dados sensíveis.

**Correção.** Remover todo o conjunto clínico local em transação única por fluxo de exclusão, ou se mantida a política best-effort, executar e registrar cada tabela e permitir retomada idempotente. A conta deve permanecer recuperável até o sucesso local.

### R04 [MÉDIO] Acesso e mutação por ID ignoram a identidade do proprietário

**Evidência** `data/local/realm/dao/CycleDao.kt:29-37,114-137`, `SymptomDao.kt:29-37,100-107`, `PregnancyDao.kt:49-57,75-82`, `PartnerDao.kt:45-52,70-74`, `MedicationDao.kt:40-47`, `ContraceptiveMethodDao.kt:59-66`, `ContraceptiveEventDao.kt:40-47` (mesmo diretório), `UserProfileDao.kt:28-36`.

**Problema.** As consultas por ID e por e-mail omitem a partição do UID autenticado. As listagens por usuário têm o filtro correto. A ausência de validação facilita que um estado de sessão obsoleto leia ou altere registros de outra conta.

**Cenário.** Um ViewModel ainda possui o ID do método pertencente a A após mudança para B; chama `deleteMethod(id)`. O DAO encontra e exclui logicamente o método de A. Uma sessão trocada durante uma operação pendente pode causar acesso fora da partição esperada. O ID não foi localizado em uma rota pública acessível a terceiros.

**Correção.** Exigir UID vinculado à sessão no contrato dos métodos, incluir UID na seleção e revalidar ownership dentro da transação de escrita. Remover buscas globais por e-mail quando desnecessárias.

### R05 [MÉDIO] Histórico completo é materializado repetidamente para operações que precisam de intervalo

**Evidência** `data/repository/SymptomRepositoryImpl.kt:16-21`, `data/local/realm/dao/SymptomDao.kt:12-27,62-77`, `domain/usecase/clinical/ClinicalReportService.kt:32-39`, `presentation/viewmodel/ContraceptiveViewModel.kt:67-69`, `InsightsViewModel.kt:63-66`.

**Problema.** Consultas retornam cópias de todos os sintomas na memória; cada relatório, comparativo e Insights refaz agrupamentos globais. A query por período existe no DAO sem exposição no repositório.

**Cenário.** Anos de registros com dezenas de sintomas diariamente; relatório de 30 dias copia dezenas de milhares de objetos, inclusive notas, e filtra depois. O custo cresce proporcionalmente ao histórico, causando latência e risco de memória.

**Correção.** Expor consulta por intervalo, limitar as janelas do comparativo, agregar incrementalmente e paginar históricos extensos. Para exportação integral, iterar por lotes em vez de impor teto fixo.

### R06 [BAIXO] Data válida em 01/01/1970 é confundida com ausência

**Evidência** `data/repository/UserProfileRepositoryImpl.kt:51-54,66-73`, `ClinicalRepositoryImpl.kt:68,78`, `ContraceptiveRepositoryImpl.kt:61-72,86-97`, `CycleRepositoryImpl.kt:92-98,111-117`.

**Problema.** A data opcional usa `0L` como sentinela, embora o dia de época zero seja uma data legítima.

**Cenário.** Ano de nascimento 1970 no onboarding resulta em 01/01/1970; após persistência, o perfil devolve nascimento nulo.

**Correção.** Migrar campos opcionais para valores anuláveis e definir conversão de legado, preservando a data zero quando identificável.

## 3. Realm, entidades, DAOs e migração (realm)

### D01 [CRÍTICO] Qualquer falha ao abrir o Realm pode apagar todo o histórico local

**Evidência** `CycleTrackApplication.kt:29-54`.

**Problema.** A abertura falha por uma exceção genérica e o aplicativo executa `Realm.deleteRealm(config)` imediatamente. O comentário limita a recriação à fase pré-publicação, mas a condição não verifica a versão instalada, tipo de erro ou existência de dados.

**Cenário.** Atualização de um banco existente com schema incompatível, chave diferente ou erro de abertura → catch → exclusão do arquivo que contém os dados de todas as contas no dispositivo → banco novo. Não há cópia de recuperação nem possibilidade de restaurar via backup padrão.

**Correção.** Remover o fallback destrutivo de produção, implementar migrações explícitas, preservar o arquivo original, tratar incompatibilidade de chave e erro de abertura com recuperação controlada. Testar upgrade das versões publicadas.

### D02 [ALTO] Migração v2 → v3 não transforma a entidade PregnancyRealm existente

**Evidência** `CycleTrackApplication.kt:36-40,59-66`, `data/local/realm/entities/PregnancyRealm.kt:24-34`.

**Problema.** A implementação ignora schema e versões antiga/nova. O histórico do Git confirma que a alteração v2 → v3 não se limita à criação de uma nova tabela. Em `6dd6ce6^`, PregnancyRealm já existia com `id` e `userId`. O commit `6dd6ce6` acrescentou cinco campos (startDate, dueDate, statusKey, createdAt, deletedAt), @Required e índice em userId, e removeu cinco entidades antigas do schema. A migração permanece vazia.

**Cenário.** Uma base v2 criada com a entidade PregnancyRealm de dois campos é aberta pelo schema v3 de sete campos e índices/nulabilidade diferentes. A ausência de transformação pode impedir a abertura, acionando D01 e apagando também ciclos e sintomas que nada têm a ver com gravidez. O histórico confirma o delta de schema. A ocorrência depende da existência de uma base instalada daquela versão, que precisa ser verificada com artefatos publicados ou bases representativas.

**Correção.** Versionar as transformações com `oldVersion` e testes de abertura de bases reais de cada versão, incluindo a transição de base não criptografada para criptografada. Validar registros e contagens antes de substituir qualquer base.

### D03 [ALTO] Upsert de uma entidade desatualizada ressuscita um registro excluído

**Evidência** `data/repository/ContraceptiveRepositoryImpl.kt:54-74,102-112`, `CycleRepositoryImpl.kt:88-105`, `data/local/realm/dao/ContraceptiveMethodDao.kt:49-66`, `data/local/realm/entities/ContraceptiveMethodRealm.kt:58`.

**Problema.** Os conversores constroem novas entidades com `deletedAt=0` e `insertOrUpdate` atualiza pelo PK, inclusive o tombstone de soft-delete.

**Cenário.** A tela de edição mantém uma cópia do método M; outra operação exclui M; a tela salva a cópia antiga → upsert reescreve `deletedAt` para zero → M volta às consultas e pode gerar lembretes. Vale também para ciclos e outros soft-deletes com mapeadores equivalentes.

**Correção.** Separar inserção e atualização, validar existência ativa e versionamento no banco, preservar o tombstone em alterações normais e exigir uma operação explícita para restauração.

### D04 [BAIXO] Campos de busca recorrente sem índice

**Evidência** `data/local/realm/entities/PartnerRealm.kt:9`, `UserProfileRealm.kt:9`, `ContraceptiveMethodRealm.kt:34,58`, `PregnancyRealm.kt:30,34`.

**Problema.** Os filtros de parceiro por usuário e perfil por e-mail não têm índice. Os filtros de status e soft-delete são frequentes em métodos e gravidezes.

**Cenário.** O histórico cresce com sucessivos métodos/gestações e buscas passam a varrer candidatos; no parceiro, todas as contas podem ser examinadas durante o filtro.

**Correção.** Medir consultas com dados representativos, indexar os campos seletivos (em especial `PartnerRealm.userId`) e adicionar migração de schema correspondente. Índices de baixa cardinalidade exigem medição.

**Verificações adicionais.** Percorridos os nove DAOs e nove modelos Realm, mais `RealmEncryption.kt`. Todos os acessos ativos obtêm a instância com `use`, as leituras destacam objetos via `copyFromRealm`, e não foram encontradas transações aninhadas. As listagens normais de entidades que têm `deletedAt` filtram zero; a remoção definitiva deliberadamente inclui soft-deletes. Os stubs conhecidos em `CycleDao.kt:62-90,162,180` e `CycleRepositoryImpl.kt:16-17` já constam da revisão anterior.

## 4. Sessão, autenticação e exclusão de conta (auth)

### A01 [CRÍTICO] Escritas em andamento podem recriar dados depois da exclusão definitiva

**Evidência** `presentation/viewmodel/SymptomViewModel.kt:215-229,245-258`, `presentation/navigation/CycleTrackApp.kt:133,150-157,235-240`, `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:55-74`, `data/local/realm/dao/CycleDao.kt:93-100,146-158`.

**Problema.** O fluxo de exclusão não cancela, drena ou impede as gravações concorrentes do mesmo UID. A navegação por abas salva o estado de destinos anteriores e suas operações assíncronas podem continuar enquanto a usuária navega para o perfil. As escritas Realm não verificam uma marca de exclusão em andamento.

**Cenário.** A registra menstruação e muda para Perfil enquanto o registro está suspenso consultando o histórico. Inicia a exclusão. O hard delete de ciclos termina primeiro, depois a coroutine pendente retorna e insere um ciclo com o UID capturado no início. A exclusão termina removendo a conta, mas permanece um ciclo no Realm associado a um UID que não pode mais autenticar. Esse interleaving requer concorrência entre jobs e deve ser reproduzido com dispatcher controlado. A mesma classe de risco atinge sintomas, perfis e contraceptivos e também permite alteração após logout.

**Correção.** Introduzir coordenação por sessão e UID. Ao iniciar exclusão, bloquear novas escritas, cancelar e aguardar operações pendentes, confirmar eliminação das tabelas e então remover a conta. No logout, destruir o escopo de dados autenticado, limpando estados de navegação persistidos e invalidando snapshots. `NavHost` também pode reconstruir o grafo quando o destino inicial muda. Por isso a retenção de estados de abas após um logout normal deve ser testada antes de concluir que há vazamento de tela entre contas. [Android NavController](https://developer.android.com/reference/androidx/navigation/NavController.html).

### A02 [CRÍTICO] Exclusão destrói a credencial de acesso mesmo depois de falhar na remoção clínica

**Evidência** `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:55-84`, `data/remote/firebase/FirebaseAuthRepository.kt:111-121`, `app/src/test/java/com/seuapp/cycletrack/domain/usecase/impl/DeleteAllUserDataUseCaseImplTest.kt:102-122`.

**Problema.** O comentário das linhas 63-65 promete não tentar excluir a conta após falha local. Na prática, `deleteAccount()` é chamado incondicionalmente; `dataDeletionFailed` só altera a classificação da exceção.

**Cenário.** Excluir a conta após ocorrer erro em `symptomRepository.hardDeleteAllForUser`; Firebase exclui com sucesso o UID e sintomas permanecem no Realm. A usuária recebe falha e perde o acesso ao UID original para repetir a limpeza pelo fluxo normal. O teste existente cobre o erro retornado, mas não exige impedir a exclusão da conta. A revisão anterior já indicava o risco; o achado novo é a condição inoperante mesmo após os DAOs passarem a propagar hard-delete e a lacuna do teste que deixa passar essa regressão.

**Correção.** Autorizar exclusão da conta somente após confirmação do sucesso local completo. Persistir estado de exclusão em andamento e assegurar reprocessamento por UID mesmo após interrupção.

### A03 [CRÍTICO] Exclusão local e de conta podem atingir identidades diferentes

**Evidência** `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:37-38,55-74`, `data/remote/firebase/FirebaseAuthRepository.kt:111-116`.

**Problema.** A operação captura o UID local uma vez, mas o repository obtém `firebaseAuth.currentUser` novamente para a exclusão remota depois de várias suspensões. Não existe mutex de sessão nem conferência do UID esperado.

**Cenário.** Operação de exclusão iniciada para A, troca de identidade antes do último passo (por outro fluxo de autenticação ou retomada concorrente) → dados locais de A removidos, conta remota de B excluída. Requer mudança de sessão durante a operação; o botão do diálogo reduz repetição local, mas o contrato permanece vulnerável à concorrência.

**Correção.** Capturar a identidade e a credencial no início, impedir troca de sessão durante a exclusão e exigir UID esperado em `deleteAccount`, verificando-o antes de executar a ação remota.

### A04 [ALTO] Operações clínicas sem autenticação criam dados órfãos de sessão

**Evidência** `data/session/UserSession.kt:24-35`, `presentation/viewmodel/SymptomViewModel.kt:66-85`, `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:38`.

**Problema.** O fallback anônimo é único por processo e compartilhado por todas as chamadas não autenticadas desse processo; depois do restart, o ID é perdido.

**Cenário.** Uma coroutine de gravação já iniciada segue após logout e consulta `currentUserId()` sem usuário. O sintoma é salvo no UID anônimo; após login da conta original ou reinício, nenhum histórico nem exclusão por UID consegue alcançar esse registro. Duas transições de login no mesmo processo podem usar a mesma partição fallback.

**Correção.** Falhar explicitamente quando não houver usuário autenticado, vincular coroutines à sessão que as originou e cancelar ou descartar operações no logout. Tratar registros anônimos legados com política de recuperação/limpeza.

### A05 [ALTO] Estado de autenticação da UI não acompanha mudanças reais no Firebase

**Evidência** `presentation/viewmodel/AuthViewModel.kt:35-36,56-58,108-142`, `data/remote/firebase/FirebaseAuthRepository.kt:94-109`, `presentation/navigation/CycleTrackApp.kt:167-175`, `presentation/ui/profile/ProfileScreen.kt:315-318`.

**Problema.** Existe observação de AuthState no repositório, mas nenhum consumidor no app. O ViewModel usa apenas a consulta inicial e resultados das ações; o grafo decide o destino inicial e suas rotas clínicas não exigem UID válido no momento da operação. O fluxo de logout navega mesmo se o repositório informar falha.

**Cenário.** Firebase perde a sessão durante a execução ou uma ação de logout falha; o estado local segue autenticado e a tela acessa dados conforme o UID real ou fallback. Se o logout falhar, a tela Auth observa o AuthState antigo e pode devolver o usuário à Home.

**Correção.** Adotar o fluxo real do Firebase e validar sessão para cada grafo autenticado, distinguindo sessão em verificação, autenticada e inválida; só navegar após resultado confirmado.

### A06 [MÉDIO] Falhas de rede na exclusão são classificadas como reautenticação

**Evidência** `domain/usecase/impl/DeleteAllUserDataUseCaseImpl.kt:74-84`, `presentation/viewmodel/AuthViewModel.kt:169-182`.

**Problema.** Toda exceção de exclusão remota após sucesso local é convertida em `AccountDeletionRequiresReauthException`, inclusive falta de rede. A UI força logout e chama o callback de sucesso.

**Cenário.** Modo avião após exclusão local → operação de rede falha → usuária é desconectada e o fluxo comunica necessidade de login recente, embora a causa real seja conexão. A conta segue ativa, e a mensagem fica no diálogo que é fechado.

**Correção.** Classificar especificamente `FirebaseAuthRecentLoginRequiredException` e erros transitórios; expor estados distintos para dados locais eliminados e exclusão de conta pendente, com retry.

### A07 [MÉDIO] Google Sign-In usa um token incompatível com o contrato declarado

**Evidência** `data/remote/firebase/FirebaseAuthRepository.kt:57-60`, `domain/repository/AuthRepository.kt:10`.

**Problema.** O método recebe `idToken` do Google, mas chama `signInWithCustomToken`, que espera token customizado emitido para Firebase. Não foi localizado consumidor desse método na UI atual.

**Cenário.** Implementar login com Google repassando o token de ID obtido pelo Google → autenticação recusada por token inválido.

**Correção.** Usar `GoogleAuthProvider.getCredential(idToken, null)` e `signInWithCredential`, com teste de contrato. [Firebase Authentication](https://firebase.google.com/docs/auth/android/google-signin).

### A08 [MÉDIO] Signup parcialmente concluído cria uma conta irrecuperável pelo fluxo de cadastro

**Evidência** `data/remote/firebase/FirebaseAuthRepository.kt:20-38`, `presentation/viewmodel/AuthViewModel.kt:66-76`.

**Problema.** A criação da conta autentica o Firebase antes de atualizar o nome; qualquer falha na segunda chamada retorna erro de cadastro, apesar de a conta existir e o usuário já estar autenticado.

**Cenário.** Firebase cria o e-mail; perda de rede ao salvar displayName; a UI mostra erro. Nova tentativa de cadastro retorna e-mail em uso; após reinício o login existente pula o erro e pode ter nome vazio.

**Correção.** Modelar criação e atualização de perfil como etapas recuperáveis; continuar com identidade criada e permitir completar o nome posteriormente ou disponibilizar retry da atualização.

## 5. Lembretes (reminders)

### L01 [ALTO] WorkManager não tem inicialização no aplicativo ativo

**Evidência** `app/src/main/AndroidManifest.xml:61-71`, `CycleTrackApplication.kt:13,21-57`, `reminders/ReminderScheduler.kt:65-69,94-103`, `app/build.gradle.kts:226-230`.

**Problema.** O manifest remove o inicializador automático. A classe Application ativa não implementa `Configuration.Provider` nem chama `WorkManager.initialize`. A implementação anterior existe apenas no código legado.

**Cenário.** Instalação limpa, conceder notificações e ativar dica diária → `getInstance(context)` lança erro de inicialização → `ReminderViewModel.applyScheduling` só registra a exceção e a configuração fica como ativada, embora nenhum trabalho tenha sido criado. Mesmo registrar um início menstrual com lembretes desativados chama cancelamento e pode produzir esse erro após gravar o ciclo.

**Correção.** Restabelecer o inicializador padrão ou prover configuração explícita da Application. Criar teste de integração de enfileiramento real. [Android Developers — inicialização](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration).

### L02 [ALTO] Alterações de ciclo, perfil clínico e gravidez não invalidam trabalhos previamente agendados

**Evidência** `presentation/viewmodel/HomeViewModel.kt:159-167`, `ClinicalProfileViewModel.kt:53-63,95-107`, `PregnancyViewModel.kt:47-90`, `reminders/CycleReminderManager.kt:30-57`.

**Problema.** Somente registro de início e configuração de lembrete chamam reagendamento de ciclo. Atualizar duração, marcar SOP/irregularidade e iniciar gestação não invalidam os jobs existentes. A consulta de supressão ainda usa UID atual independentemente do ciclo recebido, com falha interpretada como ausência de condição.

**Cenário.** Ciclo inicialmente de 28 dias com lembrete agendado; usuária muda a duração para 35 ou assinala irregularidade → data antiga continua na fila. Com gravidez ativa, período agendado pode disparar mesmo após a correção de exibição da Home. O problema de experiência na gravidez já foi visto em 15/12; aqui se identifica ausência de invalidação após escrita e falha aberta de supressão.

**Correção.** Reagendar a partir do estado persistido após cada mutação relevante, incluir gravidez e UID do ciclo, e suprimir quando não for possível verificar o contexto clínico.

### L03 [ALTO] Preferências globais transferem opt-in e lembretes sensíveis entre contas

**Evidência** `reminders/ReminderPrefs.kt:11-31`, `ReminderType.kt:78`, `ReminderScheduler.kt:105-109`, `ReminderWorker.kt:16-21`.

**Problema.** Preferências e nomes dos trabalhos são globais e o worker recebe somente tipo e texto, sem UID ou versão do registro. A falha é estrutural e vai além da ausência de cancelamento no logout já reportada.

**Cenário.** A ativa lembrete de injeção, sai, e B entra. Mesmo que se adicione cancelamento ao logout, B herda a preferência ativa; ao salvar método, o serviço pode agendar um lembrete sem opt-in de B. Um worker já iniciado não pode comprovar que a sessão e o registro correspondem ao agendamento.

**Correção.** Particionar preferências e identificadores pelo UID, fazer opt-in por conta, validar no worker sessão e registro origem e cancelar jobs/notificações da conta que sai.

### L04 [MÉDIO] Repetição diária perde o horário civil e horário alterado pode não entrar em vigor

**Evidência** `reminders/ReminderScheduler.kt:31-41,58-69`.

**Problema.** O primeiro disparo usa o fuso atual; a repetição é de 24 horas, com política UPDATE que preserva a base temporal da execução. Não há reagendamento em mudança de fuso/offset.

**Cenário.** Dica diária às 09h em um fuso com horário de verão. Após avanço de uma hora no relógio, 24 horas físicas levam a execução próxima de 10h; mudar para 21h também não garante realinhamento do trabalho existente com o novo horário.

**Correção.** Recalcular a próxima ocorrência civil após cada disparo ou mudanças de relógio/fuso, e substituir a agenda ao editar horário. Testar transições DST em ambos os sentidos.

### L05 [MÉDIO] Lembretes de adesivo e anel não podem ser agendados pelo fluxo atual

**Evidência** `reminders/ContraceptiveReminderManager.kt:34-36,44-49`, `presentation/ui/contraceptive/AddContraceptiveMethodScreen.kt:284-292`, `presentation/viewmodel/ReminderViewModel.kt:64-69`.

**Problema.** O agendador espera `nextApplicationDate` para adesivo/anel, mas o formulário só atribui o campo quando o método é injetável. Configuração genérica também ignora esses tipos.

**Cenário.** Cadastrar adesivo, preencher início e esperar lembrete de troca; método salvo com próxima aplicação nula → cancelamento, nunca agendamento. Não há entrada ativa na UI para opt-in específico de contraceptivos.

**Correção.** Expor data próxima informada pela usuária e opt-in/horário para cada método suportado, persistir e reagendar de forma consistente.

### L06 [MÉDIO] Permissão revogada ou bloqueio global produz estado de lembrete enganoso

**Evidência** `reminders/ReminderNotifier.kt:34-43`, `ReminderScheduler.kt:58-69,76-99`, `ReminderWorker.kt:20-21`.

**Problema.** O scheduler aceita trabalho sem testar capacidade de notificar e o worker retorna sucesso mesmo quando a notificação é suprimida. Para API anterior à 33, `hasPermission` sempre retorna true, ignorando bloqueio global e do canal.

**Cenário.** Ativar lembrete único, revogar permissão antes do dia, aguardar execução; worker descarta e conclui o trabalho. Ao reativar permissão, não existe agenda para a dose perdida.

**Correção.** Distinguir preferência de capacidade efetiva, verificar permissão/canal, manter estado de não entrega e reconciliar quando a permissão voltar, sem disparar uma dose antiga como se fosse atual.

## 6. PDF clínico e portabilidade (pdf/export)

### E01 [ALTO] Exportação JSON omite categorias inteiras de dados pessoais

**Evidência** `export/ExportBuilder.kt:22-75,90-109`, `presentation/viewmodel/ExportViewModel.kt:25-31`.

**Problema.** A operação descrita como exportação de todos os dados limita-se a perfil, ciclos e sintomas. Não serializa perfil clínico, medicações, métodos, eventos, gestação ou parceiro e omite dados próprios do ciclo, como notas e proveniência.

**Cenário.** Usuária registra endometriose, uso de medicação, DIU e gestação e exporta o JSON. Nenhuma dessas quatro famílias está no arquivo, embora estejam no Realm. Ao apagar a conta depois da exportação, o arquivo não contém esses históricos.

**Correção.** Criar contrato de exportação versionado que inclua todas as categorias relativas à conta e campos relevantes, relações, opções e metadados. Documentar escopo e testar completude com um registro por entidade, incluindo decisão explícita sobre registros excluídos.

### E02 [ALTO] Limite fixo de 1.000 ciclos trunca histórico sem aviso

**Evidência** `presentation/viewmodel/ExportViewModel.kt:29,36-38`, `domain/usecase/clinical/ClinicalReportService.kt:32,57-59`, `data/local/realm/dao/CycleDao.kt:67-77`.

**Problema.** Portabilidade e relatório usam os 1.000 ciclos recentes independentemente da cobertura do intervalo solicitado.

**Cenário.** Banco com 1.001 ciclos não excluídos (inclusive histórico duplicado ou importado) → JSON contém somente os 1.000 mais recentes, sem contagem ou indicador de corte. Relatório de intervalo que contém o mais antigo também não consegue associar sintomas ao ciclo.

**Correção.** Percorrer todos os registros ativos em lotes na exportação; no relatório, consultar o intervalo incluindo o ciclo imediatamente anterior e o próximo início quando necessários para o cálculo.

### E03 [CRÍTICO] Falha de escrita de PDF/CSV pode encerrar o processo

**Evidência** `presentation/ui/clinical/ReportsScreen.kt:104-128`, `presentation/viewmodel/ReportsViewModel.kt:95-102`, `clinical/pdf/ClinicalPdfGenerator.kt:35-49`.

**Problema.** A coroutine da tela não captura exceções de I/O ou do gerador e o fechamento do documento depende de chegar à última linha.

**Cenário.** Usuária escolhe destino SAF e o provedor revoga acesso, falha durante a gravação ou lança `IOException` por espaço insuficiente → exceção sai de `scope.launch`, causando crash do processo e deixando um PDF parcial. A falta de feedback já havia sido registrada; o novo achado é a propagação não tratada a uma coroutine de UI e o encerramento incompleto do PDF.

**Correção.** Capturar exceções de I/O no chamador, fechar recursos em `finally`/`use`, abortar ou sinalizar arquivo incompleto e permitir nova tentativa. Tratar `openOutputStream=null` como falha explícita.

### E04 [ALTO] Exportações e relatórios podem apresentar ausência de dados após falha de consulta

**Evidência** `data/local/realm/dao/SymptomDao.kt:12-27`, `CycleDao.kt:67-82`, `ClinicalProfileDao.kt:12-25`, `MedicationDao.kt:13-27`, `domain/usecase/clinical/ClinicalReportService.kt:28-53`, `ExportViewModel.kt:26-31` (em presentation/viewmodel).

**Problema.** Os DAOs retornam vazio em falha de leitura, e exportação/relatório constroem um documento normal com esses valores. A revisão anterior tratou o problema geral dos DAOs; aqui a consequência é um arquivo permanente que se apresenta como histórico clínico ou portabilidade completa.

**Cenário.** Realm retorna erro ao consultar sintomas, mas perfil e ciclos são carregados → relatório indica zero dias de dor e PDF declara ausência de sangramento relevante; JSON exporta `symptoms: []`. A usuária pode compartilhar esse documento ou excluir a conta acreditando ter preservado os dados.

**Correção.** Propagar erro de leitura e exigir sucesso de todas as fontes necessárias antes de produzir o arquivo final. Diferenciar consulta vazia de consulta falha.

### E05 [MÉDIO] Exportação JSON pode falhar ao serializar medições não finitas

**Evidência** `presentation/viewmodel/SymptomViewModel.kt:130-149`, `export/ExportBuilder.kt:17-20,54-65`.

**Problema.** O método aceita qualquer Double, inclusive NaN ou infinito, mas o serializador JSON padrão rejeita valores especiais.

**Cenário.** Uma entrada numérica convertida para `Double.POSITIVE_INFINITY` (por exemplo uma sequência extremamente longa de dígitos), ou um registro legado não finito, é persistida. A exportação de toda a conta falha ao codificar esse valor. A mesma entrada NaN em dor causa falha de `roundToInt` no cálculo do relatório.

**Correção.** Validar `isFinite()` e faixa conforme categoria antes de persistir; tratar dado legado inválido explicitamente em relatório e exportação, preservando a indicação de qualidade do dado.

**Verificações adicionais.** O PDF percorre as seções e a matriz de sangramento sem limite explícito de linhas. JSON, CSV e PDF escrevem diretamente no URI selecionado pelo SAF; não há criação de arquivo temporário de compartilhamento nesse fluxo. O gerador PDF não registra nome ou conteúdo clínico em log. O serviço captura UID para suas próprias consultas; riscos de concorrência com exclusão e exportação de estado obsoleto estão descritos em A01 e V05.

## 7. Billing

### B01 [ALTO] Reconciliação e reconhecimento da compra não sobrevivem a falhas de rede

**Evidência** `billing/BillingManager.kt:68-87,113-123,146-169,223-231`.

**Problema.** Desconexão e erro de acknowledge apenas geram log. O Pro é liberado antes de confirmar reconhecimento e não existe retry persistente ou reconsulta sistemática ao voltar ao foreground.

**Cenário.** Google confirma cobrança, conexão cai antes do callback ou acknowledge falha; o aplicativo fica sem acesso mesmo com compra paga, ou concede Pro enquanto a compra permanece sem reconhecimento. Se o reconhecimento da compra inicial não ocorrer dentro da janela da Play, ela pode ser reembolsada e revogada; o Boolean local não reflete isso até consulta futura.

**Correção.** Observar reconexão e foreground, reconciliar compras com tentativas limitadas e persistir ações pendentes, distinguir status desconhecido/pendente/ativo/revogado e só confirmar a conclusão quando suportada pelos resultados. [Integração Billing](https://developer.android.com/google/play/billing/integrate).

### B02 [ALTO] Entitlement é inteiramente local e não valida identidade, vigência ou unicidade da compra

**Evidência** `billing/BillingManager.kt:39-42,152-191,199-220`.

**Problema.** Há verificação RSA do payload e do certificado do APK, o que melhora a resistência a compras fabricadas e repacotamento; porém a decisão de acesso é um Boolean mutável no processo e não consulta estado/token de compra em um serviço confiável. A rotina também aceita compra PURCHASED assinada de qualquer produto recebido, sem verificar `purchase.products`.

**Cenário.** Em dispositivo instrumentado, uma resposta de compra antiga assinada pode ser reapresentada à lógica local ou a decisão local pode ser alterada, sem reconciliação de expiração/revogação externa. Se o catálogo passar a ter outro produto de assinatura, uma compra válida daquele produto também habilita o Pro.

**Correção.** Validar ID de produto e integridade dos dados, eliminar caminhos fail-open (chave ou lista de certificados vazia), vincular token ao entitlement esperado e, se a monetização exigir proteção contra clientes adulterados, validar no backend pela Google Play Developer API e acompanhar revogações. [Integração Billing](https://developer.android.com/google/play/billing/integrate).

### B03 [ALTO] Assinatura não está vinculada à conta do CycleTrack

**Evidência** `billing/BillingManager.kt:44-50,125-143,152-169`, `presentation/viewmodel/ContraceptiveViewModel.kt:34`, `ReportsViewModel.kt:41`.

**Problema.** O estado Pro é singleton global por processo e as compras nunca recebem identificador ofuscado da conta autenticada. A restauração depende da conta Google Play do aparelho, sem política de vínculo com UID Firebase.

**Cenário.** A assina o Pro, sai e B entra no mesmo aparelho e conta Play. B herda `isPro=true`. Se A usar outro dispositivo com Play diferente, entrar apenas no mesmo Firebase não recupera o direito. Se a intenção comercial for licença por conta Play, o primeiro efeito pode ser deliberado, mas essa política não está explicitada nem há reconciliação de usuário.

**Correção.** Definir a unidade de entitlement e implementar essa regra. Para licença por UID do app, usar identificador ofuscado na compra, vínculo no serviço de validação e estado recalculado na troca de conta. Manter restauração segura de compras sem identificador.

### B04 [MÉDIO] Resposta da compra parcial sobrescreve o entitlement global

**Evidência** `billing/BillingManager.kt:114-123,146-169`.

**Problema.** Tanto a lista completa consultada quanto a lista entregue pelo callback são usadas como fotografia integral da assinatura; cada execução começa com `entitled=false`.

**Cenário.** Consulta retorna assinatura ativa e callback de uma compra pendente ou de uma nova oferta chega depois, contendo apenas a compra alterada. A rotina coloca o Pro em false mesmo com assinatura ativa. Uma resposta de consulta mais antiga também pode sobrescrever estado mais novo.

**Correção.** Tratar callbacks como eventos que iniciam reconciliação, consultar a lista de compras atual, validar produto e publicar somente a geração mais recente de consulta.

### B05 [MÉDIO] Erros da abertura da compra são ignorados e estados intermediários ficam invisíveis

**Evidência** `billing/BillingManager.kt:133-149,119-122`.

**Problema.** O retorno síncrono de `launchBillingFlow` não é lido e callbacks que não têm código OK são descartados. Além do problema de preço/carregamento já reportado, não se distingue compra cancelada, item já possuído, erro de serviço e compra pendente.

**Cenário.** Usuária já possui a assinatura e tenta novamente; Play responde ITEM_ALREADY_OWNED; nenhuma consulta de restauração ocorre e a tela continua oferecendo compra.

**Correção.** Tratar códigos do lançamento e callback, em especial item já possuído (reconsulta), indisponibilidade (reconectar) e pending (informar estado), expondo resultado para a UI.

### B06 [MÉDIO] Oferta promocional apresenta apenas a primeira fase de cobrança

**Evidência** `billing/BillingManager.kt:100-106,133-140`, `presentation/ui/clinical/SubscriptionScreen.kt:139-160`.

**Problema.** `firstOrNull` escolhe uma oferta sem regra explícita e o preço mostrado é da primeira fase, que pode ser trial ou valor introdutório, não necessariamente da renovação.

**Cenário.** Oferta de teste grátis de sete dias seguida de assinatura mensal paga. A fase inicial pode ter preço zero e a tela exibe esse valor como se fosse recorrente, enquanto o fluxo Play usa aquela oferta. Depende da configuração de ofertas publicada.

**Correção.** Selecionar base plan/offer por identificador e mostrar duração, fases promocionais e preço recorrente de forma coerente com a oferta escolhida.

**Verificações adicionais.** A única venda declarada é assinatura `SUBS`, então consumo de compra não se aplica. Há consulta de restauração ao conectar; a lacuna de estado inicial restrito a Relatórios/Assinatura já foi documentada em 15/12 e não foi recontada.

## 8. ViewModels

### V01 [ALTO] Onboarding declara conclusão antes de gravar os dados essenciais

**Evidência** `presentation/viewmodel/OnboardingViewModel.kt:62-93,95-148`, `presentation/ui/onboarding/OnboardingScreen.kt:60-61`.

**Problema.** O perfil é marcado como concluído antes do ciclo, e `finishOnboarding` retorna Unit mesmo se falhar. A tela chama `onFinish` incondicionalmente.

**Cenário.** A escrita do ciclo lança exceção após perfil salvo → onboarding termina, a usuária entra na Home sem ciclo e condições/gestação/método sequer são tentados. Uma nova tentativa pode recriar ciclos ou métodos com UUIDs diferentes. Este é o problema de consistência transacional introduzido após persistir respostas adicionais, distinto da omissão de respostas já revisada.

**Correção.** Persistir etapas essenciais atomicamente e marcar conclusão por último; devolver resultado estruturado, permitir retry idempotente e impedir navegação até sucesso confirmado.

### V02 [ALTO] Encerramento de gravidez pode revelar outra gravidez ativa

**Evidência** `presentation/viewmodel/PregnancyViewModel.kt:47-65,81-91`, `data/local/realm/dao/PregnancyDao.kt:31-41`, `presentation/ui/pregnancy/PregnancyScreen.kt:94-102`.

**Problema.** Iniciar ou substituir cria UUID sempre novo sem encerrar a gravidez ativa. A rotina não marca loading durante a gravação, possibilitando dois envios antes de `load`.

**Cenário.** Toque duplo em salvar no formulário novo gera duas gravidezes ACTIVE. Encerrar a que aparece na tela altera apenas uma; a consulta seleciona a outra e o app volta a exibir gestação ativa imediatamente.

**Correção.** Restringir entidade ativa a uma por usuária em transação, tornar início idempotente, desabilitar ações concorrentes e encerrar a gravidez identificada sem revelar registros indevidamente ativos.

### V03 [ALTO] Seleção de data e gravações de sintomas competem pelo mesmo estado

**Evidência** `presentation/viewmodel/SymptomViewModel.kt:46-58,66-85,97-121,130-154,173-198`, `presentation/ui/logging/LoggingScreen.kt:276-288`.

**Problema.** As cargas e gravações são coroutines independentes e modificam uma lista global de sintomas, sem identificar a data selecionada nem cancelar respostas anteriores. A lista pode conter sintomas de dias diferentes e a UI lê o primeiro registro da categoria.

**Cenário.** Abrir 10/12 com peso 60 kg, mudar para 11/12 com peso 65 kg e voltar rapidamente. A resposta mais lenta de 11/12 sobrescreve 10/12; a tela mostra 65 kg em 10/12. Editar naquele momento grava sobre o ID de 10/12 usando o peso do dia errado. É uma corrida entre datas, distinta do salvamento por tecla já discutido.

**Correção.** Vincular a lista a UID e data, trocar a carga por `flatMapLatest` ou cancelar o job anterior, e aplicar resultados de escrita apenas ao estado correspondente, lendo o banco para decidir alternância.

### V04 [ALTO] Registro menstrual calcula a média com intervalos duplicados e mantém projeções antigas

**Evidência** `presentation/viewmodel/SymptomViewModel.kt:245-256`, `domain/model/Cycle.kt:45-65`.

**Problema.** O ciclo anterior tem `cycleLength` alterado via copy sem recalcular ovulação/janela armazenadas; a próxima estimativa inclui o comprimento estimado antigo do ciclo anterior mais o intervalo real.

**Cenário.** Único ciclo anterior estimado em 28 dias; início seguinte após 40 dias. A nova estimativa fica (28+40)/2 = 34, embora exista apenas um intervalo observado de 40. O ciclo anterior fica com duração 40, mas ovulação calculada para 28, produzindo registro internamente contraditório.

**Correção.** Calcular média de intervalos efetivamente observados e atualizar campos derivados juntos, preservando os dados históricos e diferenciando estimativa de observação.

### V05 [ALTO] Geração de relatórios simultâneos pode exportar período antigo

**Evidência** `presentation/viewmodel/ReportsViewModel.kt:61-93,96-102`, `presentation/ui/clinical/ReportsScreen.kt:104-128`.

**Problema.** Cada seleção inicia uma geração independente, sem cancelar a anterior; o relatório e o indicador de loading podem ser sobrescritos fora de ordem. O callback do SAF usa o relatório que estiver em memória ao retornar, inclusive sem verificar novamente entitlement, UID e período.

**Cenário.** Selecionar 180 dias, em seguida 30 dias; a consulta de 30 termina primeiro, a de 180 termina depois → seleção indica 30 dias e o estado contém 180. Exportar grava dados de período diferente do escolhido. Permite ainda concluir exportação após perda do direito se o SAF já foi aberto.

**Correção.** Cancelar geração anterior, publicar único estado com UID, intervalo e geração; congelar snapshot autorizado ao iniciar exportação e validar no retorno do SAF. Validar `start <= end` (ambas as datas futuras geram intervalo invertido nas linhas 70-73).

### V06 [ALTO] Injeção retroativa pode antecipar indevidamente próxima aplicação

**Evidência** `presentation/viewmodel/ContraceptiveViewModel.kt:155-172`.

**Problema.** Todo evento INJECTION muda a última aplicação e a próxima data mesmo quando a data do evento é anterior à última aplicação já salva; a gravação posterior ocorre em outro job.

**Cenário.** Aplicação atual em 10/12 com intervalo 30 dias, próxima 09/01. Registrar aplicação histórica de 10/11 → última aplicação passa a 10/11 e próxima a 10/12, data já expirada, que cancela o futuro lembrete.

**Correção.** Recalcular a aplicação mais recente do método dentro de uma transação com o evento. Recálculo também deve ocorrer ao editar/excluir eventos e atualizar a agenda somente após o commit local.

### V07 [ALTO] Formulário de contraceptivo aceita intervalo zero e próxima aplicação incoerente

**Evidência** `presentation/ui/contraceptive/AddContraceptiveMethodScreen.kt:101,228-238,284-289`, `presentation/viewmodel/ContraceptiveViewModel.kt:165-170`.

**Problema.** A validação exige somente tipo e início; intervalo zero, vazio ou acima do limite Int e data de última aplicação anterior ao início são aceitos. Zero ainda é convertido em null pelo mapper do repositório.

**Cenário.** Injetável, última aplicação hoje, intervalo 0 → próxima aplicação hoje; reminder pode ser cancelado por horário passado. Após reabrir, intervalo desaparece e o próximo evento não recalcula a data.

**Correção.** Validar intervalo positivo e representável, datas coerentes, e exigir inputs necessários para lembretes de aplicação. Permitir método sem agenda quando os dados forem desconhecidos, indicando isso.

### V08 [MÉDIO] Perfil clínico editado rapidamente sofre perda de última atualização

**Evidência** `presentation/viewmodel/ClinicalProfileViewModel.kt:34-63,95-107`, `data/local/realm/dao/ClinicalProfileDao.kt:27-34`.

**Problema.** Cada alteração de condição/irregularidade dispara uma escrita completa em dispatcher I/O, sem serializar snapshots. A carga inicial pode ainda sobrescrever condições editadas anteriormente.

**Cenário.** Marcar SOP e logo depois marcar irregularidade; a segunda escrita com ambos conclui primeiro e a primeira, com irregularidade=false, conclui depois. Reiniciar mostra a opção revertida apesar de ambas terem sido marcadas.

**Correção.** Consolidar um estado de edição, serializar atualizações por UID ou atualizar apenas o campo afetado em transação e bloquear alterações antes do carregamento inicial.

### V09 [MÉDIO] Ajustar duração do ciclo recria metadados do registro

**Evidência** `presentation/viewmodel/HomeViewModel.kt:159-167`, `domain/model/Cycle.kt:37-67`, `data/repository/CycleRepositoryImpl.kt:88-105`.

**Problema.** A edição cria novo Cycle e reaproveita apenas o ID, sobrescrevendo notas, origem, timestamps, flags, confiança e fase lútea com defaults.

**Cenário.** Ciclo histórico com notas ou origem Health Connect → alterar duração → as notas viram vazias e a origem manual, com novo timestamp de criação.

**Correção.** Aplicar copy sobre o ciclo persistido e substituir somente campos editáveis/derivados, preservando origem e criação, atualizando `updatedAt`.

### V10 [MÉDIO] Erros de perfil e registro diário persistem após operações bem-sucedidas

**Evidência** `presentation/viewmodel/UserProfileViewModel.kt:30-56`, `SymptomViewModel.kt:66-89,97-121,215-287`.

**Problema.** O erro é atribuído nas exceções, porém essas ações não limpam o valor em nova tentativa nem em sucesso. O SymptomViewModel só limpa no carregar data.

**Cenário.** Alterar objetivo com falha e repetir com sucesso; `error` mantém a mensagem anterior. No registro menstrual, falha seguida de novo registro mantém estado de erro junto da mensagem de sucesso.

**Correção.** Representar estado de cada operação e limpar erro no início/sucesso de nova tentativa correspondente, sem sobrescrever erros de ações independentes.

### V11 [MÉDIO] Conexão de parceiro antiga reaparece ao desconectar a mais recente

**Evidência** `presentation/viewmodel/PartnerViewModel.kt:48-59,88-92`, `data/local/realm/dao/PartnerDao.kt:13-21,70-74`.

**Problema.** Cada convite cria uma conexão nova, e desconectar exclui apenas a atualmente selecionada; o DAO chamado getActivePartner retorna simplesmente a mais recente de qualquer status.

**Cenário.** Gerar dois convites por toques rápidos ou repetição, desconectar o mais recente, reabrir a tela → o convite anterior reaparece. O caráter experimental do modo já foi reportado; este é o erro de integridade do histórico local.

**Correção.** Garantir unicidade de convite/conexão vigente por usuário e filtrar status ativo/pendente desejado, encerrando o anterior em uma operação atômica.

### V12 [BAIXO] Home realiza cargas redundantes sem controle de resultado atrasado

**Evidência** `presentation/viewmodel/HomeViewModel.kt:73-82,135-145`, `presentation/ui/home/HomeScreen.kt:126-127`, `presentation/ui/calendar/CalendarScreen.kt:91-92`.

**Problema.** A carga de init e novamente a de resume/efeito executam sem guard. A primeira pode finalizar e baixar isLoading enquanto a outra ainda trabalha.

**Cenário.** Abertura fria da tela Calendário dispara init e LaunchedEffect; duas leituras de gestação, ciclos e contagem. Uma atualização no meio permite resultados em ordem diferente.

**Correção.** Dar a carga um único Job ou fluxo reativo com cancelamento/debounce e publicar um estado consistente por vez.

**Verificações em todos os 14 ViewModels.** Auth, ClinicalProfile, Contraceptive, Export, Home, Insights, Onboarding, Partner, Pregnancy, Reminder, Reports, Subscription, Symptom e UserProfile foram inspecionados. Insights já possui proteção de carregamento concorrente e relança CancellationException. Export é suspenso e seu chamador captura exceções; Reports tem as exceções de escrita de E03. Subscription delega ao singleton. Não há campo Activity armazenado nesses ViewModels; Context mantido por Auth/Reports é ApplicationContext. Muitos blocos catch genéricos capturam também CancellationException; em especial no onboarding e exclusão isso exige correção junto aos fluxos V01/A02 para propagação de cancelamento e retomada confiável.

## 9. Injeção de dependências (di)

Os três arquivos `di/HiltModules.kt`, `data/di/FirebaseModule.kt` e `data/di/UseCaseModule.kt` foram percorridos. Os bindings das interfaces são distintos, e não foi identificado ciclo no grafo estático. Repositórios singleton são essencialmente stateless e recebem UID em consultas de lista; o problema de isolamento está em sessão, estado de navegação e nas operações por ID descritas em A01 e R04. BillingManager e gerenciadores de lembretes mantêm estado global conforme B03 e L03. Os casos de uso injetados sem consumidor e dispatchers nomeados não usados já foram inventariados na revisão anterior.

## 10. Segurança e privacidade

### S01 [MÉDIO] App não impede captura e miniaturas de telas com dados de saúde

**Evidência** `presentation/MainActivity.kt:26-39`, `app/src/main/AndroidManifest.xml:26-34`.

**Problema.** A Activity principal não configura proteção de conteúdo sensível na janela. O app usa mesma Activity para telas de sintomas, sexualidade, gestação e relatórios.

**Cenário.** A usuária coloca o app em segundo plano enquanto exibe registro clínico; dependendo do dispositivo/configuração, a miniatura dos recentes ou compartilhamento de tela pode expor a tela. Alguém que consegue visualizar o dispositivo desbloqueado tem acesso à informação mesmo sem abrir o app.

**Correção.** Oferecer proteção de janela em contextos sensíveis e evitar snapshots nos recentes de acordo com a política de privacidade do produto. Tornar opção explícita se captura for uma necessidade legítima da usuária.

### S02 [MÉDIO] Logs contêm tipo de lembrete clínico, contagem de ciclos e fragmento de token de compra

**Evidência** `presentation/viewmodel/ReminderViewModel.kt:72`, `HomeViewModel.kt:113,144`, `billing/BillingManager.kt:162`, `CycleTrackApplication.kt:24-26`.

**Problema.** O log do agendamento inclui o tipo clínico (ex.: contraceptivo ou ovulação); a Home registra a quantidade de ciclos e UUID do ciclo; billing registra prefixo do purchaseToken. Exceções são encaminhadas integralmente a Timber. A árvore atual só é instalada em DEBUG, entretanto logs de teste ainda podem ser acessados por pessoas com acesso ao dispositivo/ADB.

**Cenário.** Um agendamento de injetável falha → log identifica o contexto contraceptivo. Em build de depuração com dados reais, o total de ciclos e identificadores ficam expostos.

**Correção.** Registrar eventos técnicos com códigos genéricos, remover IDs e fragmentos de tokens e sanitizar mensagens de exceção. Não foi encontrado log explícito de texto de nota, valor de sintoma, DUM ou nome no código ativo.

### S03 [MÉDIO] Backup conserva preferências de lembretes e possíveis resíduos do banco auxiliar legado

**Evidência** `app/src/main/res/xml/backup_rules.xml:10-17`, `app/src/main/res/xml/data_extraction_rules.xml:11-26`, `reminders/ReminderPrefs.kt:11-31`.

**Problema.** As regras excluem corretamente `default.realm`, lock, management e a preferência de chave Realm em backup cloud e device-transfer. Porém mantêm preferências de lembretes com tipo opt-in e horário. O banco auxiliar de analytics é excluído da nuvem, mas não da transferência entre dispositivos; arquivos auxiliares de SQLite também não estão enumerados.

**Cenário.** Restaurar backup após ter habilitado injeção/ovulação → preferências de saúde e horários são restaurados em instalação nova, embora o Realm não tenha sido restaurado. Caso uma instalação antiga tenha efetivamente criado `cycletrack_analytics.db`, o device-transfer pode copiar resíduos desse banco. Room está apenas no legado no código corrente.

**Correção.** Excluir preferências de lembrete sensível, usar allowlist de preferências não sensíveis, cobrir diretório/arquivos auxiliares do banco legado e testar backup/restauração nos dois modos.

### S04 [BAIXO] Deep links do esquema customizado anunciam verificação que só faz sentido para App Links HTTPS

**Evidência** `app/src/main/AndroidManifest.xml:41-57`, `presentation/navigation/CycleTrackApp.kt:176-307`.

**Problema.** A Activity exportada necessária ao launcher também anuncia `cycletrack://app` e três caminhos https, mas não há deepLinks correspondentes no NavHost. O esquema customizado não tem mecanismo de verificação de domínio. Não foi encontrado processamento externo de extras capaz de consultar um registro arbitrário.

**Cenário.** Outro app registra `cycletrack://app`; pode capturar a abertura de links desse esquema. Um link recebido pelo CycleTrack abre somente a Activity inicial, sem resolver o destino anunciado.

**Correção.** Remover filtros sem uso ou implementar roteamento autenticado e verificação de App Links HTTPS. Não usar esquemas customizados para transportar credenciais ou dados de saúde.

### Verificações de manifest e TLS

- Permissões declaradas em `src/main/AndroidManifest.xml:5-11` (INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS) correspondem às funções ativas. O FileProvider e InitializationProvider são não exportados. A MainActivity exportada é necessária ao launcher. Não há evidência estática de caminhos que compartilhem o Realm pelo FileProvider (`res/xml/file_paths.xml` restringe os diretórios).
- `res/xml/network_security_config.xml:17-29` aplica TLS com confiança nas CAs do sistema em release e proíbe cleartext globalmente; em debug permite também certificados do usuário. Não há pin-set para host algum, incluindo endpoints do Firebase Auth. URLs de termos e privacidade abrem navegador, e Google Play Billing opera pela biblioteca/serviço do Play. O Android desaconselha pinning indiscriminado pelo risco operacional da rotação de certificados; não foi encontrado um endpoint proprietário ativo que necessite de política de pinning. A ausência de pinning, por si, não caracteriza vulnerabilidade demonstrada. [Segurança TLS no Android](https://developer.android.com/privacy-and-security/security-ssl).
- `RealmEncryption.kt:22-39` gera chave aleatória de 64 bytes e guarda em EncryptedSharedPreferences com MasterKey. O arquivo sensível está coberto pelas regras de backup. A fragilidade dominante é a reação destrutiva à abertura falha em D01. Não foi inspecionada configuração remota de Firebase/Play ou manifest final gerado.

## 11. Testes

### T01 [MÉDIO] Caminho de falha de exclusão não garante preservação da conta

**Evidência** `app/src/test/java/com/seuapp/cycletrack/domain/usecase/impl/DeleteAllUserDataUseCaseImplTest.kt:102-122`.

**Problema.** Há testes de falha de um repositório, continuidade best-effort e falha remota. Eles não verificam a propriedade de que a exclusão remota jamais é iniciada se uma tabela falhou, permitindo A02.

**Cenário.** `symptomRepository` lança, `authRepository.deleteAccount()` tem sucesso e a asserção exige apenas Result.failure e tentativas de outros repositórios.

**Correção.** Assegurar `coVerify(exactly=0)` para remoção de conta quando falha local, e cobrir mudança de UID durante a operação.

### T02 [MÉDIO] Teste de onboarding aceita perfil concluído depois de falha essencial

**Evidência** `app/src/test/java/com/seuapp/cycletrack/presentation/viewmodel/OnboardingViewModelTest.kt:130-169`.

**Problema.** Existe teste de caminho de erro do ciclo e de falha clínica, mas o contrato de retorno Unit não permite exigir que a navegação seja bloqueada.

**Cenário.** Simular `upsertCycle` lançando; perfil já persistido com onboardingCompleted=true, teste verifica apenas interrupção das etapas adicionais. Uma instalação real avança mesmo assim.

**Correção.** Testar resultado de falha, ausência de conclusão, retry idempotente e recuperação de falha parcial.

### T03 [MÉDIO] Testes de ciclo não cobrem falha parcial ou concorrência

**Evidência** `app/src/test/java/com/seuapp/cycletrack/presentation/viewmodel/SymptomViewModelPeriodTest.kt:57-113`, `app/src/test/java/com/seuapp/cycletrack/domain/model/CycleClinicalAccuracyTest.kt:27-90`.

**Problema.** Os casos ativos cobrem ciclos de 28/30/35 dias, janela de seis dias, primeiro registro, novo período, repetição e backfill, mas não falha do segundo upsert, disputa de duas gravações, intervalo inferior à fase lútea ou virada de data. As suítes `CycleUseCasesTest.kt.disabled` e `CyclePredictionEngineTest.kt.disabled` estão desabilitadas.

**Cenário.** O primeiro upsert do novo período funciona, o segundo falha; não há asserção de atomicidade. Dois registros simultâneos podem duplicar o início.

**Correção.** Testes de falha no repositório com transação, reentrada concorrente, intervalo curto/longo, calendário de fevereiro bissexto e troca de ano; injetar Clock para controlar hoje.

### Cinco maiores lacunas sem arquivo de teste correspondente em src/test

| Prioridade | Arquivo de produção | Cenário crítico a cobrir |
|---|---|---|
| 1 | `CycleTrackApplication.kt:29-54` | Falha de schema/chave na abertura preserva o arquivo original; migração das versões publicadas preserva todos os registros por UID. |
| 2 | `billing/BillingManager.kt:68-231` | Compra pendente, callback perdido, assinatura vencida, produto inesperado, falha de acknowledge, troca de UID e respostas fora de ordem. |
| 3 | `presentation/viewmodel/AuthViewModel.kt:108-193` | Login/logout concorrente, reautenticação versus erro de conexão e navegação somente após exclusão integral. |
| 4 | `presentation/viewmodel/ExportViewModel.kt:25-38` | Todas as famílias de dados e mais de 1.000 ciclos, falha de fonte, isolamento por UID; há teste de ExportBuilder, mas não do carregamento e completude do ViewModel. |
| 5 | `presentation/viewmodel/ReportsViewModel.kt:61-106` | Seleção concorrente de períodos, falha de fonte e I/O, exportação com sessão/entitlement alterados; testes do cálculo puro não cobrem orquestração. |

### Inventário de cobertura

- 18 arquivos `.kt` ativos em src/test e dois `.kt.disabled`. Existem testes de cálculo clínico, comparação contraceptiva, precisão clínica do ciclo, PregnancyMath, labels, perfil clínico, calendário, agendamento matemático, JSON, aplicação de respostas, exclusão LGPD e ViewModels de sintomas (período), gravidez, onboarding, contraceptivo, insights e gravidez na Home.
- `ReminderSchedulerTest.kt:22-61` cobre cálculo com horários anteriores/posteriores, data passada/futura e parse inválido, sem verificar inicialização real, revogação de permissão ou DST.
- `HomeViewModelPregnancyTest.kt:90-99` cobre falha de atualização de gravidez preservando o estado anterior. É um bom caso de erro, porém o DAO real retorna null em falha, portanto um teste com exceção lançada não reproduz o comportamento da implementação concreta.
- `OnboardingViewModelTest` e `DeleteAllUserDataUseCaseImplTest` têm caminhos de erro, com as ressalvas acima. Não foi executado nenhum teste.

## Inventário de leitura por diretório

| Diretório | Arquivos | Verificação |
|---|---:|---|
| domain/usecase | 36 | 15 contratos/gerador, 14 implementações e 7 helpers/cálculos nos subdiretórios; regras, datas, relatórios e exclusão. |
| domain/repository | 8 | Contratos de identidade, mutação, consulta e exclusão. |
| data/repository | 7 | Mapeamentos, transações, limites e UID. |
| data/local/realm | 19 | Nove DAOs, nove entidades e RealmEncryption; inicialização/migração em Application. |
| data/session | 1 | Origem UID e fallback. |
| data/remote/firebase | 1 | Auth, listener, atualização e exclusão remota. |
| reminders | 7 | Dois managers, prefs, type, scheduler, notifier e worker. |
| clinical/pdf | 1 | Recursos, conteúdo e fechamento PDF. |
| export | 1 | DTOs, serialização e integridade. |
| billing | 1 | Setup, compra, restauração, verificações e acknowledge. |
| presentation/viewmodel | 14 | Todos os ViewModels listados na seção 8. |
| di | 1 | Módulos de repositórios e coroutines. |
| data/di | 2 | Firebase e UseCases. |

**Resultado:** a revisão identificou falhas de produção, riscos condicionais com cenários descritos e lacunas de robustez. As verificações em dispositivo devem priorizar os caminhos que dependem de concorrência, back stack, armazenamento, integração Play e migração das versões publicadas.

