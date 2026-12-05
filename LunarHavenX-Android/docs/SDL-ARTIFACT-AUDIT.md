# Auditoria do artefato SDL do Amethyst

## Artefato fixado

- Repositório: https://github.com/AngelAuraMC/Amethyst-Android
- Commit de origem: `9423d6054115767b56de7ed0b83ed18fc1eba3c2`
- Caminho upstream: `app_pojavlauncher/libs/SDL-release.aar`
- Git blob SHA upstream: `4b83457a47727cf4747e7da105f8614291670838`
- Tamanho: 4.064.412 bytes

O conteúdo do AAR foi inspecionado pelo diretório ZIP. Para evitar versionar um binário de 4 MB, o repositório contém um script que baixa o artefato do commit imutável e verifica tamanho, Git blob SHA e integridade ZIP antes de colocá-lo em `app/libs/SDL-release.aar`. Esse caminho é ignorado pelo Git. O módulo `app` declara o AAR como dependência local; o CI faz o download antes de compilar.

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

O módulo Android de aplicativo consome o AAR local e o empacotador Android seleciona os diretórios `jni/<ABI>` conforme a arquitetura do APK. O teste instrumentado verifica o carregamento do SDL3 e os símbolos `SDL_Init`/`SDL_Quit` no emulador x86_64; uma etapa de CI verifica a presença de `libSDL3.so` nos APKs das quatro ABIs. Os dois arquivos de licença ficam em `assets/licenses/` dentro do AAR e são preservados como assets do aplicativo.

O host Java SDL do Amethyst não pode ser copiado diretamente: no commit fixado, ele depende de classes e estado específicos como `MainActivity`, `MinecraftGLSurface` e `SDLActivity.externalInitialize()`. O fork não funciona como uma Activity SDL genérica.

## CI validado

A execução GitHub Actions `47571252858` (workflow **Build LunarHavenX Android (standalone)**, run #220) terminou com sucesso no commit `1c743512d42be179025d8d3d94f3dec580325a45`.

Etapas relevantes concluídas:
1. Download do AAR fixado e verificação de integridade.
2. Compilação dos APKs Android debug.
3. Verificação da biblioteca JNI própria por ABI.
4. Teste Android Keystore em emulador API 35.
5. Verificação dos APKs gerados por arquitetura.
6. Verificação de `libSDL3.so` nas quatro ABIs.
7. Publicação dos APKs debug e relatórios de teste.

Esse resultado confirma o empacotamento e as verificações automatizadas; não confirma a inicialização do SDL como host de jogo, a inicialização da JVM ou a renderização do Minecraft.

## Próxima implementação segura

1. Portar seletivamente o host Java SDL, removendo dependências diretas de classes do Amethyst e preservando o ciclo de vida da Activity e da Surface.
2. Implementar um adaptador concreto para o contrato `MinecraftEngineEventSink`, encaminhando toque, mouse, teclado e gamepad ao backend SDL/LWJGL.
3. Validar pausa, retomada, perda de foco, recriação/destruição da Surface e encaminhamento de eventos em testes instrumentados.
4. Só depois conectar o renderer LWJGL/OpenGL e o bootstrap JVM.

## Estado atual

- A ponte JNI do LunarHavenX continua apenas detectando a presença do SDL3, sem inicializá-lo.
- O AAR SDL é baixado e empacotado durante o build, mas não é versionado como binário no Git.
- O CI confirmou o AAR e `libSDL3.so` nos APKs das quatro ABIs.
- O host Java SDL independente ainda não foi portado.
- JVM bootstrap funcional, renderer LWJGL e renderização Minecraft continuam ausentes.
- O botão JOGAR permanece desativado.
