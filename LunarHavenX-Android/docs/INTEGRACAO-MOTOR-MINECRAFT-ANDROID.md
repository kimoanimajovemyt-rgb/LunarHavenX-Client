# Integração do motor Minecraft Java no Android

## Estado atual

O launcher possui:
- catálogo oficial de versões e instalador de client JAR, bibliotecas Java comuns e assets;
- verificação de integridade dos arquivos baixados;
- runtime Android ARM64 Java 8 catalogado para Minecraft 1.8.9;
- instalador de runtime Java 8 na tela inicial;
- autenticação Microsoft/Minecraft e armazenamento de sessão protegido pelo Android Keystore.

Esses componentes preparam os dados, mas **não constituem um motor de jogo**. Não existe ainda uma implementação de inicialização JVM/JNI, renderer OpenGL para Android ou atividade de jogo conectada à tela do LunarHavenX. Por isso, o botão JOGAR permanece desativado.

## Motor de referência a avaliar

O projeto Amethyst-Android (sucessor do PojavLauncher) demonstra a arquitetura necessária para executar Minecraft Java em Android. A árvore upstream inclui:
- `VMLauncher.launchJVM(String[])` como entrada JNI para iniciar a JVM;
- `libpojavexec` e bibliotecas nativas compiladas por NDK;
- inicialização do runtime, configuração de `LD_LIBRARY_PATH` e ambiente;
- uma atividade de jogo com superfície gráfica, ponte de entrada, controles touch/gamepad e serviço em primeiro plano;
- camadas de compatibilidade para LWJGL e renderizadores Android.

Referência upstream: https://github.com/AngelAuraMC/Amethyst-Android/tree/v3_openjdk

## Ponte JNI/NDK inicial (implementada)

O módulo `engine-bridge` agora compila uma biblioteca nativa própria `liblunarhavenx_engine.so` com CMake/NDK para `armeabi-v7a`, `arm64-v8a`, `x86` e `x86_64`. A interface Kotlin `NativeEngineBridge` consulta a versão da ponte e a ABI do processo. O CI instala NDK 27.2.12479018 e CMake 3.22.1.

A ponte também possui gerenciamento real de ciclo de vida de `ANativeWindow`: recebe uma `android.view.Surface`, adquire a referência nativa com `ANativeWindow_fromSurface`, disponibiliza largura/altura e libera a referência ao destruir a superfície. `MinecraftGameSurfaceView` é a vista Android reutilizável que observa `surfaceCreated/Changed/Destroyed` e expõe callbacks para eventos touch, teclado, mouse e gamepad. Isso prepara a integração com o renderer; ainda não desenha frames nem injeta eventos na implementação LWJGL do Amethyst.

**Limite deliberado:** `nativeHasJvmBootstrap()` procura `libpojavexec.so` e a exportação JNI esperada; como essa biblioteca ainda não foi integrada ao APK, a verificação deve permanecer falsa. A ponte atual gerencia a `ANativeWindow`, mas não inicializa Java, não cria contexto EGL/OpenGL e não renderiza Minecraft. A prontidão exige o motor Amethyst, o bootstrap JVM e os arquivos/runtime corretos. O botão JOGAR permanece bloqueado até esses componentes existirem.

## Fonte upstream fixada e contrato JNI

O submódulo `LunarHavenX-Android/vendor/amethyst-android` aponta para o commit upstream imutável `9423d6054115767b56de7ed0b83ed18fc1eba3c2` do repositório [AngelAuraMC/Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android). O checkout automático do submódulo permanece desativado no CI enquanto a auditoria e a integração seletiva não terminarem.

O módulo `engine-bridge` contém agora a declaração Java compatível com a entrada JNI documentada pelo upstream (`com.oracle.dalvik.VMLauncher.launchJVM(String[])`) e o adaptador `AmethystJvmBootstrap`. O adaptador exige `libpojavexec.so`, não registra os argumentos e converte falhas de carregamento/símbolo em bloqueios explícitos. A ponte C++ consulta por `dlopen/dlsym` se a biblioteca exporta a entrada esperada; isso só verifica disponibilidade, não executa o jogo.

**Compatibilidade de build:** o commit upstream consultado usa Gradle 9.6.1, Android Gradle Plugin 9.3.1 e compileSdk 37; o LunarHavenX ainda usa Gradle 8.9, AGP 8.7.3 e compileSdk 35. Não é seguro incluir o aplicativo Amethyst inteiro como subprojeto Gradle. A integração precisa selecionar e portar os componentes de runtime/renderer, preservando o launcher próprio.

**Licenças:** o repositório upstream declara LGPL-3.0, mas isso não significa que todos os arquivos tenham essa licença. Por exemplo, `jre_launcher.c` traz cabeçalho Oracle GPL-2.0 com Classpath Exception. Não copiamos esse código C para o LunarHavenX; qualquer futura incorporação exige revisão arquivo a arquivo e inclusão dos avisos/fontes correspondentes. Também não copiar keystores ou arquivos de assinatura do upstream.

## Trabalho necessário antes de habilitar JOGAR

1. Fixar um commit/tag upstream específico e revisar todos os submódulos e dependências.
2. Fazer auditoria de licenças de cada módulo, biblioteca e binário nativo. Amethyst é LGPL-3.0; a distribuição deve preservar avisos, fontes e obrigações aplicáveis. Não copiar artefatos de build ou chaves de assinatura do upstream.
3. Integrar o motor como módulo Android reutilizável, não como um segundo APK separado.
4. Portar/ligar o SDL3/SDL2 e o renderer LWJGL do upstream, respeitando os submódulos SDL, MobileGlues e as dependências transitivas; selecionar uma versão LWJGL compatível com Minecraft 1.8.9.
5. Portar/ligar os binários NDK para ARM64, incluindo a camada de tradução OpenGL, OpenAL e bibliotecas de compatibilidade LWJGL 2 necessárias ao Minecraft 1.8.9.
6. Adaptar o bootstrap para consumir os arquivos instalados em `filesDir/minecraft`, runtime selecionado e token Minecraft obtido em memória pelo repositório de sessão. Nunca gravar token em argumentos de log, preferências ou arquivos de configuração.
7. Montar classpath, main class e argumentos do Minecraft a partir do JSON oficial da versão, aplicando regras de bibliotecas e natives Android compatíveis. Não usar natives Linux desktop.
8. Ligar a superfície já gerenciada por `MinecraftGameSurfaceView` ao callback de janela do LWJGL/SDL e encaminhar eventos touch/gamepad/teclado sem macros ou automações de combate.
9. Testar em aparelho ARM64 físico: inicialização, menu principal, mundo single-player, encerramento, reconexão e servidor multiplayer autorizado.
10. Só habilitar JOGAR depois de todos os testes acima passarem.

## Critérios de aceite

- O jogo abre dentro do processo/fluxo do LunarHavenX, sem exigir um segundo launcher instalado.
- A conta precisa possuir licença válida do Minecraft Java.
- Tokens permanecem protegidos e nunca aparecem em logs.
- O jogo 1.8.9 abre em aparelho ARM64 físico com controles touch e gamepad.
- Nenhum recurso de vantagem injusta em PvP, bypass de anticheat, ESP, reach, aim-assist ou macro é incluído.

## Por que o botão continua bloqueado

Ativar um botão sem o motor nativo produziria apenas uma falha de carregamento (por exemplo, classe JNI ausente ou biblioteca nativa não encontrada). O bloqueio é intencional até que a integração e os testes reais sejam concluídos.
