# Etapa 2 — Reconstrução visual

## Baseline preservado

Branch criada de `main` no commit `734805c079be8e5d77eaa4d9231ab3d47539b724`.

- `:core`: parser M3U, importador URL/SAF, SQLite e DataStore.
- `:player`: Media3 ExoPlayer e PlayerView, implementação compartilhada.
- `:mobile`: Activity com player e ListView básica.
- `:tv`: Activity com player, D-pad, painéis e temporizadores.
- `minSdk=24` em ambos os APKs.

## Lacunas verificadas no código inicial

- Xtream Codes aparece na TV apenas como mensagem `ainda não implementado`; não há cliente Xtream em `:core`.
- Não há mecanismo de reconexão explícito no PlaybackEngine.
- Não há favoritos nem remoção/atualização de playlists no armazenamento.
- O código anterior não fornece evidência de build/testes de hardware neste ambiente.

## Status

Reconstrução em andamento. Não realizar merge automático. Testes e APKs devem ser registrados somente após execução comprovada.

## Alterações publicadas nesta branch

- Mobile: interface escura com destaque roxo, vídeo 16:9, cabeçalho, busca, chips de grupos reais, RecyclerView com DiffUtil e indicação de canal em reprodução.
- Mobile: gerenciamento inicial de playlists em diálogo, importação URL/SAF e seleção de playlist ativa.
- Mobile: modo fullscreen reaproveitando o mesmo PlayerView/PlaybackEngine, com configChanges de orientação.
- TV: painel lateral com aparência escura e indicação do canal atual; proteção adicional dos temporizadores durante diálogos.
- Nenhuma alteração feita no PlaybackEngine ou no Media3.

## Pendências conhecidas e verificações

- Favoritos: chip existe, mas o armazenamento e a alternância de favoritos **não estão implementados**; não considerar concluído.
- Logos e cache: ainda não implementados.
- Xtream Codes: não implementado no código publicado.
- Atualização/remoção de playlists: não implementadas.
- Cores dinâmicas Android 12+: ainda não implementadas.
- Mobile: controles fullscreen com ocultação automática e tratamento completo de rotação ainda precisam de revisão.
- TV: configuração dos tempos de ocultação e UI final ainda pendentes.
- Nenhum teste em hardware executado nesta etapa; builds da branch ainda precisam ser comprovados.
- Sem APKs da Etapa 2 validados e sem screenshots reais.

## Integração na main e continuidade

- A diferença visual persistia porque os builds anteriores usavam a branch main sem os commits da UI.
- A branch feature/material-you-ui foi integrada à main por PR #1, merge commit 383d997174e4dac56c0c4545b78968416577c3d4.
- A branch anterior foi mantida.
- Commit dc6ed749: migração SQLite v2 para favoritos e remoção de playlists.
- Commit 51c02115: favoritos e exclusão confirmada na interface Mobile.
- Compilação desses commits: aguardando resultado do GitHub Actions ao redigir esta atualização.
- **Não considerar a Etapa 2 concluída:** faltam logos/cache, Xtream, atualização de playlists, cores dinâmicas e validação em dispositivos.
