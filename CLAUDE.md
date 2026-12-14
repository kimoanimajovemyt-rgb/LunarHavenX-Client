# Contexto de continuidade para Claude

Este repositório agora contém uma árvore de fontes navegável em `LunarHavenX-1.0.0/`. Preserve a distinção entre launcher e mod ao planejar mudanças.

## Estado verificado

- `LunarHavenX-1.0.0/launcher-core/` e `launcher-desktop/` são as fontes disponíveis do launcher desktop; a configuração Gradle raiz declara 1.0.0.
- `LunarHavenX-1.0.0/client-mod/` é um mod Forge para Minecraft Java 1.8.9; o `build.gradle` e as fontes atuais declaram 0.5.9-alpha.
- A execução do GitHub Actions [#1](https://github.com/kimoanimajovemyt-rgb/LunarHavenX-Client/actions/runs/40146851092) compilou e publicou o artefato do mod 0.5.9-alpha. Isso não confirma execução dentro do Minecraft.
- Não há módulo Android do launcher nem APK neste snapshot. `docs/PLANO-ANDROID-IOS.md` descreve planejamento, não implementação.

## Direção do produto

O objetivo informado pelo proprietário é continuar o LunarHavenX como launcher independente para PC, com Android planejado. Trate isso como objetivo futuro: o mod Forge existente não é, por si só, um launcher independente. Inspecione o código antes de propor alterações e não declare suporte, builds ou testes que não foram realizados.

## Atualização — inicialização (dezembro/2026)
- `launcher-desktop` tem `--smoke-test` (conta de teste offline, só para CI). Workflow `smoke-test-launch.yml` baixa tudo, inicia 1.8.9 + cliente (hoje sem Forge, ver abaixo) sob Xvfb e reporta as etapas atingidas. **Ainda não foi executado.**
- Cliente "próprio" (sem aparência de mod): ver `LunarHavenX-1.0.0/docs/CLIENTE-PROPRIO.md` (Fase 1 embutido; Fase 2 sem Forge).

## Atualização — cliente sem Forge (dezembro/2026)
- Decisão do dono: cliente independente, **sem Forge**. Marco 1 implementado: `LunarHavenX-1.0.0/client-standalone/` + `StandaloneInstaller`; modo padrão do launcher (`standalone=true`). 43 testes offline passam, mais os testes do tweaker em `scripts/build-standalone.sh`.
- **Verificado no CI (run 49159204830, branch `claude/standalone-client`):** Minecraft 1.8.9 inicia SEM Forge pelo LaunchWrapper com o tweaker LunarHavenX, a marca "lunarhavenx" é aplicada (F3/crash report), o jogo chega a criar o atlas de texturas (contexto OpenGL ok) e fica vivo 30 s sem crash. Rodou em Linux com Xvnc e Mesa por software, conta de teste offline, sem som (OpenAL ausente no runner).
- **Não verificado:** Windows/macOS, login Microsoft real, entrada em servidor, desempenho. Ainda não há menu/HUD/módulos no cliente sem Forge (estão só no mod Forge legado); isso é o Marco 2.
- Observação de CI: o LWJGL 2.9.4 quebra no Xvfb (XRandR sem taxa de atualização); o workflow usa Xvnc.
- A branch remota `dev/launcher` tem trabalho Android/Windows independente (Amethyst, SDL3) que NÃO foi mesclado aqui; o overlay do Zalith foi deixado de fora de propósito.

## Atualização — Marco 2: menu/HUD no cliente sem Forge (dezembro/2026)
- Implementado: `HookTransformer` (injeta chamadas a `com.lunarhavenx.client.hooks.Hooks` em métodos do Minecraft), `client-standalone/tools/.../McTool.java` (build: deobf/reobf/hooks entre nomes ofuscados e MCP stable_22 usando `joined.srg`, `joined.exc`, `methods.csv`, `fields.csv`) e `client-standalone/hooks.spec` (7 ganchos: recursos, início, tick, HUD, telas, cliques). O código do menu/HUD/teclas do mod antigo foi copiado para `client-standalone/src/client/` sem Forge (botão "Mods" virou "Módulos", textos "FORGE" removidos). `launcher-desktop --prepare-dev <pasta>` baixa o 1.8.9 e escreve `libs.txt` para compilar. `scripts/build-standalone.sh` faz todo o pipeline.
- **Verificado no CI (run 49392881512, branch `claude/standalone-client`):** pipeline compila o cliente contra o jogo traduzido, os 7 ganchos são instalados sem aviso, os recursos do cliente são registrados, `Hooks.onStarted` roda, a tela de carregamento LunarHavenX é aberta e o tick do cliente roda; sem Forge, sem crash, processo vivo 30 s, nenhum recurso próprio faltando. Linux/Xvnc/Mesa por software, conta offline, sem som.
- **Não verificado:** aparência real das telas (o workflow tira capturas de tela no artefato `logs-inicializacao`, mas ninguém olhou ainda), HUD dentro de um mundo (o teste fica no menu), cliques/CPS, teclas na tela Controles, F3+T (recarregar recursos), Windows/macOS, login Microsoft real, servidores, desempenho.
- Notas: o Maven Central devolveu 429/404 para o runner uma vez; o script agora tenta espelhos. O artefato do CI não é baixável do ambiente do Claude (host bloqueado): baixe pelo GitHub.

## Atualização — autoteste dentro do jogo (dezembro/2026)
- `Hooks`/`SelfTest` (ativo só com a variável `LHX_SELFTEST=1`, definida pelo workflow `smoke-test-launch.yml`) dirige o jogo no CI: abre as 7 telas do cliente, cria um mundo plano, confere HUD, simula clique esquerdo/direito, confere teclas e recarrega os recursos (como F3+T).
- **Verificado no CI (run 49395368586, branch `claude/standalone-client`, Xvnc, 1ª tentativa):** menu principal LunarHavenX abre; as 7 telas abrem sem crash; entra no mundo; HUD é chamado no mundo; 2 cliques contados pelo gancho; 8 teclas LunarHavenX na lista de controles; recursos próprios continuam acessíveis depois de recarregar. Sem crash, sem recurso faltando.
- **Ainda não verificado:** aparência (as capturas de tela estão no artefato `logs-inicializacao`, baixe pelo GitHub; o ambiente do Claude não consegue), o conteúdo do HUD/CPS na prática (só se confirmou que é chamado e que os cliques chegam ao gancho), teclas físicas e interação com o mouse, Windows/macOS, login Microsoft real, servidores, desempenho.
- Nota: no Xvnc a janela não tem foco e o jogo abria o menu de pausa; o autoteste desliga `pauseOnLostFocus`.

## Atualização — Windows (dezembro/2026)
- Novo workflow `build-windows-standalone.yml` (não altera os workflows antigos): compila o cliente sem Forge no Linux, depois no Windows roda os testes, instala tudo com `--check-install` (Java 8 Temurin, Minecraft 1.8.9, bibliotecas, natives, assets, cliente) sem abrir o jogo, empacota com `jpackage` (app-image portátil, runtime embutido com `java.exe` e `jdk.crypto.ec`) e repete `--check-install` a partir do pacote, do zero e sem variáveis de ambiente. Artefato: `LunarHavenX-Windows-Portatil` (zip, ~29 MB).
- **Verificado no CI (run 49399784617, Windows Server 2025 amd64, branch `claude/standalone-client`):** os dois `--check-install` passam: Java 8 baixado/extraído, 35 entradas de classpath existentes, cliente LunarHavenX e tweaker no comando, nenhum Forge, 14 DLLs nativas do LWJGL extraídas; `LunarHavenX.exe` e o cliente (`app\client`) estão no pacote.
- **Não verificado:** abrir a janela do launcher (`LunarHavenX.exe`), iniciar o Minecraft no Windows (o runner não tem OpenGL), login Microsoft real (precisa de Application ID próprio aprovado pela Mojang), instalador EXE (WiX; existe só no workflow antigo `release-windows.yml` da `dev/launcher`), executável não assinado (SmartScreen avisa).
- Problemas achados e corrigidos: o Maven Central devolveu HTTP 429 ao baixar `asm-all` em runtime; o launcher agora tenta espelhos e espera entre tentativas (`VersionManager.urlCandidates`).

