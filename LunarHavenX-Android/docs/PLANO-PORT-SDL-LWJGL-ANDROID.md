# Plano de portabilidade SDL/LWJGL para Android

## Objetivo desta etapa

Preparar a integração seletiva do renderer do Amethyst no LunarHavenX, mantendo o launcher Android/Kotlin independente. O primeiro alvo é Minecraft Java 1.8.9 em Android ARM64 (arm64-v8a). Este documento registra a auditoria da fonte fixada e impede que bibliotecas nativas incompatíveis sejam adicionadas ao APK.

## Fonte auditada

- Repositório: https://github.com/AngelAuraMC/Amethyst-Android
- Commit fixado: 9423d6054115767b56de7ed0b83ed18fc1eba3c2
- O upstream declara LGPL-3.0 no repositório, mas dependências e arquivos específicos podem ter licenças distintas. A revisão deve ser feita por componente e por arquivo antes de redistribuir código ou binários.
- A integração não deve importar o aplicativo Amethyst inteiro como subprojeto Gradle: o upstream usa Gradle 9.6.1, AGP 9.3.1, compileSdk 37 e NDK 27.3.13750724; o LunarHavenX usa Gradle 8.9, AGP 8.7.3, compileSdk 35 e NDK 27.2.12479018.

## Componentes identificados

| Componente | Evidência no upstream fixado | Estratégia no LunarHavenX |
|---|---|---|
| Bootstrap JVM | app_pojavlauncher/src/main/jni/Android.mk compila pojavexec, incluindo jre_launcher.c e hooks | Portar seletivamente o bootstrap e revisar o cabeçalho/licença de cada fonte antes de compilar |
| SDL Android | SDL-release.aar rastreado, fontes Java em org.libsdl.app e declaração de submódulo SDL no .gitmodules; a árvore Git do commit fixado não expõe gitlink SDL correspondente | AAR rastreado foi identificado, mas não será copiado ao LunarHavenX até auditar seu conteúdo, licenças e ABI; obter fonte SDL reproduzível para build NDK |
| SDL2 compatibility | Submódulo sdl2-compat declarado no .gitmodules | Incluir somente se a combinação escolhida de LWJGL/Minecraft exigir a API SDL2 |
| LWJGL | Fontes modificadas em jre_lwjgl3glfw/lwjgl-3.3.3 e lwjgl-3.4.1; upstream gera JARs mesclados | Escolher uma versão compatível com o jogo e manter JARs Java separados dos binários nativos |
| LWJGL natives | Upstream contém AARs nativos separados para LWJGL 3.3.3 e 3.4.1 | Recompilar/validar por ABI; nunca assumir que o AAR contém apenas ARM64 ou que corresponde ao commit sem conferir conteúdo |
| MobileGlues | MobileGlues-release.aar e dependência externa MobileGlues | Tratar como renderer/driver opcional separado; verificar licença, APIs Android e ABI antes de integrar |
| Compatibilidade OpenGL | Fontes em app_pojavlauncher/src/main/jni/ctxbridges e componentes de driver | Portar apenas o backend necessário; manter EGL/OpenGL fora do launcher até passar testes em dispositivo |
| Áudio | Dependências OpenAL/Oboe listadas pelo upstream | Integrar depois do primeiro frame renderizado; não bloquear o primeiro protótipo visual |

## Compatibilidade com Minecraft 1.8.9

Minecraft 1.8.9 é uma versão da geração LWJGL 2. Não basta incluir LWJGL 3: é necessária a camada de compatibilidade LWJGL2→LWJGL3 usada pelo ecossistema Android, incluindo o componente LWJGLX correspondente. Antes de escolher o renderer, verificar no JSON oficial da versão as bibliotecas/natives esperadas e construir uma matriz de símbolos/API usados pelo cliente 1.8.9.

Não usar natives Linux desktop no Android. A resolução de bibliotecas deve selecionar somente artefatos Android compatíveis com a ABI e validar hash/tamanho antes do carregamento.

## Sequência de implementação

1. **Licenças e proveniência:** registrar commit de cada submódulo, licença de cada componente e avisos exigidos. Não reutilizar keystores, credenciais, AARs sem origem comprovada ou assets proprietários do Minecraft.
2. **SDL host:** criar um módulo Android de integração SDL com ciclo de vida da Activity/Surface. O host deve receber a superfície nativa gerenciada pelo MinecraftGameSurfaceView, sem criar uma segunda superfície concorrente.
3. **Eventos:** mapear touch, teclado, mouse e gamepad para os eventos SDL/LWJGL. Preservar coordenadas, escala, foco, pressionamento/soltura e rolagem; não introduzir macros ou automação de PvP.
4. **LWJGL Java:** selecionar a versão compatível e gerar os JARs Android modificados de forma reprodutível.
5. **Natives ARM64:** compilar SDL, LWJGL e dependências nativas para arm64-v8a; validar dependências ELF, símbolos JNI e alinhamento de ABI.
6. **OpenGL:** inicializar EGL/contexto no ciclo de vida correto da superfície e validar criação, resize e destruição sem vazamento de ANativeWindow.
7. **Bootstrap:** só depois ligar libpojavexec.so e validar a assinatura JNI exata. Montar classpath/argumentos com os metadados oficiais do Minecraft e manter o token em memória, sem logs.
8. **Teste físico:** primeiro abrir uma tela de teste GL; depois inicializar JVM; por último abrir o menu de Minecraft 1.8.9 em aparelho ARM64 real.

## Critérios de aceite

- O módulo SDL recebe e perde a superfície corretamente durante pausa, retomada e rotação.
- Touch, teclado, mouse e gamepad chegam ao backend com eventos de pressionar e soltar.
- A biblioteca nativa e todas as dependências carregadas são arm64-v8a, com símbolos e licenças verificados.
- O teste GL exibe frames em aparelho ARM64 físico.
- Minecraft 1.8.9 alcança o menu principal em aparelho físico antes de habilitar o botão JOGAR.
- Nenhum recurso de cheat, bypass de anticheat, ESP, reach, aim-assist ou macro é adicionado.

## Estado desta etapa

**Auditoria de arquitetura e sonda SDL3 concluídas; portabilidade ainda não integrada.** A ponte JNI própria e o host MinecraftGameSurfaceView são preparação, não um renderer. A etapa atual não adiciona AARs ou bibliotecas nativas do Amethyst ao APK e não habilita JOGAR. O próximo incremento de código deve ser o módulo SDL host e os testes de ciclo de vida/eventos, após fechar a proveniência/licença do submódulo SDL.


## Verificação adicional da fonte SDL no commit fixado

Na revisão do commit `9423d6054115767b56de7ed0b83ed18fc1eba3c2`, o arquivo `.gitmodules` declara os caminhos `app_pojavlauncher/src/main/jni/SDL` e `app_pojavlauncher/src/main/jni/sdl2-compat`, mas a árvore Git consultada não contém gitlinks para esses caminhos. O snapshot contém `app_pojavlauncher/libs/SDL-release.aar`, headers SDL3 e classes Java `org.libsdl.app`, então há material de integração no upstream, mas a fonte SDL completa não está disponível como submódulo nesse commit.

**Decisão:** não criar um submódulo SDL com branch móvel nem adicionar o AAR do upstream sem auditoria. O JNI do LunarHavenX agora possui uma sonda de disponibilidade SDL3 (`dlopen` + verificação dos símbolos `SDL_Init`/`SDL_Quit`), sem inicializar SDL. Isso permite detectar a biblioteca quando ela for empacotada, mas não substitui a integração do `SDLActivity`, ciclo de vida Android, superfície e eventos. O próximo passo é auditar o AAR rastreado e obter fonte SDL reproduzível para build NDK.

## Verificação do CI antes da próxima alteração de código

A execução `47569853175` (commit `5746e9bbfb1b64d08e5f0e7fb37897caba7af50f`) foi consultada enquanto ainda estava `pending`; a API de jobs retornou uma lista vazia nesse momento. Nenhuma aprovação de compilação deve ser inferida desse estado. A próxima alteração de código deve ocorrer após o workflow iniciar e seus jobs fornecerem resultados verificáveis.
