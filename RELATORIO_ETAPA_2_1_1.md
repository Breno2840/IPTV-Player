# IPTV Player — Etapa 2.1.1

## Escopo
Refinamento exclusivo da interface Android Mobile, diretamente na branch `main`. Nenhuma alteração em `tv`, `player`, `PlaybackEngine`, parser, banco de dados ou importador.

## Correções implementadas
- Botão grande "Expandir" removido da faixa inferior e substituído por controle discreto dentro do vídeo.
- Controles compactos e fullscreen desaparecem após três segundos; toque no contêiner os exibe novamente.
- Fullscreen usa a mesma instância de `PlayerView` e `PlaybackEngine`; a view é movida entre contêineres sem chamar `tune`.
- Flags de modo imersivo reaplicadas quando a janela recebe foco; orientação anterior e flags de UI restauradas na saída.
- Vídeo compacto com cálculo 16:9 e atualização em mudança de configuração.
- Cabeçalho, campo de busca, chips e linhas da lista reduzidos.
- Nomes dos canais em até duas linhas e margens mais compactas.
- Layout segue o comportamento de ajuste padrão da janela para barras de sistema; validação visual de insets ainda pendente.

## Validação
- O workflow do GitHub Actions compila `gradle :core:testDebugUnitTest :mobile:assembleDebug :tv:assembleDebug --stacktrace`.
- **Não há testes instrumentados de rotação/fullscreen**, nem teste em hardware ou screenshots reais realizados nesta execução.
- O resultado de build, APK e tamanho devem ser verificados na execução vinculada ao commit final da main; não reutilizar APK anterior.
- A etapa só pode ser considerada concluída após build do commit atualizado e validação do fullscreen em dispositivo.

## Limitações conhecidas
- A movimentação de `PlayerView` entre contêineres preserva o ExoPlayer, mas pode exigir reanexação de superfície no dispositivo; não é possível confirmar ausência de interrupção audiovisual sem hardware.
- As flags legadas de modo imersivo são usadas para manter suporte API 24; comportamentos de barras e recortes em versões modernas ainda exigem teste.
- Os controles são Views Kotlin, não componentes XML Material 3 completos.
