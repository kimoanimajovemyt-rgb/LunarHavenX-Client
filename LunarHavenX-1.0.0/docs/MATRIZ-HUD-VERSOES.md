# LunarHavenX — matriz universal de HUD por versão

## Objetivo

Manter uma experiência consistente de HUD PvP nas versões modernas e antigas do Minecraft Java. O núcleo de dados, configurações, IDs dos módulos e formatos de perfil são independentes da versão. Cada versão possui um adaptador de entrada/renderização próprio.

A matriz abaixo é um plano de implementação e validação, não uma declaração de que todas as versões já funcionam.

## Catálogo de funcionalidades

### HUD e desempenho
- FPS atual e mínimo/máximo em janela configurável.
- Ping e estado da conexão, quando disponíveis.
- CPS esquerdo/direito medidos localmente.
- Keystrokes: WASD, espaço, shift, sprint e botões do mouse.
- Coordenadas XYZ, direção e biome quando a API da versão fornecer esses dados.
- Relógio e duração da sessão.

### Estado do jogador
- Vida, armadura equipada e durabilidade.
- Itens selecionados e durabilidade do item na mão.
- Efeitos ativos e duração restante.
- Fome e saturação, quando aplicável.
- Indicadores visuais de dano/combate apenas com dados que o cliente recebe legitimamente.

### Personalização
- Mover cada widget separadamente.
- Escala, opacidade, cor, fonte, alinhamento, espaçamento e visibilidade.
- Layouts e perfis nomeados; importar/exportar configurações locais.
- Atalhos configuráveis e opção de ocultar HUD por mundo/servidor.
- Pré-visualização e botão para restaurar padrão.
- Suporte a resoluções e proporções diferentes.

### Recursos visuais complementares
- Mira personalizável e zoom de câmera opcional.
- Indicadores de armadura/inventário e efeitos.
- Presets gráficos e opções visuais permitidas pela versão.
- Não incluir automação de combate, vantagem informacional indevida ou bypass de anti-cheat.

## Matriz de versões

| Versão-alvo | Geração | Estado |
|---|---|---|
| 1.21.1 | Moderna | Adaptador de referência compila no Actions; teste dentro do jogo pendente |
| 1.20.4 | Moderna | Adaptador planejado |
| 1.16.5 | Intermediária | Adaptador planejado |
| 1.12.2 | Legada | Adaptador planejado |
| 1.8.9 | PvP clássico | Runtime/renderer/editor em implementação; compilação e teste no JAR oficial pendentes |

Outras versões release podem ser adicionadas depois de validar o pipeline de runtime e as APIs correspondentes. Snapshots, betas e alphas não herdam automaticamente compatibilidade.

## Arquitetura de compatibilidade

1. **LHX Client Core:** modelo de widgets, métricas, eventos, perfis e configurações sem dependência de Minecraft.
2. **Version Adapter:** contrato `MinecraftVersionAdapter`, contexto `VersionAdapterContext` e descritores de capacidades convertem dados específicos da versão para os modelos do núcleo.
3. **VersionAdapterRegistry:** registra descritores por versão e rejeita versões/IDs duplicados.
4. **HUD Renderer:** desenha widgets usando a API gráfica da versão, sem lógica de jogo embutida no renderer.
5. **Input Adapter:** teclado/mouse e, quando viável, controle/toque.
6. **Profile Store:** configurações versionadas e migração de versões antigas de perfil.

A especificação detalhada está em [ARQUITETURA-ADAPTADORES-VERSOES.md](ARQUITETURA-ADAPTADORES-VERSOES.md).

Não se deve compilar um único adaptador contra APIs incompatíveis de várias gerações. Cada linha terá seu próprio módulo de integração e pipeline de build, compartilhando somente o núcleo neutro.

## Critérios para marcar uma versão como suportada

- Compila com toolchain e dependências daquela geração.
- Inicializa em instalação limpa pelo runtime do LunarHavenX.
- Exibe todos os widgets marcados como disponíveis para a versão.
- Posição individual e preferências persistem após reiniciar.
- Testes de resolução, escala GUI, mundo single-player e servidor multiplayer.
- Sem mod separado instalado pelo usuário na distribuição final.
- Teste de desempenho e estabilidade.
- Compatibilidade documentada por versão; recursos indisponíveis ficam identificados, não simulados.

## Observação sobre referências

Lunar Client, Badlion Client e CMPACK são referências de categorias de recursos e experiência PvP. O LunarHavenX terá código, nomes, interface, arte e implementação próprios. Não copiar código, assets, marcas ou interfaces proprietárias.

## Estado real do desenvolvimento

- Núcleo compartilhado possui métricas, registro de módulos, configurações persistentes e contratos neutros de adaptadores por versão.
- Integração de referência 1.21.1 contém coleta inicial de FPS, ping, CPS e teclas; o workflow Fabric reportou compilação bem-sucedida no commit `4751347`.
- 1.8.9: renderer conectado ao layout, widgets de identificação/FPS/CPS, editor arrastável via Ctrl direito, escala e opacidade por atalhos, persistência automática; build e validação em jogo pendentes.
- 1.8.9, 1.12.2, 1.16.5 e 1.20.4 ainda não possuem adaptadores verificados neste projeto.
- O protótipo Fabric é ferramenta de desenvolvimento; a distribuição final deve integrar a camada LHX ao runtime próprio, sem exigir mod separado.

Atualizar este documento somente quando commits, builds e testes confirmarem progresso real.
