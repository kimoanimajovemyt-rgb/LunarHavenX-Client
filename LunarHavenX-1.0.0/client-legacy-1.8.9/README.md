# LunarHavenX — runtime legado 1.8.9

Este módulo é o adaptador Java 8 do LunarHavenX para Minecraft 1.8.9. Ele é empacotado pelo launcher e usa LaunchWrapper/ASM como mecanismo interno de inicialização e transformação; o jogador não precisa instalar Forge separadamente.

## Componentes

- `LunarHavenXTweaker`: registra o transformer próprio no LaunchWrapper.
- `LegacyBootstrapTransformer`: injeta o bootstrap no `Main.main`, a renderização no fim de `GuiIngame.renderGameOverlay(float)`, a contagem de CPS e a proteção que consome os cliques do mundo enquanto o editor está aberto.
- `LegacyHudRenderer`: HUD local com widgets independentes de identificação, FPS e CPS; alternância por Right Shift; editor arrastável por Ctrl direito; escala por [ e ]; opacidade por , e .; gravação automática das posições e preferências. Usa reflexão sobre APIs obfuscadas e LWJGL 2.
- `LegacyHudLayout` e `LegacyHudLayoutStore`: modelo Java 8 para posições individuais de widgets, escala, opacidade e estado do HUD, com gravação atômica em `~/.lunarhavenx/minecraft-1.8.9/config/lunarhavenx/hud-1.8.9.properties`.
- `LegacyClientBootstrap`: inicialização idempotente e encaminhamento dos eventos reais de clique.
- `LegacyPvpSnapshot`, `LegacyBridgeCodec` e `LegacyBridgeChannel`: contrato de métricas e framing local Java 8 para futura comunicação com o launcher.

## Estado técnico

- [x] Módulo isolado com bytecode Java 8.
- [x] Entrada própria pelo LaunchWrapper, sem Forge instalado pelo jogador.
- [x] Hook de inicialização no ponto de entrada vanilla.
- [x] Hook de renderização no overlay do Minecraft 1.8.9.
- [x] Hooks de clique esquerdo/direito para cálculo local de CPS.
- [x] Cliques do mundo bloqueados durante a edição do HUD, com frames de bytecode explícitos no guard.
- [x] HUD inicial com widgets de identificação, FPS e CPS; Right Shift alterna a exibição.
- [x] Controlador de arrasto independente, com seleção por clique e limites da tela.
- [x] Renderer conectado ao layout persistente; Ctrl direito abre/fecha editor.
- [x] Atalhos do editor para escala ([ / ]) e opacidade (, / .), com salvamento automático.
- [x] Testes ASM verificam bootstrap, renderização, captura de CPS e proteção de cliques durante a edição.
- [ ] Validar os nomes/descritores contra o JAR oficial obtido pelo launcher em execução limpa.
- [ ] Executar o cliente em jogo real e verificar renderização em diferentes resoluções.
- [x] Criar modelo de layout Java 8 com posições independentes, escala, opacidade e estado do HUD.
- [x] Criar persistência atômica das preferências do HUD legado.
- [ ] Validar arrasto, escala, opacidade e persistência em jogo real, incluindo diferentes escalas GUI e resoluções.
- [ ] Confirmar os campos/métodos obfuscados de display, ScaledResolution e FontRenderer com o JAR oficial 1.8.9.
- [ ] Adicionar coordenadas, ping, keystrokes e demais widgets quando suas fontes de dados estiverem conectadas.
- [ ] Integrar o canal de métricas ao processo launcher/runtime.
- [ ] Testar single-player, multiplayer e encerramento/reabertura.

**Importante:** os testes atuais usam classes de bytecode artificiais e validam a forma das injeções/controlador de arrasto. Eles não substituem um teste com o JAR oficial 1.8.9. A compilação do renderer precisa passar no CI e a integração gráfica ainda precisa de validação dentro do jogo; portanto, o adaptador ainda não deve ser anunciado como versão jogável/suportada.

## Segurança e fair play

A captura de CPS apenas observa os métodos de clique chamados pelo próprio jogo. O módulo não gera cliques, não altera alcance, hitboxes, knockback ou mira e não inclui macros, autoclicker, radar oculto ou bypass de anticheat.
