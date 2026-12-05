# SDL3 Android host — integração nativa

## Incremento 0.3.0 — vínculo nativo verificável

O AAR fixado do Amethyst não contém Prefab nem headers SDL3, então não é possível usar find_package(SDL3 REQUIRED CONFIG) com esse artefato. O projeto usa um alvo CMake importado apontando para a biblioteca SDL3 extraída do AAR para a ABI em compilação.

O script scripts/download-pinned-sdl-aar.sh:

- baixa o AAR de um commit upstream imutável e verifica tamanho, Git blob SHA e integridade ZIP;
- extrai as bibliotecas nativas para engine-bridge/build/sdl-aar/jniLibs/<ABI>/;
- falha se libSDL3.so estiver ausente em qualquer uma das quatro ABIs.

O CMake importa a biblioteca SDL3 correspondente a ANDROID_ABI e vincula lunarhavenx_engine diretamente a ela. A ponte JNI consulta SDL_GetVersion() pelo vínculo nativo e o teste instrumentado exige SDL 3.4.12 (3004012).

## Incremento 0.4.0 — estado do ciclo de vida Android

Sdl3HostController agora possui transições explícitas para retomada, pausa, parada e destruição do host. O encaminhamento de toque, teclado e movimento fica bloqueado a menos que o host esteja retomado e exista uma superfície válida. A destruição é terminal para aquela instância: não permite reativação nem anexação de uma nova superfície.

O alvo recebe notificações de lifecycle e deve encaminhá-las à thread proprietária do SDL. As transições são idempotentes e cobertas por testes unitários sem depender de um dispositivo.

## Incremento 0.5.0 — preflight do ponto de entrada SDL_main

A ponte JNI agora verifica se `liblunarhavenx_engine.so` exporta o símbolo C `SDL_main`, que é o ponto de entrada esperado pelo `SDLActivity` quando essa biblioteca é a última da lista `getLibraries()`. A verificação usa `dlsym` e não inicializa SDL nem chama o símbolo. O readiness gate bloqueia a inicialização enquanto o símbolo estiver ausente; o teste instrumentado confirma esse estado no APK atual.

Este incremento é uma proteção contra iniciar a Activity com uma biblioteca incompleta. Ele **não implementa** `SDL_main`, não cria janela e não equivale à integração do host.

## O que esta etapa comprova

- O vínculo nativo com SDL3 e a versão carregada são verificáveis.
- As regras de lifecycle e a barreira de entrada estão modeladas e testadas.
- A perda da superfície, pausa, parada e destruição do host bloqueiam entrada até uma retomada válida.

## Limites que permanecem

Este incremento ainda não conecta Sdl3HostController à SDLActivity ou à Activity principal. Não chama SDL_Init/SDL_Quit, não cria janela SDL, não inicia EGL/OpenGL, não converte pacotes de entrada em eventos SDL reais e não inicia JVM/LWJGL/Minecraft. A classe SDLActivity não deve ser lançada ainda, pois o ponto de entrada nativo SDL_main do jogo ainda não existe. O botão JOGAR deve permanecer bloqueado.

## Próxima implementação

1. Criar um host Activity específico que utilize o ciclo de vida SDL 3.4.12 e a superfície gerenciada pelo SDL.
2. Implementar e testar um ponto de entrada nativo SDL_main real, com inicialização SDL e encerramento controlado.
3. Conectar pausa/retomada e criação/destruição da janela no mesmo thread proprietário do SDL.
4. Validar EGL/OpenGL e o encerramento limpo antes de encaminhar eventos e integrar LWJGL/JVM.


## Incremento 0.6.0 — SDL3 Android host e janela OpenGL ES

- Adicionada `LunarHavenXSdlActivity`, derivada da `SDLActivity` oficial, com a ordem `SDL3` → `lunarhavenx_engine`; a segunda biblioteca fornece `SDL_main`.
- Implementado `SDL_main`: inicializa SDL3 com vídeo, cria janela fullscreen OpenGL, cria e torna corrente o contexto, bombeia eventos e encerra ao receber `SDL_EVENT_QUIT`.
- O host desenha uma tela de diagnóstico simples com OpenGL ES para validar contexto e troca de buffers; ainda não é o renderer do Minecraft/LWJGL.
- Estados nativos e códigos de erro permitem ao teste confirmar inicialização e encerramento.
- Activity registrada como interna. O launcher ainda não a abre automaticamente e o gate do Minecraft continua bloqueado até runtime/JVM, client JAR e renderer estarem integrados.
- Teste instrumentado abre a Activity no emulador, espera a janela OpenGL e verifica encerramento limpo.

Este host SDL real ainda não inicia Minecraft nem substitui a integração final do controlador `Sdl3HostController`.
