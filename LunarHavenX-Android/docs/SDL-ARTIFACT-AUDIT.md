# Auditoria do artefato SDL do Amethyst

## Artefato fixado

- Repositório: https://github.com/AngelAuraMC/Amethyst-Android
- Commit de origem: `9423d6054115767b56de7ed0b83ed18fc1eba3c2`
- Caminho upstream: `app_pojavlauncher/libs/SDL-release.aar`
- Git blob SHA upstream: `4b83457a47727cf4747e7da105f8614291670838`
- Tamanho: 4.064.412 bytes

O conteúdo do AAR foi inspecionado pelo diretório ZIP. O artefato ainda **não foi copiado para o LunarHavenX**: a tentativa de transferir o binário de 4 MB pela integração do GitHub falhou, então nenhuma dependência ou teste foi alterado nesta etapa.

## Conteúdo verificado

O AAR contém bibliotecas nativas SDL3 e SDL2-compat para quatro ABIs:

| ABI | SDL3 (bytes) | SDL2 (bytes) |
|---|---:|---:|
| arm64-v8a | 2.040.128 | 351.800 |
| armeabi-v7a | 1.310.804 | 173.052 |
| x86 | 2.321.476 | 1.299.512 |
| x86_64 | 2.288.880 | 1.364.488 |

Também contém:
- `assets/licenses/sdl3-zlib-license.txt`
- `assets/licenses/sdl2-compat-zlib-license.txt`
- `AndroidManifest.xml`
- `META-INF/com/android/build/gradle/aar-metadata.properties`
- `classes.jar` com 22 bytes (JAR vazio; não fornece as classes Java SDL).

Não foram encontrados arquivos Prefab no diretório do AAR. A conclusão é que esse AAR fornece bibliotecas nativas, mas não o host Android Java do SDL.

## Compatibilidade com o LunarHavenX

O módulo Android de aplicativo pode consumir um AAR local e o empacotador Android pode selecionar os diretórios `jni/<ABI>` conforme a arquitetura do APK. Porém, ainda precisamos validar o carregamento de cada biblioteca no APK resultante e manter as licenças incluídas.

O host Java SDL do Amethyst não pode ser copiado diretamente: no commit fixado, ele depende de classes e estado específicos como `MainActivity`, `MinecraftGLSurface` e `SDLActivity.externalInitialize()`. O fork não funciona como uma Activity SDL genérica.

## Próxima implementação segura

1. Transferir o AAR fixado para `app/libs` sem alterar seus bytes.
2. Adicioná-lo como dependência local do módulo de aplicativo (não do módulo de biblioteca `engine-bridge`).
3. Adicionar um teste instrumentado que confirme o carregamento de `libSDL3.so` e a presença dos símbolos `SDL_Init` e `SDL_Quit` em cada ABI suportada.
4. Portar seletivamente o host Java SDL, removendo dependências diretas de classes do Amethyst e preservando o ciclo de vida da Activity e da Surface.
5. Conectar eventos de toque, mouse, teclado e gamepad ao loop SDL/LWJGL; não basta encaminhar eventos para callbacks ainda sem implementação.

## Estado atual

- A ponte JNI do LunarHavenX continua apenas detectando a presença do SDL3, sem inicializá-lo.
- Nenhum binário SDL foi adicionado ao APK nesta etapa.
- JVM bootstrap, LWJGL renderer e renderização Minecraft continuam ausentes.
- O botão JOGAR permanece desativado.
