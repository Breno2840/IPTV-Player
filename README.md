# IPTV Player — Etapa 1 (fundação)

Aplicativo IPTV Android em Kotlin nativo, com módulos `core`, `player`, `mobile` e `tv`. Android 7.0+ (API 24). A branch `main` contém a implementação inicial, ainda não validada por build Android.

## Como compilar

Requisitos: JDK 17, Android SDK 35, Gradle 8.9 e conexão com Google Maven/Maven Central.

```bash
gradle :core:testDebugUnitTest :mobile:assembleDebug :tv:assembleDebug
```

O workflow `.github/workflows/android.yml` executa o mesmo comando e publica os APKs debug como artefatos **se a compilação passar**.

## Implementado no código

- Parser M3U, importação por URL e SAF, persistência SQLite e DataStore.
- Motor Media3 ExoPlayer compartilhado.
- TV: primeira configuração, restauração do canal, D-pad, faixa de informações, relógio, painel lateral e configurações ocultas por OK de 10 segundos.
- Mobile: lista com busca, importação e player simples.
- Testes unitários iniciais do parser.

## Limitações e pendências

**Não há confirmação de compilação ou testes em hardware.** Xtream Codes ainda é um placeholder identificado; gerenciamento completo de playlists, favoritos, EPG, seleção numérica, métricas, testes de temporizadores, tratamento robusto de erros e otimização para TV boxes de 1 GB continuam pendentes. A UI Mobile ainda não implementa o conjunto completo de Material You e recursos planejados.

O código publicado é uma **base inicial**, não a Etapa 1 concluída. Nenhuma lista comercial ou credencial está embutida.
