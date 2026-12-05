# LunarHavenX Client

**Criado por um brasileiro.** Um projeto independente de cliente Minecraft com foco em PvP, identidade visual própria e desenvolvimento aberto.

Projeto de um cliente Minecraft Java independente, com launcher, runtime e identidade original LunarHavenX para PC e Android. O LunarHavenX não será distribuído como um mod obrigatório.

## Experiência planejada

- Catálogo dinâmico de versões release vanilla da Mojang, de versões antigas às atuais.
- Minecraft vanilla como perfil padrão, sem obrigar o jogador a instalar modpacks, texturas, shaders ou mods de terceiros.
- Identidade LunarHavenX, banner e telas de carregamento temáticas.
- Contas e configurações de launcher conforme os provedores efetivamente configurados.
- Recursos PvP originais do cliente, por adaptadores específicos de versão: HUD, FPS, ping, vida, armadura, coordenadas e futuras opções como CPS/keystrokes.
- Windows como plataforma principal inicial; Android como cliente independente em desenvolvimento; iOS/iPadOS com app complementar primeiro e cliente Java condicionado à viabilidade técnica; consoles somente por integrações oficiais/servidores compatíveis, sem prometer launcher instalável.

## Produto principal: cliente PvP independente

O objetivo central do LunarHavenX é oferecer uma experiência de Minecraft Java focada em PvP, com recursos integrados diretamente no próprio cliente. O jogador não deve precisar instalar Fabric, Forge, OptiFine, LunarHavenX Mod ou qualquer mod separado para usar os recursos nativos do LunarHavenX.

As referências de experiência são Lunar Client, Badlion Client e CMPACK, mas toda implementação, interface, identidade visual, ícones e código do LunarHavenX devem ser originais.

### Recursos planejados do cliente PvP

- HUD modular: FPS, ping, CPS, keystrokes, coordenadas, direção e informações de sessão.
- Combate: indicador de armadura e durabilidade, efeitos ativos, vida e informações de equipamento.
- Personalização: mover, redimensionar, ocultar e configurar módulos; temas e perfis por versão/servidor.
- Qualidade de vida: zoom configurável, contador de FPS, opções gráficas e atalhos próprios, sempre respeitando as regras do servidor.
- Cosméticos próprios: capas, emblemas e elementos visuais LunarHavenX, exibidos conforme o suporte do cliente e do servidor.

### Regras de implementação

- Recursos de HUD e interface devem ser implementados na camada nativa LHX Client, não distribuídos como um pacote de mods separado.
- Não implementar cheats, macros de combate, aim assist, autoclicker, reach, x-ray ou mecanismos para contornar anti-cheat.
- Recursos que alterem a jogabilidade devem ser avaliados separadamente; o padrão é fornecer informação e personalização visual sem vantagem injusta.
- Cada versão do Minecraft precisa de um adaptador próprio e testes. A versão aparecer no catálogo não significa que todos os módulos PvP já funcionem nela.
- Não copiar código, assets, marca ou interface proprietária de Lunar Client, Badlion, CMPACK ou outros clientes.

O plano de módulos, prioridades e critérios de aceitação está em [PVP-CLIENT-ESPECIFICACAO.md](docs/PVP-CLIENT-ESPECIFICACAO.md).

## Estrutura

- `launcher-core/` e `launcher-desktop/`: núcleo e launcher PC próprios.
- `LunarHavenX-Android/`: aplicativo Android nativo e independente; ainda precisa receber o runtime de jogo completo.
- `client-mod/` e `client-fabric-1.21.1/`: protótipos/adaptadores de compatibilidade e pesquisa, não são o produto final nem dependências obrigatórias do cliente.
- `server-auth/` e `server-plugin/`: serviços de conta, skins e integração opcional com servidores.
- `tests/`, `scripts/`, `.github/workflows/` e `docs/`: testes, automação e documentação.

## Arquitetura obrigatória do produto

O produto final é um cliente próprio: launcher + gerenciador de versões/instâncias + runtime Java/LWJGL + camada LHX Core + interface e recursos nativos. Forge/Fabric poderão ser instalados como opções de compatibilidade para modpacks, mas o LunarHavenX básico deve iniciar Minecraft sem exigir Forge, Fabric ou um JAR de mod LunarHavenX. Os protótipos atuais Forge/Fabric não devem ser apresentados como o cliente final.

O launcher deve obter os arquivos oficiais do Minecraft a partir dos serviços oficiais para cada instalação do usuário e aplicar somente componentes originais e legalmente distribuíveis do LunarHavenX. Não incluir nem redistribuir JARs, assets ou bibliotecas proprietárias do Minecraft no instalador do LunarHavenX.

## Compatibilidade — leia antes de publicar

O launcher vanilla pode descobrir versões release pelo manifesto oficial, mas os recursos PvP não são universais: cada versão/loader exige um adaptador e testes próprios. O módulo Fabric atual é específico para Minecraft 1.21.1. A base Forge 1.8.9 é separada. Não anuncie HUD/voz em todas as versões antes de compilar e testar cada adaptador.

O Simple Voice Chat oficial requer cliente e servidor compatíveis e não oferece suporte oficial ao Android. A voz mobile exige implementação independente. A meta de 256 MB ainda não foi medida nem garantida.

O app Android é uma implementação nativa independente. Não deve depender do código ou da interface do Zalith Launcher. A engine Java para Android, bibliotecas nativas e camada gráfica ainda precisam ser integradas e testadas.

Lunar Client, Badlion Client e CMPACK servem apenas como referências de experiência; o LunarHavenX deve manter código, HUD, arte e identidade próprios.

## Estratégia multiplataforma

A arquitetura, os limites técnicos e o estado de Windows, Android, iOS/iPadOS e consoles estão documentados em [MULTIPLATAFORMA-ROADMAP.md](docs/MULTIPLATAFORMA-ROADMAP.md). A mesma conta e os mesmos serviços podem ser compartilhados, mas cada plataforma exige um aplicativo/runtime compatível. iOS e consoles não estão anunciados como clientes Java jogáveis.

## CI e publicação

Workflows do GitHub Actions validam os componentes separadamente. Um build bem-sucedido não prova compatibilidade em aparelho real, login, áudio, servidor ou gameplay. APK debug não é release de distribuição. Consulte os workflows e artefatos do branch `dev/launcher` antes de publicar.
