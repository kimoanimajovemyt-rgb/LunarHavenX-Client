# LunarHavenX Client — host nativo Windows

O cliente Windows possui um host SDL3 próprio, separado do aplicativo Android. Ele não é um mod Forge.

## Host SDL3

- SDL 3.4.12 fixado no commit upstream `f87239e71e42da91ca317a12eefb82cfbf3393eb`.
- Inicialização do subsistema de vídeo SDL3.
- Janela fullscreen com contexto OpenGL desktop 2.1.
- Loop de eventos SDL3, encerramento por ESC ou evento de saída.
- Limpeza ordenada de contexto, janela e SDL.
- Estado de ciclo de vida: NOT_STARTED, STARTING, WINDOW_READY, STOPPING, STOPPED e FAILED.
- Modo `--self-test` para validar inicialização/encerramento do SDL sem exigir uma sessão gráfica.

## Compilar

Com CMake 3.24+, Visual Studio C++ e conexão para obter a revisão SDL3 fixada:

```powershell
cmake -S native-host -B native-host/build -A x64
cmake --build native-host/build --config Release
ctest --test-dir native-host/build -C Release --output-on-failure
```

Executar `LunarHavenX-SDLHost.exe` abre o host fullscreen. Pressione ESC para sair. O modo de diagnóstico automatizado é `LunarHavenX-SDLHost.exe --self-test`.

Este host valida a janela e a troca de buffers; ele ainda não é o renderer LWJGL2 do Minecraft 1.8.9. A integração do jogo Java será uma etapa separada.
