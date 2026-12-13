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
