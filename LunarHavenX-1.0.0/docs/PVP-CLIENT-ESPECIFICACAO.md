# LunarHavenX Client — especificação do cliente PvP

## Objetivo

O LunarHavenX é um cliente Minecraft Java independente com foco em PvP. A experiência desejada combina ideias gerais de qualidade de vida e personalização vistas em Lunar Client, Badlion Client e CMPACK, mas com implementação, código, arte, nome e interface próprios.

**Sem mods separados:** o usuário instala e abre o LunarHavenX Client. Os recursos LHX são carregados pela própria camada de cliente, integrada ao runtime e à versão do Minecraft. Fabric e Forge não são requisitos para os recursos nativos do LunarHavenX; podem continuar como opções externas de compatibilidade quando suportadas.

Isto não significa que o jogo inteiro será reescrito. Os arquivos oficiais do Minecraft são obtidos pelos serviços oficiais para a instalação do usuário, e o LunarHavenX acrescenta sua camada própria sem redistribuir arquivos proprietários do jogo.

## Módulos PvP planejados

A matriz de widgets, versões-alvo e critérios de suporte está detalhada em [MATRIZ-HUD-VERSOES.md](MATRIZ-HUD-VERSOES.md). O mesmo núcleo de configurações deve servir às versões modernas e antigas; cada geração terá seu adaptador independente.

### Prioridade P0 — HUD essencial

- FPS atual e limite configurado.
- Ping da conexão, quando fornecido pelo servidor.
- CPS esquerdo/direito medidos localmente.
- Keystrokes para teclado e mouse, com estado visual de WASD, espaço, shift, sprint e botões do mouse.
- Widgets independentes para FPS, Ping, CPS, teclas, coordenadas, vida, armadura, durabilidade, efeitos e sessão.
- Posição individual de cada widget, layouts nomeados, importação/exportação e restauração do padrão.
- Coordenadas e direção, com opção de ocultar por servidor.
- Editor de HUD: mover, escala, alinhamento, transparência, cores e visibilidade.
- Perfis de HUD salvos localmente e associados à versão/servidor.

### Prioridade P1 — combate e informações

- Armadura equipada e durabilidade.
- Itens e durabilidade relevantes.
- Efeitos ativos e tempo restante.
- Indicadores de vida e informações de sessão.
- Mira personalizável e opções visuais de hit feedback, apenas quando compatíveis com as regras do servidor.
- Zoom de câmera configurável, com tecla atribuível.

### Prioridade P2 — experiência e personalização

- Perfis gráficos para desempenho, equilíbrio e qualidade.
- Opções de partículas, animações e efeitos visuais permitidas pelo jogo.
- Menu de configurações rápido dentro do cliente.
- Temas e layouts originais LunarHavenX.
- Cosméticos próprios, com sincronização somente quando o servidor ou serviço reconhecer o formato.
- Atualizador e gerenciador de módulos nativos do próprio cliente.

## Arquitetura

1. **LHX Launcher:** contas, seleção de versão, instâncias, downloads, atualização e configurações.
2. **LHX Runtime:** seleção do Java exigido pela versão e inicialização do Minecraft.
3. **LHX Client Core:** ciclo de vida do cliente, eventos internos, configuração, módulos e APIs estáveis.
4. **Version Adapters:** camada de compatibilidade para diferenças internas entre versões Minecraft.
5. **PvP HUD:** renderização de overlays e editor de layout.
6. **Input Service:** leitura de teclado, mouse, toque e controle, conforme plataforma.
7. **Cosmetics & Identity:** recursos visuais e identificação própria, sem prometer que servidores de terceiros os reconheçam sem integração.

A implementação precisa evitar depender de um JAR de mod instalado pelo usuário. O código LHX deve fazer parte do pacote/instalação do próprio cliente e ser carregado pelo runtime. Como o código do Minecraft é proprietário, a integração deve respeitar os termos aplicáveis e não redistribuir seus arquivos.

## Estratégia de versões

O catálogo de versões é independente da matriz de módulos PvP. Uma versão só recebe o selo **PvP suportado** após o adaptador correspondente compilar e os testes de jogo serem concluídos.

Ordem sugerida para validação:
1. Minecraft 1.8.9 — prioridade para PvP clássico.
2. Minecraft 1.20.4 — versão moderna de referência.
3. Minecraft 1.21.x — linha atual, com adaptador e testes próprios.
4. Minecraft 1.16.5 e 1.12.2 — ampliar compatibilidade após estabilizar a arquitetura.

Cada geração terá seu próprio módulo de integração/build; o núcleo e os perfis permanecem compartilhados. Consulte a matriz para o estado real de cada versão.

Snapshots podem aparecer no catálogo, mas não devem ser marcados como suportados até receberem validação específica. Betas e alphas antigas exigem fluxo legado separado.

## Compatibilidade por plataforma

- **Windows:** plataforma principal para desenvolver e validar o cliente PvP completo.
- **Android:** requer runtime Java, renderizador, entrada touch/controle e otimizações próprias; catálogo e UI não comprovam gameplay funcional.
- **iOS e consoles:** não prometer execução do cliente Java até que exista caminho técnico e autorização oficial viável.

## Protótipo de integração HUD — Minecraft Java 1.21.1

A primeira integração visual de referência foi iniciada no módulo `client-fabric-1.21.1`:
- leitura local de FPS e ping;
- CPS esquerdo/direito por transição de clique;
- leitura das teclas de movimento;
- HUD com coordenadas, vida e armadura;
- atalhos para alternar HUD e abrir o painel de configuração;
- ajuste e persistência de escala/opacidade;
- núcleo compartilhado compilado junto ao adaptador.

Atalhos do protótipo:
- **Shift direito:** mostrar/ocultar HUD.
- **Ctrl direito:** abrir configurações do HUD.

**Transparência técnica:** esse módulo Fabric é um ambiente de integração e validação para Minecraft 1.21.1. Ele ainda não é a distribuição standalone prometida. O objetivo final continua sendo incorporar a camada LHX ao runtime próprio para que o jogador instale o LunarHavenX como um cliente completo, sem precisar instalar um mod separado. A compilação e os testes desta alteração estão sendo verificados no GitHub Actions; só serão considerados aprovados após o resultado final dos jobs.

## Política de jogo justo

A política normativa completa e os critérios de revisão estão em [docs/PVP-FAIR-PLAY.md](../../../docs/PVP-FAIR-PLAY.md). Ela deve prevalecer em caso de divergência e é verificada automaticamente pelo workflow PvP.


O LunarHavenX não deve incluir:
- autoclicker, macros de combate ou automação de ataques;
- aim assist, reach, hitbox manipulation ou knockback manipulation;
- x-ray, radar de jogadores ocultos ou informação que o cliente não deveria receber;
- bypass de anti-cheat, ocultação de identidade para burlar regras ou injeção contra proteções.

A meta é HUD informativo, personalização e desempenho. Configurações específicas de servidor podem desativar módulos e perfis.

## Critérios de aceitação

Para cada versão Minecraft e plataforma:
- instalação vanilla limpa e inicialização pelo LunarHavenX;
- confirmação de que os módulos nativos funcionam sem mod separado;
- HUD configurável e persistente;
- CPS/keystrokes/FPS/ping validados;
- teste em servidor de PvP com regras conhecidas;
- teste de entrada, renderização, estabilidade e consumo;
- confirmação de que o cliente não ativa recursos proibidos pelo servidor;
- documentação clara de versão, sistema e módulos realmente testados.

**Estado atual:** esta especificação define o produto desejado. Não significa que os módulos listados já estejam implementados. A base atual contém launcher, catálogo e protótipos/adaptadores parciais; o LHX Client Core PvP e a integração final ao runtime ainda precisam ser construídos e testados.


## Referência de compatibilidade

A implementação deve usar as categorias de recursos dos clientes de referência como inspiração, mas manter identidade visual, nomes, código e assets próprios. A matriz [MATRIZ-HUD-VERSOES.md](MATRIZ-HUD-VERSOES.md) registra funcionalidades planejadas e o estado real de cada adaptador.
