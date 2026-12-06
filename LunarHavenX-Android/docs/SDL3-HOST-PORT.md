# SDL3 host adapter — implementação inicial

## Fonte e decisão de arquitetura

O artefato nativo SDL3 usado pelo launcher é obtido do AAR fixado do Amethyst e verificado pelo script `scripts/download-pinned-sdl-aar.sh`. A fonte Java oficial SDL 3.4.12 foi consultada em `libsdl-org/SDL`, tag `release-3.4.12`.

A implementação oficial `SDLActivity` cria e controla sua própria `SDLSurface` e inicia o fluxo SDL por `nativeRunMain`. Isso não pode ser encaixado diretamente na `MinecraftGameSurfaceView` atual sem mudar a arquitetura: o LunarHavenX precisa entregar a superfície ao backend Minecraft/LWJGL, não iniciar um executável SDL independente.

O fork Android do Amethyst usa um caminho diferente, com `SDLActivity.externalInitialize(...)` e integração com `MinecraftGLSurface`. Esse código depende de classes e estado específicos do Pojav. Não copiar apenas `SDLActivity.java` ou `SDLSurface.java` nem presumir que o AAR nativo inclua o glue Java.

## Código implementado

Arquivo: `engine-bridge/src/main/java/com/lunarhavenx/engine/Sdl3HostController.kt`

- `Sdl3EventTarget` define a fronteira que o adaptador SDL/LWJGL concreto deverá implementar.
- `Sdl3HostController` implementa `MinecraftEngineEventSink`, encaminhando eventos somente enquanto uma superfície estiver anexada.
- Uma nova superfície substitui a anterior com liberação ordenada.
- Mudanças de tamanho só são encaminhadas quando a superfície existe e as dimensões são positivas.
- Toque, movimento genérico e teclado não chegam ao backend após a destruição da superfície.
- O contrato exige que a implementação concreta faça marshal para a thread do SDL e nunca retenha uma superfície destruída.

Arquivo de teste: `engine-bridge/src/test/java/com/lunarhavenx/engine/SdlHostLifecycleStateTest.kt`

Os testes cobrem bloqueio antes da criação, dimensões inválidas, duplicação de tamanho, substituição da superfície e destruição idempotente.

## Limites atuais

Esta entrega é uma fronteira de integração e uma máquina de estados testável. Ela **não**:
- chama `SDL_Init` ou `SDL_Quit`;
- cria contexto EGL/OpenGL;
- envia eventos diretamente à fila SDL;
- inicializa JVM ou LWJGL;
- renderiza o Minecraft.

Nenhum `Sdl3EventTarget` concreto é instalado ainda. O botão JOGAR deve permanecer desativado.

## Próxima implementação

1. Portar o glue Java SDL modificado do commit upstream fixado do Amethyst, mantendo apenas as partes necessárias e substituindo dependências Pojav por interfaces do LunarHavenX.
2. Ligar a superfície atual ao ciclo SDL sem criar duas superfícies concorrentes.
3. Implementar a tradução de eventos Android para SDL, incluindo down/up, pointer id, coordenadas, mouse relativo, scroll e gamepad.
4. Adicionar testes instrumentados de pause/resume, perda de foco, rotação/recriação e encerramento.
5. Só então implementar o alvo nativo SDL/LWJGL e validar a criação do contexto gráfico em aparelho físico.

## Critério de conclusão

A etapa só será considerada concluída quando o SDL receber a superfície Android e os eventos reais em dispositivo físico, sobreviver a pause/resume e destruir os recursos sem vazamento. Compilar o adapter Kotlin ou empacotar `libSDL3.so` não é evidência suficiente.


## Host SDL3 Windows independente

O cliente Windows possui seu próprio host nativo em `LunarHavenX-Windows/native-host`, compilado separadamente do host Android. Ele usa SDL 3.4.12 no commit upstream fixado `f87239e71e42da91ca317a12eefb82cfbf3393eb`, inicializa vídeo, abre uma janela fullscreen com contexto OpenGL desktop, processa eventos, troca buffers e encerra liberando contexto, janela e SDL. O modo `--self-test` valida as transições de estado e o ciclo SDL sem depender de uma sessão gráfica.

Os dois hosts compartilham o objetivo de inicialização e diagnóstico, mas não compartilham binários: Android usa SDL3 + OpenGL ES em `LunarHavenXSdlActivity`; Windows usa SDL3 + OpenGL desktop no executável próprio. Nenhum dos dois deve ser confundido com o renderer LWJGL2 do Minecraft. A tela azul de diagnóstico confirma apenas o caminho SDL/OpenGL e a troca de buffers.
