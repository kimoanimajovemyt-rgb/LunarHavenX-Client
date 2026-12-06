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

O módulo `engine-bridge` compila uma biblioteca nativa própria `liblunarhavenx_engine.so` com CMake/NDK para `armeabi-v7a`, `arm64-v8a`, `x86` e `x86_64`. A interface Kotlin `NativeEngineBridge` consulta a versão da ponte e a ABI do processo. O CI instala NDK 27.2.12479018 e CMake 3.22.1.

A ponte também possui gerenciamento real de ciclo de vida de `ANativeWindow`: recebe uma `android.view.Surface`, adquire a referência nativa com `ANativeWindow_fromSurface`, disponibiliza largura/altura e libera a referência ao destruir a superfície. `MinecraftGameSurfaceView` observa `surfaceCreated/Changed/Destroyed`.

**Limite deliberado:** `nativeHasJvmBootstrap()` procura `libpojavexec.so` e a exportação JNI esperada; como essa biblioteca ainda não foi integrada ao APK, a verificação deve permanecer falsa. A ponte atual gerencia a `ANativeWindow`, mas não inicializa Java, não cria contexto EGL/OpenGL e não renderiza Minecraft. A prontidão exige o motor Amethyst, o bootstrap JVM e os arquivos/runtime corretos. O botão JOGAR permanece bloqueado.

## Auditoria do host SDL3 no Amethyst fixado

A revisão do commit upstream `9423d6054115767b56de7ed0b83ed18fc1eba3c2` encontrou SDL 3.4.12 e uma implementação Java modificada em `org.libsdl.app`. Ela **não pode ser usada como uma Activity genérica**:

- O `SDLActivity.onCreate()` desse fork lança deliberadamente `IllegalStateException`; o fork não executa SDL como Activity independente.
- O método `externalInitialize(SDLSurface, ViewGroup, Surface)` configura o contexto SDL para uma superfície criada pela tela do jogo.
- A classe depende diretamente de `net.kdt.pojavlaunch.MainActivity` e `MinecraftGLSurface`, incluindo verificações de `MinecraftGLSurface.sdlEnabled`.
- `MinecraftGLSurface` integra superfície, toque, mouse, teclado e gamepad. Encaminha eventos de controle por `SDLActivity.handleKeyEvent()` e `SDLActivity.getMotionListener().onGenericMotion()`, e atualiza/destrói a superfície por meio de `SDLSurface`.
- Portanto, copiar apenas `SDLActivity.java`, criar uma Activity vazia que a estenda ou ligar somente `libSDL3.so` não reproduz a integração funcional do Amethyst.

O AAR foi inspecionado como ZIP no commit upstream fixado. Ele contém bibliotecas nativas SDL3 e SDL2-compat para `arm64-v8a`, `armeabi-v7a`, `x86` e `x86_64`, além dos arquivos de licença zlib em `assets/licenses/`. O `classes.jar` tem apenas 22 bytes (sem classes Java úteis) e não há pacote Prefab. Portanto, ele fornece os binários nativos, não o host Android Java. O binário não é versionado diretamente no repositório: `scripts/download-pinned-sdl-aar.sh` baixa o arquivo do commit imutável, valida tamanho, Git blob SHA e integridade ZIP, e o coloca em `app/libs/SDL-release.aar` (caminho ignorado pelo Git). O módulo app declara o AAR como dependência local; seus assets de licença são empacotados junto ao aplicativo.

## Segurança da aplicação de perfis gráficos na thread do Minecraft

O módulo de cliente 1.8.9 também encaminha a aplicação dos perfis para a thread principal do Minecraft usando `Minecraft.isCallingFromMinecraftThread()` e `Minecraft.addScheduledTask(...)`. A leitura e escrita de `GameSettings`, assim como `saveOptions()`, ocorrem somente dentro dessa tarefa. Chamadas feitas pela interface Android ou por tarefas auxiliares apenas agendam a operação; elas não modificam opções gráficas diretamente.

Essa proteção está no módulo Forge/1.8.9 compatível com Android. Ela ainda não é executada pelo APK independente: o aplicativo Android não possui o bootstrap JVM, o renderer LWJGL 2 nem o motor Minecraft conectado à sua superfície. Quando essa integração real for concluída, o adaptador do APK deverá encaminhar os pedidos ao mesmo loop/thread do cliente e só então habilitar a aplicação automática dentro do jogo.

## Contrato de eventos Android criado

Foi adicionado `MinecraftEngineEventSink`, um contrato independente de SDL, e `MinecraftGameSurfaceView` agora pode encaminhar:
- criação, alteração e destruição da `Surface`;
- eventos de toque;
- movimentos de mouse/controle;
- pressionamento e liberação de teclas.

O contrato não inicializa SDL nem cria um renderer. Ele separa a vista Android do futuro adaptador nativo e evita importar classes específicas do Amethyst para a UI. O AAR nativo agora é empacotado pelo módulo app; a implementação concreta do host Java e a integração SDL/LWJGL ainda precisam ser portadas separadamente. O adaptador deverá respeitar a thread exigida pelo motor e não poderá manter uma `Surface` depois de destruída.

## Fonte upstream fixada e contrato JNI

O submódulo `LunarHavenX-Android/vendor/amethyst-android` aponta para o commit upstream imutável `9423d6054115767b56de7ed0b83ed18fc1eba3c2` do repositório [AngelAuraMC/Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android). O checkout automático do submódulo permanece desativado no CI enquanto a auditoria e a integração seletiva não terminarem.

O módulo `engine-bridge` contém a declaração Java compatível com a entrada JNI documentada pelo upstream (`com.oracle.dalvik.VMLauncher.launchJVM(String[])`) e o adaptador `AmethystJvmBootstrap`. O adaptador exige `libpojavexec.so`, não registra os argumentos e converte falhas de carregamento/símbolo em bloqueios explícitos. A ponte C++ consulta por `dlopen/dlsym` se a biblioteca exporta a entrada esperada; isso só verifica disponibilidade, não executa o jogo.

**Compatibilidade de build:** o commit upstream consultado usa Gradle 9.6.1, Android Gradle Plugin 9.3.1 e compileSdk 37; o LunarHavenX ainda usa Gradle 8.9, AGP 8.7.3 e compileSdk 35. Não é seguro incluir o aplicativo Amethyst inteiro como subprojeto Gradle. A integração precisa selecionar e portar os componentes de runtime/renderer, preservando o launcher próprio.

**Licenças:** o repositório upstream declara LGPL-3.0, mas isso não significa que todos os arquivos tenham essa licença. O AAR inclui arquivos de licença zlib separados para SDL3 e SDL2-compat; eles são preservados como assets no APK. A fonte Java SDL também identifica licença zlib. Outros arquivos e binários podem ter termos diferentes. Qualquer incorporação adicional exige revisão arquivo a arquivo e inclusão dos avisos/fontes correspondentes. Não copiar keystores ou arquivos de assinatura do upstream.

## Trabalho necessário antes de habilitar JOGAR

1. Manter a origem e o SHA do AAR fixados; validar em CI que o SDL3 carrega e exporta `SDL_Init` e `SDL_Quit` nas ABIs de teste.
2. Selecionar e portar o subconjunto SDL Java necessário, removendo dependências diretas de `MainActivity` e `MinecraftGLSurface` do Amethyst sem quebrar o contrato JNI.
3. Portar o host Java SDL compatível com o fork, substituindo as dependências Pojav específicas por APIs do LunarHavenX; integrar a superfície com SDL e com a janela/callbacks usados pelo LWJGL, incluindo recriação, pausa/retomada, perda de foco e teclado virtual.
4. Portar/ligar o renderer LWJGL do upstream, selecionando uma versão compatível com Minecraft 1.8.9.
5. Portar/ligar os binários NDK para ARM64, incluindo a camada de tradução OpenGL, OpenAL e bibliotecas de compatibilidade LWJGL 2 necessárias ao Minecraft 1.8.9.
6. Adaptar o bootstrap para consumir os arquivos instalados em `filesDir/minecraft`, runtime selecionado e token Minecraft obtido em memória pelo repositório de sessão. Nunca gravar token em argumentos de log, preferências ou arquivos de configuração.
7. Montar classpath, main class e argumentos do Minecraft a partir do JSON oficial da versão, aplicando regras de bibliotecas e natives Android compatíveis. Não usar natives Linux desktop.
8. Testar em aparelho ARM64 físico: inicialização, menu principal, mundo single-player, encerramento, reconexão e servidor multiplayer autorizado.
9. Só habilitar JOGAR depois de todos os testes acima passarem.

## Critérios de aceite

- O jogo abre dentro do processo/fluxo do LunarHavenX, sem exigir um segundo launcher instalado.
- A conta precisa possuir licença válida do Minecraft Java.
- Tokens permanecem protegidos e nunca aparecem em logs.
- O jogo 1.8.9 abre em aparelho ARM64 físico com controles touch e gamepad.
- Nenhum recurso de vantagem injusta em PvP, bypass de anticheat, ESP, reach, aim-assist ou macro é incluído.

## Por que o botão continua bloqueado

Ativar um botão sem o motor nativo produziria apenas uma falha de carregamento (por exemplo, classe JNI ausente ou biblioteca nativa não encontrada). O bloqueio é intencional até que a integração e os testes reais sejam concluídos.
