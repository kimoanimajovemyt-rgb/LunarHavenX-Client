# Cliente próprio (não "mod") — caminho técnico

Objetivo do dono do projeto: um cliente de PvP independente, no estilo Lunar/Badlion/CmPack/Silent, e não um `.jar` que o jogador coloca em `mods/`.

## Estado real hoje
- O código do cliente quase não depende do Forge: só `LunarHavenXMod` (entrada e eventos), `LunarHudOverlay` (2 eventos), registro de teclas e o plugin de splash `LunarHavenXSplash*` (que mexe numa classe interna do Forge).
- Em produção o Minecraft 1.8.9 é ofuscado. O Forge faz a desofuscação em tempo de execução; sem ele, é preciso outro mecanismo.

## Fase 1 — "cliente embutido" (já é o fluxo do launcher)
O launcher instala sozinho Java 8, Minecraft 1.8.9, Forge e o JAR do cliente numa instância isolada (`instances/default`). O jogador nunca vê pasta de mods nem lista de mods. É o que vamos validar primeiro com o teste de inicialização (`--smoke-test`, workflow `smoke-test-launch.yml`).
Pendências nesta fase: esconder a marca/lista do Forge, trocar o splash por uma tela própria sem hack de ASM, brand próprio no F3.

## Fase 2 — cliente sem Forge
Tweaker do LaunchWrapper + Mixin (como Badlion/Lunar), com mapeamentos para compilar contra nomes legíveis e reofuscar. Trabalho grande e só vale depois da Fase 1 funcionando e testada. Pontos de entrada a recriar: início do jogo, tick, overlay do HUD, mouse, abertura de GUIs, teclas.

## Regras
- Nenhum código nem asset da Mojang no repositório (o launcher baixa do servidor oficial).
- Conta de teste offline só existe no `--smoke-test`, para CI.

## Decisão (dezembro/2026): cliente sem Forge, caminho próprio
Escolhido: LaunchWrapper + tweaker próprio (+ Mixin nos próximos marcos), sem Forge nem Fabric.
- **Marco 1 (implementado, não executado):** `client-standalone/` (tweaker `LHXTweaker` + `BrandTransformer`, sem referência a classes ofuscadas) e `StandaloneInstaller` no launcher, que cria a versão `LunarHavenX-1.8.9` (herda do 1.8.9, `mainClass` = LaunchWrapper, `--tweakClass`). É o modo padrão do launcher; o mod Forge fica só como legado (`standalone=false`).
- **Marco 2:** pipeline de mapeamentos (nomes ofuscados do 1.8.9 → legíveis) e hooks de início, tick, HUD, GUI e mouse; depois portar menu, HUD e módulos do mod antigo.
- Teste: `scripts/build-standalone.sh` (testes do tweaker) e o workflow `smoke-test-launch.yml` (inicia o jogo sem Forge).
