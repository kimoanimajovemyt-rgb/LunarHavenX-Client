# SDL3 Android host — integração nativa

## Incremento 0.3.0 — vínculo nativo verificável

O AAR fixado do Amethyst não contém Prefab nem headers SDL3, então não é possível usar find_package(SDL3 REQUIRED CONFIG) com esse artefato. O projeto agora usa um alvo CMake importado apontando para a biblioteca SDL3 extraída do AAR para a ABI em compilação.

O script scripts/download-pinned-sdl-aar.sh agora:

- baixa o AAR do commit upstream imutável e verifica tamanho, Git blob SHA e integridade ZIP;
- extrai as bibliotecas nativas de cada ABI para engine-bridge/build/sdl-aar/jniLibs/<ABI>/;
- falha se libSDL3.so estiver ausente em qualquer uma das quatro ABIs.

O CMake importa a biblioteca SDL3 correspondente a ANDROID_ABI e vincula lunarhavenx_engine diretamente a ela. A ponte JNI consulta SDL_GetVersion() pelo vínculo nativo e o teste instrumentado exige SDL 3.4.12 (3004012). O AAR original continua como dependência do aplicativo, preservando o empacotamento nativo e os arquivos de licença sem duplicar bibliotecas em dois módulos.

## O que esta etapa comprova

- O código nativo do LunarHavenX tem dependência de link explícita com SDL3, não apenas uma busca por símbolos via dlopen.
- A versão realmente carregada pode ser consultada antes de SDL_Init.
- A compilação falha cedo se o script não tiver preparado a biblioteca SDL3 da ABI solicitada.

## Limites que permanecem

Este incremento não chama SDL_Init ou SDL_Quit, não cria uma janela SDL, não inicia EGL/OpenGL, não encaminha eventos e não inicia JVM/LWJGL/Minecraft. A ponte Android ainda não está ligada ao ciclo de vida da SDLActivity e da superfície do jogo. O botão JOGAR deve permanecer bloqueado.

## Próxima implementação

1. Portar o host Java SDL 3.4.12 seletivamente, preservando o ciclo de vida Android sem copiar dependências específicas do Pojav.
2. Conectar a superfície Android existente ao backend SDL sem criar uma segunda superfície concorrente.
3. Implementar o alvo SDL que inicializa e encerra corretamente, tratando pause/resume e perda de foco.
4. Depois disso, encaminhar eventos reais e validar o contexto gráfico antes de integrar LWJGL/JVM.
