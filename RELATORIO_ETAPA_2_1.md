# IPTV Player — Etapa 2.1 (Mobile)

## Escopo e preservação
Desenvolvimento diretamente em `main`. Não houve alteração em `tv`, `player`, `PlaybackEngine` ou parser M3U. MinSdk 24 preservado.

## Verificação do código inicial
- Media3, URL/SAF, SQLite, RecyclerView/DiffUtil, busca, categorias, favoritos e remoção de playlists estavam presentes.
- A tela Mobile ainda tinha componentes simples e não carregava logos.
- A atualização de playlists não existia.

## Alterações publicadas
- Glide 4.16.0 para logos `tvg-logo`, com cache padrão em memória/disco, placeholders e limpeza ao reciclar ViewHolder.
- Atualização de M3U URL/local mantendo ID da playlist e substituição transacional de canais somente após download e parsing válidos.
- Remoção de opção Xtream não implementada da interface Mobile.
- Botão de fechar fullscreen com ocultação após 3 segundos e reexibição ao tocar.
- Cor violeta dinâmica no Android 12+ com fallback roxo nos demais sistemas.
- Estado inicial sem playlists e limpeza da lista.

## Limitações / testes
- A tela ainda usa Views criadas em Kotlin; não foi migrada integralmente para componentes Material 3/XML.
- Não foi validado visualmente em emulador nem em hardware real.
- Fullscreen e rotação precisam de validação em hardware.
- Cores dinâmicas usam a cor do sistema apenas no destaque; não há chave de ativação/desativação.
- Atualização de playlists preserva ID e dados anteriores em falha, mas a importação inicial ainda exige melhorias de UX para indicar progresso.
- Não foram adicionados testes instrumentados de fullscreen/SQLite.
- APK e resultados de compilação devem ser consultados no GitHub Actions para o commit mais recente; não reutilizar artefatos anteriores.

## Build
Workflow `.github/workflows/android.yml` executa `gradle :core:testDebugUnitTest :mobile:assembleDebug :tv:assembleDebug --stacktrace` com Gradle 8.9, JDK 17 e SDK 35.
