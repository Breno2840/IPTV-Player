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
