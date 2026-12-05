# Arquitetura dos adaptadores de versão — LunarHavenX

## Objetivo

Permitir que uma única base do LunarHavenX ofereça recursos PvP consistentes em diferentes gerações do Minecraft Java, sem compilar um módulo contra APIs incompatíveis de várias versões.

## Camadas

1. **Client Core** — modelos e lógica sem dependência de Minecraft: métricas, configurações, módulos, capacidades e ciclo de vida.
2. **Version Adapter** — implementação específica de uma versão/geração. Traduz eventos e dados do jogo para o núcleo.
3. **Renderer / Input Bridge** — integração gráfica e de entrada específica da versão, isolada do launcher.
4. **LHX Runtime** — resolve a versão oficial instalada, seleciona o adaptador compatível e gerencia inicialização e encerramento.
5. **Launcher** — exibe somente versões e recursos que tenham estado técnico conhecido.

## Bridge Java 8 para 1.8.9

O módulo `client-legacy-1.8.9` foi criado isolado do núcleo moderno e compila com bytecode Java 8. Ele contém:

- `LegacyPvpSnapshot`: modelo imutável das métricas PvP essenciais, sem records, APIs modernas ou dependências externas.
- `LegacyBridgeCodec`: protocolo binário local com assinatura `LHX1`, versão explícita, validação de intervalos e rejeição de pacotes truncados, incompatíveis ou com dados extras.
- `LegacyBridgeChannel`: enquadramento de mensagens por streams stdin/stdout do processo filho, com limite de tamanho e rejeição de cabeçalhos incompletos; não abre portas de rede.
- Testes de ida/volta, assinatura inválida, truncamento e valores fora dos limites.

O runtime agora possui ponto de entrada LaunchWrapper próprio, transformer ASM e hooks direcionados ao bytecode vanilla 1.8.9: inicialização de `Main.main`, renderização após `GuiIngame.renderGameOverlay(float)` e observação dos métodos de clique esquerdo/direito para CPS. O primeiro HUD exibe FPS e CPS e pode ser alternado com Right Shift. As referências de classe/método obfuscadas são versionadas para 1.8.9; os testes ASM verificam a injeção em classes-fixture.

O HUD usa reflexão no FontRenderer para não compilar contra classes Minecraft proprietárias. O bridge por streams continua sem conexão com o processo real. Os testes atuais não carregam o JAR oficial 1.8.9, portanto a compatibilidade binária e a renderização em jogo ainda precisam ser validadas. Nenhuma porta de rede é aberta.

## Contratos adicionados ao Client Core

- `VersionCapability`: enumera capacidades que um adaptador pode declarar.
- `VersionAdapterDescriptor`: identifica adaptador, versão, geração e capacidades.
- `VersionAdapterRegistry`: registra descritores e impede IDs ou versões duplicadas.
- `VersionAdapterContext`: fornece métricas e configurações neutras ao adaptador.
- `MinecraftVersionAdapter`: contrato de ciclo de vida com `initialize`, `tick` e `shutdown`.

O núcleo não importa classes Minecraft, Fabric, Forge, LWJGL ou APIs de renderização. Essas dependências pertencem ao módulo específico da versão.

## Matriz inicial de implementação

| Minecraft | Módulo | Estado técnico |
|---|---|---|
| 1.21.1 | `client-fabric-1.21.1` | Adaptador de referência; compilação do workflow aprovada no commit 4751347; teste em jogo ainda pendente |
| 1.20.4 | a criar | Planejado |
| 1.16.5 | a criar | Planejado |
| 1.12.2 | a criar | Planejado |
| 1.8.9 | `client-legacy-1.8.9` | Runtime LaunchWrapper, hooks ASM de inicialização/renderização/cliques e HUD inicial FPS/CPS implementados; validação com JAR oficial e teste em jogo pendentes |

A aprovação de compilação do adaptador 1.21.1 não significa que o cliente standalone completo esteja pronto. O módulo atual usa Fabric como ambiente de desenvolvimento e validação; não é a distribuição final sem mod separado.

## Regras de implementação

- Cada versão recebe um módulo e dependências próprios.
- Não copiar código-fonte entre gerações sem adaptar e validar APIs.
- Compartilhar somente contratos e lógica neutra no Client Core.
- Adaptadores declaram capacidades reais; recursos ausentes não podem ser simulados.
- O runtime seleciona a versão por correspondência exata e recusa adaptadores incompatíveis.
- Não carregar dois adaptadores para a mesma versão.
- O encerramento deve liberar listeners, recursos gráficos e callbacks registrados.
- Não usar macros, autoclicker, aim assist, reach, x-ray, radar oculto ou bypass de anticheat.

## Ordem de trabalho

1. Manter 1.21.1 como referência e validar widgets/entrada.
2. Concluir a integração de jogo 1.8.9, conectando coleta real e renderização ao bridge Java 8.
3. Adicionar 1.20.4.
4. Adicionar 1.16.5 e 1.12.2.
5. Integrar adaptadores ao runtime próprio e remover a dependência de mod externo na distribuição final.
6. Testar instalação limpa, sessão single-player, servidor multiplayer, persistência, renderização e desempenho para cada versão.

## Critérios para declarar suporte

Uma versão só pode ser marcada como suportada quando:
- o adaptador compila em seu próprio pipeline;
- o runtime próprio o carrega sem exigir que o usuário instale um mod separado;
- os módulos anunciados funcionam no jogo real;
- HUD, editor e configurações sobrevivem a reinicializações;
- há testes em resoluções diferentes e em servidor multiplayer;
- falhas de compatibilidade são reportadas sem travar o launcher.
