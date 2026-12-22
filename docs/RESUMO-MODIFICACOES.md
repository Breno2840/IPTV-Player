# Resumo de modificações — IPTV Player

> Documento único de acompanhamento do projeto nativo. Atualizar este arquivo em toda etapa relevante para preservar decisões, alterações, pendências e resultados de validação.

## Estado atual

- **Repositório:** `Breno2840/IPTV-Player`
- **Branch de trabalho:** `feature/kotlin-native`
- **Commit-base:** `5723f75871585186d38565d2076b0f4f5da782e3`
- **Plataforma:** Android nativo com Kotlin e Jetpack Compose.
- **Módulos:** `core`, `player`, `mobile` e `tv`.
- **Versões configuradas:** AGP 8.9.1, Kotlin 2.1.10, Gradle 8.11.1, Compose BOM 2025.02.00 e Media3 1.6.0.
- **SDK:** compile/target 35; mínimo Android 7.0 (API 24).
- **Identificadores:** `com.breno2840.iptv` e `com.breno2840.iptv.tv`.

## Histórico

### 1. Fundação limpa em Kotlin

- Criada a branch `feature/kotlin-native` a partir da `main`.
- Criada uma estrutura Android multi-módulo:
  - `core`: domínio e funcionalidades compartilhadas.
  - `player`: camada de reprodução baseada em AndroidX Media3.
  - `mobile`: aplicativo para celulares com Compose e Material 3.
  - `tv`: aplicativo Android TV independente, preparado para navegação por controle remoto.
- Configurados Gradle Kotlin DSL, catálogo de versões e manifests.
- Criadas telas iniciais provisórias para mobile e TV.
- Adicionado workflow do GitHub Actions para tentar compilar os quatro módulos e publicar os APKs de depuração como artefatos.
- Commit: `5723f75871585186d38565d2076b0f4f5da782e3` — `Start clean native Kotlin Android architecture`.

## Requisitos definidos pelo usuário

### Fontes de conteúdo e autenticação

O aplicativo deverá aceitar três formas de adicionar uma fonte IPTV, com a seguinte prioridade definida pelo usuário:

1. **M3U como primeiro padrão de integração:** é a base inicial do projeto.
2. **Arquivo M3U local:** selecionar um arquivo no dispositivo.
3. **URL M3U remota:** informar um link para carregar/atualizar a playlist.
4. **Acesso por usuário e senha (Xtream Codes):** integração posterior, com endereço do servidor, usuário e senha; não será o primeiro padrão.

Arquivo local e URL remota são duas maneiras de fornecer uma playlist M3U e devem ser priorizadas antes da integração Xtream Codes. Todas as formas implementadas devem convergir para uma biblioteca comum de conteúdo, respeitando os dados realmente fornecidos pelo provedor (canais ao vivo, filmes, séries, grupos/categorias e EPG quando disponível). Não presumir que toda playlist M3U contenha filmes, séries ou guia.

### Seleção automática e manual da interface

- O app deve identificar automaticamente se está em um dispositivo Android TV/televisão e escolher a interface apropriada.
- Nas configurações haverá uma opção explícita **Modo Android TV** para ativar manualmente a interface de TV quando uma TV Box genérica ou televisão não for reconhecida corretamente.
- O modo manual deve priorizar navegação por controle remoto, foco bem visível, alvos maiores e layout apropriado para uso à distância.
- A opção manual deve permitir retornar ao modo automático/desativado.
- Mobile e TV devem compartilhar domínio, fontes de dados e reprodução sempre que possível, mantendo experiências visuais adaptadas ao dispositivo.

### Comportamento e apresentação do modo TV

- Depois que houver uma fonte configurada e um canal assistido anteriormente, iniciar diretamente a reprodução do último canal ao abrir o aplicativo.
- O botão Menu do controle remoto abre as configurações durante a reprodução.
- Se as configurações ficarem 20 segundos sem qualquer comando/interação, fechá-las automaticamente e retornar à reprodução.
- Ao sintonizar/abrir um canal, exibir apenas o nome do canal em uma identificação discreta e profissional. Não exibir logotipo, banner ou elementos decorativos desnecessários.

## Situação funcional

| Área | Situação |
|---|---|
| Estrutura multi-módulo | Criada |
| Projeto Kotlin/Compose | Configuração inicial criada |
| Aplicativo mobile | Tela provisória |
| Aplicativo Android TV | Tela provisória |
| Dependências Media3 | Declaradas |
| M3U como primeiro padrão de integração | Modelos e parser compartilhados implementados; importação/UI pendente |
| Arquivo M3U local | Requisito definido; SAF/importação ainda pendente |
| URL M3U remota | Loader HTTP(S) implementado; integração de tela/persistência pendente |
| Login/senha (Xtream Codes) | Integração posterior; não implementada |
| Detecção automática de Android TV | Requisito definido; não implementado |
| Ativação manual do Modo Android TV nas configurações | Requisito definido; não implementado |
| Reprodução de mídia | Não implementada |
| EPG/guia de programação | Não implementado |
| Favoritos e histórico | Não implementados |
| Temas e personalização | Não implementados |
| Sobre, créditos e licenças | Não implementados |
| Teste real de compilação | Build dos quatro módulos aprovado no workflow 50566454819; workflow atualizado para executar também os testes unitários do core, aguardando nova validação |

## Implementação — base compartilhada M3U

- Criado `core/.../model/IptvSource.kt` com os modelos `IptvSource`, `SourceType` e `PlaylistEntry`.
- Criado `core/.../playlist/M3uParser.kt` para interpretar `#EXTINF`, nome do canal, atributos `tvg-*`, grupos (`group-title`/`tvg-group` e `#EXTGRP`) e URL do stream. Metadados opcionais são preservados, mas não são obrigatórios.
- Criado `core/.../playlist/M3uLoader.kt` para carregar playlists remotas HTTP/HTTPS com timeouts, redirecionamentos e validação de status HTTP.
- IDs dos itens são estáveis por conteúdo (SHA-256 truncado), permitindo futura persistência/favoritos sem depender da posição na lista.
- A camada comum não presume que cada entrada M3U seja filme/série; classificação avançada depende de metadados confiáveis do provedor.
- Esta etapa ainda não inclui tela de importação SAF, armazenamento persistente, reprodução ou interface TV funcional.

## Diretrizes de implementação

- Manter a versão Flutter antiga intocada; o trabalho atual é na versão nativa Kotlin.
- Usar Kotlin e Jetpack Compose; evitar Java e telas baseadas em XML.
- Compartilhar regras de negócio entre mobile e TV, mantendo interfaces adaptadas a cada dispositivo.
- Manter o projeto organizado por responsabilidades, sem concentrar tudo nas Activities.
- Usar AndroidX Media3 para reprodução.
- Preservar compatibilidade com Android 7.0 (API 24), salvo decisão técnica justificada.
- Usar o seletor de documentos/Storage Access Framework para importar arquivos locais, evitando solicitar acesso amplo ao armazenamento sem necessidade.
- Proteger credenciais de acesso e evitar registrá-las em logs.
- Não presumir que toda fonte IPTV oferece os mesmos tipos de conteúdo ou metadados.
- Registrar neste arquivo as mudanças, arquivos relevantes, decisões, áreas preservadas e testes/compilações realizados em cada etapa.
- Não declarar build aprovado sem resultado verificável do Gradle ou do GitHub Actions.

## Próximas etapas planejadas

1. Integrar o parser compartilhado à interface e persistir as fontes e itens.
2. Implementar importação de arquivo local com Storage Access Framework e permissão persistente de leitura.
3. Integrar a entrada e atualização de playlist por URL M3U à interface.
4. Após concluir a base M3U, implementar integração de login/senha com API Xtream Codes compatível, com armazenamento seguro das credenciais.
5. Implementar persistência local das fontes e recuperação após reiniciar o app.
6. Implementar detecção automática de TV e preferência manual de Modo Android TV nas configurações.
7. Construir as experiências mobile e TV sobre a mesma camada de domínio, incluindo retomada do último canal, menu de configurações com timeout de 20 segundos e identificação minimalista do canal.
8. Integrar reprodução com Media3.
9. Adicionar recursos como favoritos, busca, histórico e EPG quando disponível.
10. Finalizar temas, tela Sobre, créditos e licenças.
11. Validar builds e testar em dispositivos reais e Android TV.

## Revisão e correções da base M3U

- O workflow `50565908102` falhou em `:core:compileDebugKotlin` porque o target de compilação Java estava em 1.8 enquanto Kotlin estava em 17.
- Os quatro módulos (`core`, `player`, `mobile`, `tv`) foram ajustados para alinhar `sourceCompatibility`, `targetCompatibility` e `kotlinOptions.jvmTarget` em Java 17.
- O workflow seguinte, `50566223868`, confirmou que a divergência de targets deixou de ser o bloqueio, mas encontrou um erro Kotlin no parser: a função `parseLines` recebe `Iterable<String>`, enquanto a sobrecarga de `parse(InputStream)` passava diretamente um `BufferedReader`.
- Corrigido `M3uParser.kt` para consumir o leitor com `readLines()` antes de chamar `parseLines`. Commit da correção: `df253b527e696f37fe89082b7d509f8d7f05a41e`.
- Arquivos alterados nesta correção: `core/src/main/java/com/breno2840/iptv/core/playlist/M3uParser.kt` e este documento.
- Áreas preservadas: módulos mobile/TV, configuração de playback, modelos de domínio e versão Flutter original.
- **Status:** a correção do erro de tipo foi enviada, mas ainda precisa de uma nova execução do workflow para validar a compilação completa. Não avançar com funcionalidades até esse resultado.

## Registro de validação

- A estrutura, os arquivos Kotlin e as configurações Gradle foram inspecionados no GitHub.
- Foram adicionados os modelos compartilhados de fonte/entrada, parser M3U e loader HTTP(S). Xtream Codes permanece posterior.
- Os comportamentos da TV solicitados foram registrados como requisitos.
- O log do workflow `50566223868` foi analisado; erro encontrado em `M3uParser.kt:13` e corrigido.
- **Não declarar build aprovado até o próximo workflow concluir com sucesso.**


## Correção do parser M3U e testes de regressão

- O workflow 50566454819 concluiu com sucesso: os quatro módulos (core, player, mobile e tv) foram compilados e os APKs de depuração foram publicados como artefatos.
- Corrigida a separação do nome de exibição em linhas #EXTINF: a vírgula separadora agora é identificada somente fora de atributos entre aspas simples ou duplas. Isso preserva valores como tvg-name="CNN, International" e group-title="News, World".
- Adicionada dependência JUnit 4.13.2 ao módulo core e testes de regressão para atributos com vírgulas, nome alternativo via tvg-name e vírgulas no nome de exibição.
- Arquivos alterados: core/src/main/java/com/breno2840/iptv/core/playlist/M3uParser.kt; core/build.gradle.kts; core/src/test/java/com/breno2840/iptv/core/playlist/M3uParserTest.kt; .github/workflows/android.yml; este documento.
- Áreas preservadas: módulos player, mobile e tv, arquitetura compartilhada, modelos de fonte e versão Flutter antiga.
- Ponto de segurança pendente: M3uLoader aceita URLs HTTP e HTTPS, mas os manifests atuais não declaram permissão global para tráfego cleartext. Em Android com target 35, HTTP pode ser bloqueado pela política padrão. Não foi habilitada permissão global automaticamente, pois isso amplia a superfície de tráfego sem criptografia. Antes da integração de URLs, decidir uma política explícita: priorizar HTTPS e apresentar aviso/consentimento quando uma fonte HTTP for adicionada, ou habilitar HTTP conscientemente com o risco de interceptação/modificação do tráfego.
- Validação após esta alteração: aguardar o workflow disparado pelas correções e testes. O build verde 50566454819 valida a etapa anterior, não esta revisão.


## Persistência segura das fontes M3U

- O workflow `50567125923` concluiu com sucesso: testes unitários do módulo `core` e compilação dos módulos `core`, `player`, `mobile` e `tv` aprovados.
- Iniciada a persistência compartilhada das fontes M3U e das entradas analisadas, para que Mobile e Android TV utilizem a mesma biblioteca após reiniciar o aplicativo.
- Adicionado `IptvSourceStore` em `core/src/main/java/com/breno2840/iptv/core/storage/IptvSourceStore.kt`: observa fontes por Flow, salva/atualiza uma fonte junto com sua última playlist válida e remove fontes por ID.
- O conteúdo serializado é criptografado com AES-GCM usando uma chave gerenciada pelo Android Keystore antes de ser gravado no Preferences DataStore. Isso protege também tokens que possam estar presentes na URL remota.
- Dependências adicionadas ao módulo `core`: AndroidX Core KTX, Preferences DataStore e Coroutines Android.
- Arquivos alterados/adicionados nesta etapa: `core/build.gradle.kts`, `core/src/main/java/com/breno2840/iptv/core/storage/IptvSourceStore.kt` e este documento.
- Áreas preservadas: parser M3U e seus testes, loader remoto, modelos existentes, módulos de reprodução, interfaces Mobile/TV e versão Flutter antiga.
- A persistência está sendo construída na camada compartilhada, portanto não pertence exclusivamente a um APK. A próxima validação precisa executar testes e compilar os dois aplicativos.
- HTTP continua sem liberação global: a decisão de permitir HTTP com aviso explícito ainda precisa de confirmação clara; HTTPS segue preferencial.


## Política explícita para URLs HTTP e HTTPS

- Decisão confirmada pelo usuário: HTTPS permanece como opção recomendada; URLs HTTP só podem ser carregadas após aviso claro e consentimento explícito sobre a ausência de criptografia e o risco de interceptação/modificação.
- Criada `M3uUrlPolicy` na camada compartilhada para validar esquemas e bloquear HTTP por padrão. A chamada exige `allowInsecureHttp = true` para HTTP.
- Atualizado `M3uLoader.load`: consentimento HTTP é falso por padrão; redirecionamentos são tratados manualmente, limitados a cinco saltos e revalidados. Um endereço iniciado em HTTPS não pode ser rebaixado para HTTP por redirecionamento.
- Os manifests Mobile e TV permitem tráfego cleartext na camada Android para que HTTP possa funcionar quando autorizado. Essa permissão técnica não substitui o bloqueio da camada compartilhada: o loader continua recusando HTTP sem consentimento explícito. Novos caminhos de rede devem usar a mesma política.
- Adicionados testes unitários para HTTPS sem consentimento, HTTP bloqueado por padrão, HTTP com consentimento e rejeição de esquemas não suportados.
- Arquivos alterados/adicionados: `core/src/main/java/com/breno2840/iptv/core/playlist/M3uLoader.kt`, `core/src/main/java/com/breno2840/iptv/core/playlist/M3uUrlPolicy.kt`, `core/src/test/java/com/breno2840/iptv/core/playlist/M3uUrlPolicyTest.kt`, manifests de `mobile` e `tv`, e este documento.
- A interface de confirmação ainda será conectada quando a tela de adicionar playlist for implementada. Até lá, nenhuma tela deve passar consentimento HTTP automaticamente.
- Status de build: alterações enviadas; aguardando workflow com testes e compilação dos dois APKs.


## Integração inicial de fontes M3U nas interfaces

- Criado `M3uSourceRepository` na camada `core`, centralizando importação de arquivos locais e playlists remotas. O processamento de leitura/rede ocorre em `Dispatchers.IO`, e cada importação válida é salva no `IptvSourceStore` criptografado.
- Mobile: a tela inicial agora permite escolher um documento pelo Storage Access Framework, informar uma URL M3U, visualizar fontes importadas e uma prévia dos canais, além de remover uma fonte.
- Android TV: adicionada uma interface própria em layout amplo, com controles grandes e navegação por foco/controle remoto, oferecendo os mesmos fluxos de importação e biblioteca compartilhada.
- URLs HTTPS seguem sem aviso adicional. Para HTTP, as duas interfaces exibem aviso sobre tráfego sem criptografia e exigem confirmação explícita antes de chamar o loader com autorização. Cancelar o aviso não libera a conexão.
- Ajustados os manifests Mobile e TV com `usesCleartextTraffic=true` para permitir a conexão HTTP tecnicamente. A segurança depende de todo acesso de rede passar pelo loader/política compartilhada; a interface nunca autoriza HTTP automaticamente.
- Arquivos alterados/adicionados: `core/.../playlist/M3uSourceRepository.kt`, `mobile/.../MainActivity.kt`, `tv/.../MainActivity.kt`, manifests Mobile/TV e este documento.
- Áreas preservadas: parser e seus testes, criptografia AES-GCM/Android Keystore da persistência, regras de URL e redirecionamento, módulos Media3 e versão Flutter antiga.
- Limites desta etapa: ainda não há reprodução de canais, seleção de canal para player, atualização automática de playlists remotas, Xtream Codes, EPG ou retomada do último canal. A tela apresenta a biblioteca e uma prévia para validar a importação.
- **Validação:** commits enviados à branch `feature/kotlin-native`; aguardando GitHub Actions para executar testes do core e compilar/publicar os APKs Mobile e TV. Não considerar esta etapa aprovada até o workflow concluir.


## Primeira integração de reprodução com Media3

- Preparada a camada compartilhada `player` com `IptvPlayerEngine`, baseada em ExoPlayer/Media3, para preparar, iniciar, pausar, retomar e liberar sessões de reprodução.
- Criado `IptvPlayerSurface`, uma superfície Compose reutilizável com `PlayerView`, sem controles visuais impostos pelo mecanismo. Cada aplicativo mantém seus próprios controles.
- Mobile e Android TV agora apresentam os canais importados como opções selecionáveis. Ao selecionar um canal, abrem a superfície de reprodução com o nome do canal e controles básicos de pausar, continuar e fechar.
- Antes de reproduzir um endereço de transmissão HTTP, cada aplicativo apresenta aviso e exige consentimento explícito. HTTPS segue diretamente. A regra é aplicada também ao endereço individual do canal, não apenas à URL da playlist.
- O mecanismo é liberado quando a tela proprietária sai de composição; erros do Media3 são apresentados na interface.
- Arquivos alterados: `player/build.gradle.kts`, `player/.../IptvPlayerEngine.kt`, `player/.../IptvPlayerSurface.kt`, `mobile/.../MainActivity.kt`, `tv/.../MainActivity.kt` e este documento.
- Limites ainda pendentes: validar o build completo; testar reprodução real em dispositivos e fluxos HLS/TS; implementar navegação de canais durante a reprodução, retomada do último canal e comportamento TV de abrir diretamente no último canal. A reprodução depende de URLs de stream válidas e compatíveis com Media3.
- **Validação:** workflow disparado pelas alterações; aguardar resultado antes de considerar esta etapa aprovada.


## Retomada do último canal na Android TV

- Adicionado `TvPlaybackStore` em `core/src/main/java/com/breno2840/iptv/core/storage/TvPlaybackStore.kt`, compartilhando a persistência dos identificadores da fonte e do canal assistido.
- O armazenamento guarda somente IDs opacos da fonte e da entrada; não duplica URL de transmissão nem credenciais. Os dados completos da playlist continuam no armazenamento criptografado existente.
- A tela Android TV restaura automaticamente o último canal salvo quando as fontes são carregadas e o canal ainda existe na playlist.
- Ao iniciar outro canal, a posição é atualizada. Se a fonte ou entrada não existir mais, o app não tenta reproduzir uma URL antiga.
- Mobile e o mecanismo Media3 compartilhado permanecem preservados; a retomada automática foi aplicada somente à experiência TV.
- Arquivos alterados: `core/src/main/java/com/breno2840/iptv/core/storage/TvPlaybackStore.kt`, `tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt` e este documento.
- Próximos itens ainda pendentes: troca de canal pelo controle remoto durante reprodução, tecla Menu para abrir configurações, fechamento das configurações após 20 segundos sem interação e teste em dispositivo Android TV real.
- **Validação:** aguardando o workflow do commit desta etapa. Não declarar build aprovado antes da conclusão do GitHub Actions.


## Pular canais comprovadamente indisponíveis ao iniciar a Android TV

- Adicionada às configurações da TV a opção **Pular canais offline ao iniciar**, persistida no TvPlaybackStore e desativada por padrão.
- Quando ativada, a retomada tenta primeiro o último canal assistido. Se o servidor responder com HTTP 401, 403, 404 ou 410, o app tenta os canais seguintes da mesma playlist e volta ao início da lista quando necessário, sem repetir canais já tentados.
- O mecanismo não classifica buffering, travamentos, timeouts ou falhas genéricas de conexão como prova de que o canal está offline. Assim, um canal que ainda está transmitindo, mas sofre com instabilidade, não é abandonado automaticamente.
- A tentativa automática termina quando o Media3 alcança o estado READY. Se todos os canais forem considerados indisponíveis, a TV apresenta uma mensagem em vez de ficar alternando indefinidamente.
- A posição do último canal só é atualizada quando o Media3 chega ao estado READY; tentativas que falham não substituem o último canal que funcionou.
- A confirmação de HTTP continua obrigatória para cada transmissão HTTP. A associação pendente agora guarda também o ID da fonte, evitando localizar incorretamente um canal quando playlists diferentes contêm entradas com o mesmo ID.
- Arquivos alterados: core/src/main/java/com/breno2840/iptv/core/storage/TvPlaybackStore.kt, player/src/main/java/com/breno2840/iptv/player/IptvPlayerEngine.kt, tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt e este documento.
- Áreas preservadas: armazenamento criptografado das playlists e credenciais, parser M3U, importação local/remota, política HTTP/HTTPS, APK Mobile e experiência Mobile. A preferência e a automação são exclusivas da Android TV.
- **Validação:** aguardando o GitHub Actions executar os testes do core e compilar os módulos core, player, mobile e tv. A classificação de indisponibilidade ainda precisa ser validada em reprodução real com diferentes respostas de servidor.


## Correção de compilação — callback de indisponibilidade Media3

- Corrigido o erro `Cannot access class androidx.media3.common.PlaybackException` na compilação de `:tv:compileDebugKotlin`.
- A classificação de respostas HTTP que indicam indisponibilidade (401, 403, 404 e 410) agora acontece internamente em `IptvPlayerEngine`. O módulo `player` expõe ao aplicativo somente um callback sem parâmetros (`onPlaybackUnavailable`), sem vazar o tipo interno do Media3 para os módulos consumidores.
- O módulo TV continua responsável pela política de pular canais, mas não precisa importar nem acessar classes Media3 diretamente para decidir quando avançar.
- Arquivos alterados: `player/src/main/java/com/breno2840/iptv/player/IptvPlayerEngine.kt`, `tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt` e este documento.
- A lógica de não pular por buffering, travamentos, timeout ou falhas genéricas permanece preservada. A compilação completa está sendo revalidada pelo GitHub Actions.


## Atalho de configurações e fechamento automático na Android TV

- A tecla **Menu** e a tecla **Settings** do controle remoto agora abrem/fecham o diálogo de configurações da TV.
- Enquanto as configurações estiverem abertas, qualquer tecla pressionada no controle remoto reinicia o contador de inatividade. Após 20 segundos sem comandos, o diálogo é fechado automaticamente e a interface retorna à reprodução/tela anterior.
- O botão de configurações da tela inicial continua disponível e inicia o mesmo temporizador.
- A alteração foi aplicada somente ao módulo TV; a interface Mobile, o armazenamento de fontes e credenciais, a reprodução Media3 e a lógica de retomada/pulo de canais foram preservados.
- Arquivos alterados: `tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt` e este documento.
- **Validação:** a alteração foi enviada à branch `feature/kotlin-native`; executar testes do core e build dos módulos core, player, mobile e tv no GitHub Actions antes de avançar.


## Detecção automática de TV e preferência manual de interface

- Criado `DeviceModeDetector` no módulo compartilhado `core`. A detecção considera os recursos Android `FEATURE_LEANBACK` e `FEATURE_TELEVISION`, além do tipo de UI `UI_MODE_TYPE_TELEVISION`. A combinação evita depender de uma única declaração do fabricante.
- Criado `DeviceModeStore`, persistindo somente a preferência booleana de forçar o Modo Android TV no Preferences DataStore. O padrão é `false`, portanto a detecção automática permanece ativa; desativar a opção retorna ao comportamento automático.
- No APK Mobile, adicionada a tela de Configurações com o controle **Forçar Modo Android TV**. A tela informa se o dispositivo foi reconhecido automaticamente e permite ativar manualmente o modo em TV Boxes genéricas.
- Quando a TV é detectada ou o modo manual é ativado, a interface Mobile aplica espaçamentos maiores, tipografia ampliada e alvos de controle maiores. Em celulares/tablets sem override, mantém a apresentação compacta para toque.
- O APK TV continua com sua Activity e layout próprios, sempre orientados ao controle remoto. A separação dos dois aplicativos e seus identificadores foi preservada.
- Arquivos adicionados: `core/src/main/java/com/breno2840/iptv/core/device/DeviceModeDetector.kt`, `core/src/main/java/com/breno2840/iptv/core/storage/DeviceModeStore.kt`.
- Arquivos alterados: `mobile/src/main/java/com/breno2840/iptv/mobile/MainActivity.kt` e este documento.
- Áreas preservadas: armazenamento criptografado de fontes/URLs, política de HTTP/HTTPS, parser M3U, engine Media3, retomada e salto de canais offline na TV, módulo TV e versão Flutter antiga.
- **Validação:** executar testes unitários do core e compilar os quatro módulos (core, player, mobile e tv) no GitHub Actions. Também será necessário validar a detecção em dispositivos reais, pois alguns fabricantes de TV Box declaram incorretamente os recursos do sistema.


## Reprodução em tela cheia e navegação por controle remoto

- A reprodução da Android TV agora ocupa a janela inteira, sem o diálogo pequeno anterior e sem controles de reprodução sobrepostos permanentemente.
- A identificação do canal aparece de forma discreta no canto superior e desaparece automaticamente após alguns segundos. Não foram adicionados logos, banners ou informações de programação que a playlist não forneça.
- Durante a reprodução, as setas para cima/baixo e as teclas Channel Up/Channel Down avançam ou retornam um canal dentro da mesma playlist, com navegação circular no início/fim da lista.
- A tecla Voltar fecha a reprodução e pausa o player. Menu/Settings abre as configurações da TV sem encerrar o canal.
- A superfície de vídeo continua compartilhada pelo módulo player/Media3; esta mudança de interface foi aplicada ao APK TV. O APK Mobile, a criptografia das fontes, a política HTTP/HTTPS, a retomada do último canal e a regra de não pular canais por buffering/timeouts foram preservados.
- Arquivos alterados: tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt e este documento.
- **Validação:** aguardando o GitHub Actions executar testes do core e compilar os módulos core, player, mobile e tv. A navegação e a apresentação em tela cheia também precisam de teste em uma Android TV/TV Box com controle remoto físico.


## Navegação dedicada entre fontes e canais na Android TV

- A biblioteca da TV agora apresenta primeiro as fontes M3U, com nome, quantidade de canais e tipo de origem. A seleção de uma fonte abre uma tela/lista dedicada aos canais, em vez de renderizar todos os canais dentro do cartão da fonte.
- Os canais são apresentados em uma única LazyColumn, com itens focáveis e botões amplos para seleção pelo controle remoto. Isso evita a composição de uma lista inteira dentro de cada cartão de fonte e melhora a navegação em playlists extensas.
- Adicionado retorno explícito à lista de fontes e suporte à tecla Voltar para sair da lista de canais antes de sair da tela principal. Remoção de fontes continua disponível na lista de fontes.
- Arquivos alterados: tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt e este documento.
- Áreas preservadas: APK Mobile, engine Media3, armazenamento criptografado, parser/importação M3U, política HTTP/HTTPS, retomada do último canal, salto apenas de canais comprovadamente indisponíveis e controles da reprodução em tela cheia.
- **Validação:** alteração enviada à branch feature/kotlin-native; aguardando GitHub Actions para confirmar testes e compilação dos módulos core, player, mobile e tv.


## Primeira reorganização da experiência mobile

- Removida do APK Mobile a opção **Forçar Modo Android TV**. O aplicativo de celular não deve expor um controle que apenas amplia espaçamentos e tipografia; a experiência dedicada para controle remoto permanece no APK Android TV separado.
- A tela inicial mobile agora é focada na biblioteca de fontes: importação de arquivo M3U, adição por URL, quantidade de fontes, identificação da origem e remoção.
- Cada fonte abre uma tela própria de canais. A lista é apresentada em uma LazyColumn, com busca por nome, grupo quando disponível e seleção por toque para iniciar a reprodução.
- Adicionado retorno pela interface e pelo botão Voltar do Android para sair da lista de canais e retornar à biblioteca.
- A política de HTTP/HTTPS, avisos de consentimento, persistência criptografada, parser, engine Media3 e APK Android TV não foram alterados.
- Arquivo alterado: `mobile/src/main/java/com/breno2840/iptv/mobile/MainActivity.kt` e este documento.
- Esta é a primeira etapa da revisão visual mobile; configurações completas, tela Sobre/licenças e refinamento visual adicional permanecem para etapas posteriores.
- **Validação:** aguardando GitHub Actions para executar os testes do core e compilar os módulos core, player, mobile e tv.


### Identidade visual e cores adaptáveis no Mobile

- O APK Mobile agora utiliza as cores dinâmicas do sistema em dispositivos Android 12 ou superior, respeitando a paleta escolhida pelo usuário no Android.
- Em versões anteriores, aplica uma paleta própria discreta em tons naturais, com variações para tema claro e escuro.
- O tema foi aplicado à biblioteca e à navegação de canais sem alterar a camada de reprodução ou a interface dedicada da TV.


## Introdução de primeira execução no Mobile

- Adicionada uma apresentação inicial em três etapas, com identidade visual própria, ilustração vetorial nativa, indicador de progresso e ações fixas na parte inferior: **Avançar**, **Voltar**, **Pular** e **Começar**.
- A introdução explica o propósito do aplicativo, como adicionar playlists M3U locais ou remotas e como localizar/reproduzir canais. Também deixa explícito que o aplicativo não fornece canais; o usuário adiciona suas próprias fontes.
- A conclusão é salva localmente e a apresentação não reaparece nas próximas aberturas. O usuário pode pular a introdução a qualquer momento; o botão Voltar do Android navega entre as etapas.
- A implementação usa componentes nativos do Jetpack Compose e uma ilustração desenhada em Canvas, sem imagens externas ou bibliotecas adicionais.
- Arquivos alterados: `mobile/src/main/java/com/breno2840/iptv/mobile/MainActivity.kt` e este documento.
- Áreas preservadas: APK Android TV (trabalho pausado), parser/importação M3U, armazenamento criptografado das fontes, política HTTP/HTTPS, engine Media3 e reprodução.
- **Validação:** aguardando GitHub Actions para confirmar a compilação dos módulos Android.


### Correção de compilação após a introdução mobile

- Corrigido o smart cast de `PlaylistEntry.group` na lista de canais. A propriedade agora é validada e capturada em uma variável local antes de ser apresentada.
- Nenhuma alteração na navegação, na introdução inicial, no parser, na política HTTP/HTTPS ou na reprodução.
- **Validação:** nova execução do GitHub Actions após a correção.


## Revisão visual da experiência mobile após teste no dispositivo

- Corrigida a composição da tela inicial de boas-vindas para respeitar as áreas seguras do Android (safeDrawingPadding), mantendo os controles de navegação afastados da barra inferior do sistema e evitando que o botão principal fique encoberto.
- Melhorada a hierarquia da introdução: conteúdo centralizado, ilustração ampliada e textos alinhados ao centro.
- A biblioteca passou a usar cartões com maior respiro, cantos arredondados e identificação visual da origem da playlist, com acesso mais claro à lista de canais.
- A lista de canais recebeu itens em formato de linha, com marcador visual, nome em destaque, grupo secundário e indicação de ação, em vez de cartões de texto simples.
- Arquivos alterados: mobile/src/main/java/com/breno2840/iptv/mobile/MainActivity.kt e este documento.
- Áreas preservadas: APK Android TV (permanece pausado), parser M3U, importação local/remota, armazenamento criptografado, política HTTP/HTTPS e reprodução Media3.
- **Validação:** aguardando GitHub Actions. A apresentação deve ser conferida novamente em aparelho físico, especialmente em navegação por gestos e navegação de três botões.


## Biblioteca mobile e filtros de canais

- A tela principal mobile recebeu cabeçalho com identidade do aplicativo e opções de importação apresentadas como cartões de ação distintos: arquivo M3U local e endereço remoto. A aparência deixa de depender de dois botões genéricos lado a lado.
- O estado vazio da biblioteca foi redesenhado com composição centralizada, ícone vetorial, texto de orientação e superfície com cantos ampliados.
- A tela de canais agora identifica os grupos disponíveis e permite filtrar por categoria com chips horizontais, mantendo a busca por nome combinada ao filtro selecionado. A opção Todos remove o filtro de grupo.
- As alterações atuam apenas na interface mobile; importação, persistência, parser, consentimento HTTP/HTTPS e engine Media3 permanecem sem mudanças. A interface da Android TV continua pausada.
- Arquivos alterados: mobile/src/main/java/com/breno2840/iptv/mobile/MainActivity.kt e este documento.
- **Validação:** aguardando GitHub Actions para compilar todos os módulos e executar os testes do core.


### Refinamento da navegação e contagem na lista de canais mobile

- O cabeçalho da fonte agora apresenta retorno à biblioteca e quantidade total de canais em uma identificação compacta.
- A seção da lista informa quantos canais correspondem à busca e ao grupo selecionado, mantendo a contagem atualizada durante a filtragem.
- Nenhuma mudança na reprodução, nos dados das playlists ou na experiência da Android TV.
- **Validação:** aguardando compilação e testes automatizados no GitHub Actions.

 
## Modo acessível na Android TV

- Adicionada às configurações da TV a preferência **Modo acessível**, desativada por padrão e persistida no `TvPlaybackStore`, sem interferir na preferência de retomada do último canal.
- Quando ativado, aumenta a altura dos principais botões da biblioteca e dos canais, amplia a tipografia dos nomes dos canais e adiciona mais espaçamento aos cartões de fontes. A navegação continua usando os mesmos comandos do controle remoto.
- O modo normal permanece como padrão. A retomada do último canal, a reprodução, a troca por setas/Channel Up/Down, a política de consentimento HTTP e a opção independente de pular canais offline permanecem preservadas.
- Alterações: `core/src/main/java/com/breno2840/iptv/core/storage/TvPlaybackStore.kt`, `tv/src/main/java/com/breno2840/iptv/tv/MainActivity.kt` e este documento.
- **Validação:** aguardando testes e compilação no GitHub Actions; testar também a navegação com controle remoto físico.
