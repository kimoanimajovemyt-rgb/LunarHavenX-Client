# LunarHavenX — suporte multiversão e paridade PC/Android

## Objetivo de produto

O LunarHavenX terá uma experiência visual coerente entre PC e Android: marca, paleta azul/ciano e roxa, banner/identidade, telas de carregamento, catálogo de versões, configurações de desempenho e experiência PvP. Cada plataforma mantém componentes nativos próprios; paridade significa funções e identidade equivalentes, não reutilizar a mesma interface Swing no Android.

O Minecraft é baixado dos servidores oficiais. O perfil de jogo padrão é vanilla: sem modpacks, pacotes de textura, shaders ou mods de terceiros escolhidos pelo jogador. Recursos avançados do próprio LunarHavenX podem ser integrados à camada cliente quando houver um adaptador compatível.

## Camadas de compatibilidade

| Camada | O que significa | Situação verificada |
| --- | --- | --- |
| Catálogo | Descobrir versões release do manifesto oficial Mojang | Implementado no launcher desktop |
| Vanilla PC | Baixar dependências oficiais e iniciar versão selecionada | Implementado no núcleo; precisa de teste por versão/plataforma |
| Vanilla Android | Gerenciar e iniciar versões pelo runtime Android derivado do Zalith | APK debug em compilação; ainda precisa teste em aparelho |
| Cliente PvP 1.8.9 | Cliente legado Forge com HUD PvP próprio | HUD implementado nas fontes; build Forge e teste dentro do jogo ainda precisam validação |
| HUD PvP 1.21.1 | HUD integrado via Fabric | Módulo compilou no CI; ainda requer teste em jogo |
| Voz PC | Simple Voice Chat oficial em combinações suportadas | Não integrado ao launcher; exige cliente e servidor compatíveis |
| Voz Android | Voz adaptada ao runtime mobile | Não implementada; Simple Voice Chat oficial não suporta Android |

## Famílias de versões

O catálogo vanilla pode listar versões antigas e atuais de release do manifesto Mojang. Isso não significa que o HUD PvP, voz ou outras funções do LunarHavenX estejam disponíveis em todas elas.

A estratégia de adaptação é por famílias e APIs:
- Minecraft 1.8.9: manter um adaptador legado próprio, baseado na fonte Forge existente, sem presumir compatibilidade binária com versões modernas.
- Minecraft 1.9–1.16: criar adaptadores específicos por linha de API/loader conforme a demanda e a viabilidade técnica.
- Minecraft 1.17–1.20.x: validar APIs e versões de Java; não reutilizar o JAR 1.21.1.
- Minecraft 1.21.x: manter adaptadores por versão minor e loader. O módulo atual tem alvo 1.21.1/Fabric.

Não há uma API universal que permita um único JAR de HUD funcionar em todas as versões do Minecraft. Cada adaptador precisa compilar e ser testado com a versão exata do jogo.


### HUD PvP na versão 1.8.9

A versão 1.8.9 também faz parte do escopo obrigatório do LunarHavenX PvP. O módulo Forge 1.8.9 já contém um HUD próprio em `client-mod/src/main/java/com/lunarhavenx/client/hud/LunarHudOverlay.java`, registrado no barramento de eventos do Forge. Os elementos implementados nas fontes incluem:
- FPS, coordenadas XYZ, relógio, bioma e direção;
- painel de armadura e status do jogador (vida, fome e efeitos);
- keystrokes configuráveis e contador CPS para cliques esquerdo/direito;
- editor visual, posições e escala ajustáveis, opacidade e opção de ativar/desativar;
- atalhos de teclado para alternar o HUD e abrir as configurações.

Isso é uma implementação de HUD para 1.8.9, não apenas uma promessa de adaptar o HUD 1.21.1. O workflow Forge 1.8.9 é separado e manual; portanto, a presença do código não substitui uma compilação verde e teste real no Minecraft 1.8.9. O objetivo é que PC e Android recebam a mesma experiência funcional nessa versão, respeitando as diferenças de renderização e controles de cada plataforma.

## Recursos do cliente PvP

A meta funcional para os adaptadores é evoluir o HUD original LunarHavenX com:
- FPS e ping;
- vida, armadura e coordenadas;
- CPS e keystrokes, quando suportados pelo contexto de entrada;
- editor de posição/escala e opção para ocultar/mostrar elementos;
- status de efeitos e informações de jogo relevantes;
- perfis e configurações sincronizadas entre PC e Android.

A primeira implementação Fabric 1.21.1 contém FPS, ping, vida, armadura, XYZ e atalho Shift Direito. Ela ainda não contém editor de HUD, CPS ou keystrokes.

Esses recursos devem ser desenhados por código/interface do cliente, sem distribuir texturas, resource packs ou shaders. A interface de jogo pode ser integrada ao cliente sem oferecer ao jogador uma seção para instalar mods de terceiros.

## Paridade do launcher

### PC
O launcher Swing tem banner/arte, contas, catálogo vanilla, perfil de memória, tela de carregamento por versão e log.

### Android
O app Android é derivado do Zalith Launcher 2 e conserva a arquitetura nativa Compose do upstream, com nome LunarHavenX, identificação legal exigida pelo projeto-base e tela de carregamento temática. Não é a mesma janela Swing do PC. A paridade completa exige continuar adaptando catálogo, contas, preferências de desempenho e navegação, preservando os avisos/licença GPL-3.0 e termos adicionais do upstream.

## Simple Voice Chat

O Simple Voice Chat oficial exige componente cliente e servidor compatíveis. No PC, a integração deve ser feita para as versões/loader oficialmente suportados, sem afirmar compatibilidade universal. O Android não é uma plataforma oficialmente suportada pelo Simple Voice Chat; uma versão mobile exige implementação própria e teste de áudio/rede. A meta de 256 MB é somente um alvo experimental de consumo adicional, não uma garantia nem requisito oficial.

## Verificações já observadas no CI

- Workflow Windows desktop: sucesso no run 47477612506.
- Workflow Fabric 1.21.1: sucesso no run 47477612538.
- Workflow do módulo PvP: sucesso no run 47477643403.
- Workflow Android debug: o run 47477595328 estava compilando o APK na última consulta; não declarar artefato pronto antes da conclusão e download do artefato.

Build verde não substitui teste real de login, GPU, renderizador, áudio, servidor, controles mobile ou partida PvP.

## Licenças e identidade

O LunarHavenX deve usar código e arte originais. Lunar Client, Badlion Client e CMPACK são referências de experiência e não componentes a copiar. Preservar avisos e licenças do Zalith Launcher e de quaisquer dependências de terceiros.
