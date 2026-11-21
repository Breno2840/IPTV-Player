# IPTV Player — Etapa 2.1.2 (Mobile)

## Baseline
Branch `main` em `a80260d502ceeb8fed659cdd336bdc4cc33af541`. GitHub Actions anterior: sucesso. O usuário confirmou fullscreen funcionando no dispositivo real.

## Alterações
- Tela de configurações nativa, escura, com seções Aparência, Reprodução, Playlists e Sobre; somente informações e ações reais.
- Tela dedicada de gerenciamento de playlists: lista cadastrada, contagem de canais, playlist ativa, adicionar por URL/arquivo, selecionar, atualizar e remover com confirmação.
- Estados textuais para ausência de canais e busca sem resultados.
- Feedback de atualização de playlist e indicação de falha com preservação dos dados anteriores.
- Destaque discreto do canal atual, ripple na seleção e nome atual no overlay compacto.
- Módulos `tv`, `player`, SQLite, importador, parser e fullscreen da Etapa 2.1.1 não foram modificados.

## Validação e limitações
- Build automatizado: `gradle :core:testDebugUnitTest :mobile:assembleDebug :tv:assembleDebug --stacktrace` no GitHub Actions.
- O resultado final deve ser associado ao último commit; não considerar builds anteriores como validação.
- Não houve teste instrumentado ou hardware real nesta etapa.
- As telas são construídas com Views Kotlin e paleta escura; não representam migração completa para componentes XML Material 3.
- A importação de novas playlists continua por diálogo de URL e seletor SAF.
- A contagem de canais é consultada no SQLite por playlist e pode ser otimizada para muitas playlists.
- A página de configurações apresenta preferências visuais atuais, sem opções fictícias.
