# IPTV Player

Projeto Android nativo em Kotlin, iniciado em uma estrutura limpa.

## Módulos

- **core** — domínio e funcionalidades compartilhadas.
- **player** — reprodução de mídia com AndroidX Media3.
- **mobile** — aplicativo para celulares, com Jetpack Compose e Material 3.
- **tv** — aplicativo Android TV independente, com navegação por controle remoto.

## Requisitos

- Android Studio compatível com Android Gradle Plugin 8.9.1
- JDK 17
- Android SDK 35
- Android 7.0 (API 24) ou superior

## Compilação

Com Gradle 8.11.1 instalado:

```bash
gradle :core:assembleDebug :player:assembleDebug :mobile:assembleDebug :tv:assembleDebug
```

Esta é somente a fundação limpa. Recursos IPTV, interface final, temas, biblioteca, EPG, favoritos e fluxos de reprodução serão implementados em etapas posteriores.
