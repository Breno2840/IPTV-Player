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

## Situação funcional

| Área | Situação |
|---|---|
| Estrutura multi-módulo | Criada |
| Projeto Kotlin/Compose | Configuração inicial criada |
| Aplicativo mobile | Tela provisória |
| Aplicativo Android TV | Tela provisória |
| Dependências Media3 | Declaradas |
| M3U como primeiro padrão de integração | Prioridade definida; não implementado |
| Arquivo M3U local | Requisito definido; não implementado |
| URL M3U remota | Requisito definido; não implementado |
| Login/senha (Xtream Codes) | Integração posterior; não implementada |
| Detecção automática de Android TV | Requisito definido; não implementado |
| Ativação manual do Modo Android TV nas configurações | Requisito definido; não implementado |
| Reprodução de mídia | Não implementada |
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
- Usar o seletor de documentos/Storage Access Framework para importar arquivos locais, evitando solicitar acesso amplo ao armazenamento sem necessidade.
- Proteger credenciais de acesso e evitar registrá-las em logs.
- Não presumir que toda fonte IPTV oferece os mesmos tipos de conteúdo ou metadados.
- Registrar neste arquivo as mudanças, arquivos relevantes, decisões, áreas preservadas e testes/compilações realizados em cada etapa.
- Não declarar build aprovado sem resultado verificável do Gradle ou do GitHub Actions.

## Próximas etapas planejadas

1. Definir e implementar o modelo de dados compartilhado para fontes IPTV e itens de conteúdo.
2. Implementar parser M3U e importação de arquivo local.
3. Implementar carregamento e atualização de playlist por URL M3U.
4. Após concluir a base M3U, implementar integração de login/senha com API Xtream Codes compatível, com armazenamento seguro das credenciais.
5. Implementar persistência local das fontes e recuperação após reiniciar o app.
6. Implementar detecção automática de TV e preferência manual de Modo Android TV nas configurações.
7. Construir as experiências mobile e TV sobre a mesma camada de domínio.
8. Integrar reprodução com Media3.
9. Adicionar recursos como favoritos, busca, histórico e EPG quando disponível.
10. Finalizar temas, tela Sobre, créditos e licenças.
11. Validar builds e testar em dispositivos reais e Android TV.

## Registro de validação

- A estrutura e os arquivos de configuração foram inspecionados no GitHub.
- O workflow de CI existe, mas **não há confirmação de build bem-sucedido nesta etapa**.
- Nesta atualização, a prioridade foi corrigida: **M3U é o primeiro padrão de integração** (arquivo local e URL); Xtream Codes fica para uma etapa posterior. Nenhum código funcional foi alterado.
