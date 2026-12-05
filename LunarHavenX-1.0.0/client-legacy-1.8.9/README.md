# LunarHavenX — runtime legado 1.8.9

Este módulo é o adaptador Java 8 do LunarHavenX para Minecraft 1.8.9. Ele é empacotado pelo launcher e usa LaunchWrapper/ASM como mecanismo interno de inicialização e transformação; o jogador não precisa instalar Forge separadamente.

## Componentes

- `LunarHavenXTweaker`: registra o transformer próprio no LaunchWrapper.
- `LegacyBootstrapTransformer`: injeta o bootstrap no `Main.main`, a renderização no fim de `GuiIngame.renderGameOverlay(float)` e a contagem nos métodos vanilla de clique.
- `LegacyHudRenderer`: HUD local de FPS e CPS, com alternância por Right Shift. Usa reflexão sobre os nomes obfuscados mapeados para 1.8.9 e não compila contra classes Minecraft.
- `LegacyHudLayout` e `LegacyHudLayoutStore`: modelo Java 8 para posições individuais de widgets, escala, opacidade e estado do HUD, com gravação atômica em `config/lunarhavenx/hud-1.8.9.properties`.
- `LegacyClientBootstrap`: inicialização idempotente e encaminhamento dos eventos reais de clique.
- `LegacyPvpSnapshot`, `LegacyBridgeCodec` e `LegacyBridgeChannel`: contrato de métricas e framing local Java 8 para futura comunicação com o launcher.

## Estado técnico

- [x] Módulo isolado com bytecode Java 8.
- [x] Entrada própria pelo LaunchWrapper, sem Forge instalado pelo jogador.
- [x] Hook de inicialização no ponto de entrada vanilla.
- [x] Hook de renderização no overlay do Minecraft 1.8.9.
- [x] Hooks de clique esquerdo/direito para cálculo local de CPS.
- [x] HUD inicial com FPS e CPS; Right Shift alterna a exibição.
- [x] Testes ASM verificam a injeção dos três pontos de integração.
- [ ] Validar os nomes/descritores contra o JAR oficial obtido pelo launcher em execução limpa.
- [ ] Executar o cliente em jogo real e verificar renderização em diferentes resoluções.
- [x] Criar modelo de layout Java 8 com posições independentes, escala, opacidade e estado do HUD.
- [x] Criar persistência atômica das preferências do HUD legado.
- [ ] Conectar o layout ao renderizador e implementar o editor visual arrastável; coordenadas, ping, teclas e demais widgets ainda pendentes.
- [ ] Integrar o canal de métricas ao processo launcher/runtime.
- [ ] Testar single-player, multiplayer e encerramento/reabertura.

**Importante:** os testes atuais usam classes de bytecode artificiais e validam a forma das injeções. Eles não substituem um teste com o JAR oficial 1.8.9. Por isso, o adaptador ainda não deve ser anunciado como versão jogável/suportada.

## Segurança e fair play

A captura de CPS apenas observa os métodos de clique chamados pelo próprio jogo. O módulo não gera cliques, não altera alcance, hitboxes, knockback ou mira e não inclui macros, autoclicker, radar oculto ou bypass de anticheat.
