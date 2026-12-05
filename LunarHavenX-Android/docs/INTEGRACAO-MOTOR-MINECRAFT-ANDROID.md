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

**Limite deliberado:** `nativeHasJvmBootstrap()` retorna `false`. A biblioteca atual é apenas uma ponte de diagnóstico JNI, não inicializa Java nem Minecraft. A prontidão exige também `libpojavexec.so` do motor Amethyst, a implementação de bootstrap JVM e os arquivos/runtime corretos. O botão JOGAR permanece bloqueado até esses componentes existirem.

## Trabalho necessário antes de habilitar JOGAR

1. Fixar um commit/tag upstream específico e revisar todos os submódulos e dependências.
2. Fazer auditoria de licenças de cada módulo, biblioteca e binário nativo. Amethyst é LGPL-3.0; a distribuição deve preservar avisos, fontes e obrigações aplicáveis. Não copiar artefatos de build ou chaves de assinatura do upstream.
3. Integrar o motor como módulo Android reutilizável, não como um segundo APK separado.
4. Portar/ligar o JNI e os binários NDK para ARM64, incluindo SDL/superfície gráfica, OpenGL translation layer, OpenAL e bibliotecas de compatibilidade LWJGL 2 necessárias ao Minecraft 1.8.9.
5. Adaptar o bootstrap para consumir os arquivos instalados em `filesDir/minecraft`, runtime selecionado e token Minecraft obtido em memória pelo repositório de sessão. Nunca gravar token em argumentos de log, preferências ou arquivos de configuração.
6. Montar classpath, main class e argumentos do Minecraft a partir do JSON oficial da versão, aplicando regras de bibliotecas e natives Android compatíveis. Não usar natives Linux desktop.
7. Conectar a superfície do jogo e encaminhar eventos touch/gamepad/teclado sem macros ou automações de combate.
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
