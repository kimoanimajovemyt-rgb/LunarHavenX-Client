# Implementação paralela — LunarHavenX Android

## Objetivo
Entregar um launcher Android com experiência LunarHavenX própria e, em paralelo, um importador PC → Android. Ambos usam o mesmo catálogo de instalações para que qualquer instância importada apareça imediatamente no seletor de versões.

## Estado atual verificado
- A aplicação Android ainda é derivada do Zalith Launcher 2.8.2 e usa seu runtime Java/LWJGL e motor de controles.
- A personalização local injeta marca na tela principal e um preset touch.
- O Android já injeta um botão de importação `.lhxpack` na tela principal, usando o Storage Access Framework (SAF).
- O importador Kotlin valida manifesto, caminhos relativos, tamanho, SHA-256 e duplicatas; extrai em staging e recusa sobrescritas antes de mesclar os arquivos no diretório de jogo ativo.
- Após a extração, o app chama `VersionsManager.refresh` para atualizar o catálogo de versões.
- O exportador desktop inclui a pasta de dados da instância e o JSON/JAR vanilla selecionado; bibliotecas e runtimes serão baixados/validados pelo Android conforme necessário.
- A implementação Android é um bridge Kotlin independente; ela ainda não consome diretamente o módulo Java `launcher-core`.
- A integração foi enviada para CI, mas só será considerada compilada após o workflow Android terminar com sucesso e os APKs ARMv7/ARM64 serem publicados.

## Trilha A — Launcher Android próprio
1. Criar modelos de domínio para instalação, versão, loader, conta e estado de compatibilidade.
2. Criar repositório único de instalações e preferências.
3. Construir navegação Compose própria: Início, Instalações, Importar, Contas e Configurações.
4. Substituir gradualmente as telas upstream, preservando runtime, renderização, bibliotecas nativas e controles touch.
5. Garantir que a tela de seleção leia o mesmo repositório usado pelo importador.

## Trilha B — Importador PC → Android
1. Exportador desktop e leitor Android para `.lhxpack` implementados; manter testes de compatibilidade do manifesto.
2. Arquivos escolhidos pelo Storage Access Framework (SAF), sem exigir acesso amplo ao armazenamento — implementado.
3. Validação do manifesto, tamanho total, SHA-256, caminhos e metadados antes de extrair — implementada; compatibilidade de loader ainda limitada.
4. Extração em diretório temporário, bloqueio de caminhos inseguros e colisões, sem sobrescrever arquivos — implementado.
5. Exibir relatório de itens importados, ausentes e incompatíveis.
6. Mesclar dados no diretório de jogo ativo e atualizar `VersionsManager` — implementação inicial; catálogo único e importação de múltiplas instâncias continuam pendentes.

## Compatibilidade por origem
- LunarHavenX PC: formato oficial `.lhxpack` e exportador próprio.
- Vanilla/Fabric/Forge/NeoForge: importar apenas componentes e versões compatíveis com o runtime Android.
- Lunar Client, Badlion e CMPack: importar dados de instância, mods e configurações que o usuário possa exportar e que sejam compatíveis. Não copiar binários proprietários, módulos desktop, DRM ou componentes protegidos.
- Não presumir que uma instalação Windows executará no Android. O importador deve sinalizar incompatibilidades e dependências ausentes.

## Contas e segurança
- Contas Microsoft, Ely.by/Yggdrasil e LunarHavenX entram por fluxos de autenticação próprios no Android.
- Nunca incluir senha, token OAuth, cookie, chave privada ou segredo em `.lhxpack`.
- Guardar tokens usando Android Keystore e armazenamento seguro.
- Não transportar sessão autenticada do PC para o telefone.

## Contrato entre as duas trilhas
O importador não grava diretamente em telas nem mantém uma lista paralela. Ele produz um objeto de instalação validado e o entrega ao repositório único. A UI observa esse repositório e atualiza automaticamente o seletor de versões.

## Critérios de conclusão
- Testes unitários do parser e validador, inclusive arquivos malformados e tentativas de path traversal.
- Testes instrumentados para SAF, cancelamento, retomada e persistência.
- Testes da navegação e do seletor com instalações locais e importadas.
- CI separado para ARMv7 e ARM64.
- Teste em aparelhos reais: importar pacote, selecionar instalação, autenticar e iniciar Minecraft.
- Só publicar release depois dos testes; build verde sozinho não prova compatibilidade em dispositivo.

## Ordem de execução
As Trilhas A e B avançam no mesmo ciclo. Primeiro são estabelecidos os modelos e o repositório comum; em seguida, UI e importador podem ser implementados em paralelo contra esse contrato. A integração final conecta o importador ao catálogo exibido na interface.
