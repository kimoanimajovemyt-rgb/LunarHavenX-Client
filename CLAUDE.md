# Contexto de continuidade para Claude

Este repositório agora contém uma árvore de fontes navegável em `LunarHavenX-1.0.0/`. Preserve a distinção entre launcher e mod ao planejar mudanças.

## Estado verificado

- `LunarHavenX-1.0.0/launcher-core/` e `launcher-desktop/` são as fontes disponíveis do launcher desktop; a configuração Gradle raiz declara 1.0.0.
- `LunarHavenX-1.0.0/client-mod/` é um mod Forge para Minecraft Java 1.8.9; o `build.gradle` e as fontes atuais declaram 0.5.9-alpha.
- A execução do GitHub Actions [#1](https://github.com/kimoanimajovemyt-rgb/LunarHavenX-Client/actions/runs/40146851092) compilou e publicou o artefato do mod 0.5.9-alpha. Isso não confirma execução dentro do Minecraft.
- Não há módulo Android do launcher nem APK neste snapshot. `docs/PLANO-ANDROID-IOS.md` descreve planejamento, não implementação.

## Direção do produto

O objetivo informado pelo proprietário é continuar o LunarHavenX como launcher independente para PC, com Android planejado. Trate isso como objetivo futuro: o mod Forge existente não é, por si só, um launcher independente. Inspecione o código antes de propor alterações e não declare suporte, builds ou testes que não foram realizados.

## Atualização — Android: teste do Java e tela deitada (dezembro/2026)
- Branch `claude/android-engine` (a partir de `dev/launcher`, que não foi alterada). Novo: `engine-bridge/src/main/cpp/jvm_probe.cpp` (carrega o `libjvm.so` do JRE 8 ARM64 no processo e cria uma JVM de teste), `JvmProbe.kt`, painel "Testar Java agora" em Configurações (`JavaDiagnosticPanel.kt`) e telas travadas em `landscape` (manifest + `setOrientationBis` na SDL; `scripts/check-landscape.py` roda no CI).
- **Verificado no CI (run 49445799052):** o APK debug compila nas 4 ABIs, a biblioteca JNI própria é verificada por ABI, os testes unitários e o teste do Keystore em emulador passam e o guarda da orientação passa.
- **Não verificado:** nada em aparelho. Não se sabe se a JVM do JRE 8 realmente inicia dentro do app num celular ARM64. O jogo continua sem iniciar no Android (falta o lançador do jogo, a camada LWJGL2→3, o renderizador e a entrada por toque).

## Atualização — Android: correções vistas no celular (dezembro/2026)
- Visto num celular pelo dono (APK da run 49445799052): o app abre em landscape; a instalação do Minecraft 1.8.9 falhou com `assets/objects/.../*.part: open failed: ENOENT`; o topo mostrava "Usuario" mesmo com perfil offline salvo.
- Corrigido na branch `claude/android-engine` (commit 97ca274): o índice de assets repete hashes e o mesmo destino era baixado em duas threads com o mesmo `.part` (agora: deduplicação, `.part` único, `createDirectories`, 3 tentativas, uma instalação por vez, teste `MinecraftVersionInstallerTest`); o topo segue o perfil salvo; ícone novo (hexágono com X), adaptativo + monocromático.
- **Verificado no CI (run 49676491688):** o APK compila nas 4 ABIs e os testes unitários passam. **Não verificado em aparelho:** se a instalação do Minecraft agora completa, o painel "Testar Java agora" e a aparência do ícone no launcher.
