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

## Situação funcional

| Área | Situação |
|---|---|
| Estrutura multi-módulo | Criada |
| Projeto Kotlin/Compose | Configuração inicial criada |
| Aplicativo mobile | Tela provisória |
| Aplicativo Android TV | Tela provisória |
| Dependências Media3 | Declaradas |
| Reprodução de mídia | Não implementada |
| Importação e leitura de M3U | Não implementada |
| Categorias, canais, filmes e séries | Não implementados |
| EPG/guia de programação | Não implementado |
| Favoritos e histórico | Não implementados |
| Temas e personalização | Não implementados |
| Sobre, créditos e licenças | Não implementados |
| Teste real de compilação | Ainda não confirmado |

## Diretrizes de implementação

- Manter a versão Flutter antiga intocada; o trabalho atual é na versão nativa Kotlin.
- Usar Kotlin e Jetpack Compose; evitar Java e telas baseadas em XML.
- Compartilhar regras de negócio entre mobile e TV, mantendo interfaces adaptadas a cada dispositivo.
- Manter o projeto organizado por responsabilidades, sem concentrar tudo nas Activities.
- Usar AndroidX Media3 para reprodução.
- Preservar compatibilidade com Android 7.0 (API 24), salvo decisão técnica justificada.
- Registrar neste arquivo as mudanças, arquivos relevantes, decisões, áreas preservadas e testes/compilações realizados em cada etapa.
- Não declarar build aprovado sem resultado verificável do Gradle ou do GitHub Actions.

## Próximas etapas planejadas

1. Definir e implementar o modelo de dados compartilhado para playlists e itens IPTV.
2. Implementar importação de playlists M3U por seletor de documentos do Android (Storage Access Framework), sem exigir acesso amplo ao armazenamento.
3. Criar parser M3U robusto, com tratamento de linhas inválidas, metadados, grupos e URLs.
4. Implementar persistência local e recuperação das playlists.
5. Construir a experiência mobile e TV sobre a mesma camada de domínio.
6. Integrar reprodução com Media3.
7. Adicionar recursos como favoritos, busca, histórico, EPG e configurações.
8. Finalizar temas, tela Sobre, créditos e licenças.
9. Validar builds e testar em dispositivos reais e Android TV.

## Registro de validação

- A estrutura e os arquivos de configuração foram inspecionados no GitHub.
- O workflow de CI existe, mas **não há confirmação de build bem-sucedido nesta etapa**.
