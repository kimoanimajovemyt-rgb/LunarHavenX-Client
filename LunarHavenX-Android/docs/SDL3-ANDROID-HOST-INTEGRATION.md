# SDL3 Android host — análise da ponte JNI

## Incremento 0.2.0

Este incremento reforça a ponte JNI própria antes de ligar o backend SDL:

- A ponte expõe se existe uma ANativeWindow anexada.
- Cada anexação e cada destruição efetiva incrementa um contador de geração, permitindo ao futuro renderer detectar substituições da superfície.
- A ponte consulta a disponibilidade de SDL_PushEvent, SDL_PollEvent e SDL_PumpEvents, além de SDL_Init/SDL_Quit.
- As sondas usam dlopen/dlsym e fecham o handle. Elas não inicializam SDL, não chamam a fila de eventos e não criam uma janela.

## Por que ainda não chamamos SDL_Init

A auditoria do upstream fixado AngelAuraMC/Amethyst-Android@9423d6054115767b56de7ed0b83ed18fc1eba3c2 confirmou:

1. O fork inclui um host Java SDL 3.4.12 e headers SDL3 no diretório JNI.
2. O método SDLActivity.externalInitialize(...) depende de um Context global, de um SDLSurface e de uma ViewGroup.
3. O SDLSurface do fork chama classes específicas do Pojav, incluindo MinecraftGLSurface e Tools, e consulta preferências do launcher. Não é uma classe independente que possa ser adicionada ao projeto sem adaptação.
4. O AAR SDL usado pelo LunarHavenX contém bibliotecas nativas, mas não fornece essas classes Java (seu classes.jar é vazio).

Portanto, chamar SDL_Init isoladamente a partir da JNI atual não seria uma integração Android correta: o SDL Android precisa receber o contexto e acompanhar o ciclo de vida da Activity/superfície. Também não devemos criar uma segunda SurfaceView concorrente com MinecraftGameSurfaceView.

## Próximo passo de integração real

- Portar seletivamente o host Java SDL 3.4.12 para um pacote próprio do LunarHavenX.
- Substituir as dependências Pojav por uma interface host pequena, baseada na Activity atual e na Surface existente.
- Fazer o host coordenar criação, resize, pause/resume e destruição com a thread SDL.
- Implementar o adaptador de eventos com estruturas oficiais de SDL_Event; não fabricar layouts binários de eventos.
- Só então chamar SDL_Init, encaminhar eventos reais e testar a criação do contexto gráfico em aparelho físico.

## Limite desta entrega

O incremento 0.2.0 é uma melhoria verificável na ponte JNI e na detecção de capacidades. **Não** é ainda um host SDL funcional: não chama SDL_Init, não cria EGL/OpenGL, não envia eventos e não inicializa Minecraft/JVM. O botão JOGAR deve continuar desativado até a primeira tela gráfica ser validada.


A compilação deste incremento deve validar a correspondência dos novos métodos JNI nas quatro ABIs; a aprovação do CI ainda não foi presumida.
