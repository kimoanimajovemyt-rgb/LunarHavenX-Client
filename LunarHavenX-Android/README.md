# LunarHavenX Client — Android independente

Este diretório contém o aplicativo Android nativo do LunarHavenX. Ele é um projeto separado, escrito em Kotlin e Jetpack Compose, e **não usa o Zalith Launcher como dependência nem como código-base de compilação**.

## Política PvP e referências

O LunarHavenX segue a política normativa [docs/PVP-FAIR-PLAY.md](../docs/PVP-FAIR-PLAY.md). O jogador deve vencer pela própria habilidade: não haverá autoclicker, macros de combate, aim assist, reach, hitboxes alteradas, alteração de knockback/dano/cooldowns, X-ray, radar oculto ou bypass de anticheat.

As referências de produto escolhidas são Lunar Client, Badlion Client e CMPACK Client. Elas inspiram apenas categorias de funcionalidades e experiência PvP; o LunarHavenX mantém implementação, código, identidade visual e recursos originais, sem copiar componentes proprietários.

HUD, FPS, personalização, cosméticos locais, desempenho e controles são permitidos quando não revelam informação oculta nem modificam mecânicas do servidor. As mesmas regras valem para Windows, Android e o perfil Java 1.8.9.

## Identidade e compatibilidade

O LunarHavenX Android é planejado como um cliente/launcher independente de **Minecraft Java Edition**. Ele não incorpora Geyser, Floodgate, ponte Bedrock ↔ Java, emulação de protocolo Bedrock ou proxy de conexão. O jogo conecta diretamente a servidores Java pelo protocolo da versão Java selecionada.

O perfil mobile inspirado no Bedrock aproveita apenas ideias de usabilidade: HUD de toque configurável, multitoque, sensibilidade, FOV e organização dos controles. Ele não converte o jogo para Bedrock nem importa regras de combate Bedrock.

## Estado desta primeira etapa

- Aplicativo Android próprio, com identificador `com.lunarhavenx.android`.
- Interface inicial LunarHavenX com navegação Início, Versões, Contas e Ajustes.
- Consulta do manifesto oficial do Minecraft para listar versões release recentes.
- Workflow próprio que compila um APK debug sem baixar ou inicializar submódulos.
- Tela de controles com detecção de gamepads/joysticks Android, leitura de botões e eixos analógicos e mapeamento inicial.
- MinSdk 26 e toolchain Java 17.

## O que ainda não está pronto

Esta primeira etapa é a fundação visual e de projeto, não um launcher de Minecraft funcional completo. Ainda precisam ser desenvolvidos e testados:

1. Finalizar e testar o instalador de versões, bibliotecas e assets (a implementação inicial já baixa os arquivos oficiais; falta validação ponta a ponta e tratamento completo de regras/plataformas).
2. Motor de execução do Minecraft Java para Android, incluindo integração gráfica/LWJGL e bibliotecas nativas compatíveis.
3. Autenticação OAuth Microsoft e provedores Ely.by/Yggdrasil e LunarHavenX, sem copiar tokens de outro dispositivo.
4. Conectar a camada de entrada de gamepad ao motor do Minecraft; a tela atual valida eventos Android, mas ainda não movimenta o personagem.
5. Conectar ao motor Java o perfil touch já configurável no app: layouts clássico/dividido/compacto, tamanhos do analógico e botões, opacidade, sensibilidade horizontal/vertical, FOV, inversão do eixo vertical e botões visíveis. A tela salva preferências localmente e mostra uma prévia visual; ainda não envia entradas ao jogo.
6. Perfis de entrada para toque, gamepad e teclado/mouse, com prevenção de entradas duplicadas.
7. Testes reais em ARM64 e ARMv7; a etapa inicial ainda não incorpora binários nativos do jogo.

O botão de iniciar jogo permanece indisponível até que o motor seja integrado. Não instale esta build esperando que ela já consiga entrar em um mundo ou servidor.

## Sistema de contas Android

A arquitetura de contas, os tipos de acesso Minecraft, as limitações Mojang/Legacy, o perfil offline, os provedores Microsoft e Yggdrasil compatíveis, a conta central LunarHavenX e os requisitos de segurança estão documentados em [`docs/ANDROID-CONTAS.md`](../docs/ANDROID-CONTAS.md). A tela Contas identifica essas categorias, mas nenhum login remoto está ativo ainda; não inserir senhas ou tokens nesta versão.

## Perfil de controles Java Mobile

O perfil Java Mobile já tem uma tela de configuração no aplicativo, com prévia e salvamento local. O desenho funcional, estado e critérios de aceitação estão em [`docs/ANDROID-PERFIL-BEDROCK-MOBILE.md`](../docs/ANDROID-PERFIL-BEDROCK-MOBILE.md). Apesar do nome histórico do documento, o perfil é Java-only: nenhuma ponte Bedrock será incluída.

O perfil também adota requisitos de interação observados nas notas oficiais Bedrock 27.0.20 (2 dez. 2026): liberar botões em UP/CANCEL e ao ocultar HUD/perder foco, resposta contínua dos sliders, entrada Use sem atraso artificial herdado e separação visual entre cooldown de uso e cooldown de ataque quando os dados Java estiverem disponíveis. Isso não remove cooldowns do jogo. A fundação MobileTouchInputState já rastreia ponteiros e limpa ações ao ocultar o HUD, mas ainda não está ligada aos controles jogáveis.

O perfil não altera alcance, hitboxes, velocidade, knockback, cooldowns, dano, temporização de ataques, pacotes de combate ou validação anticheat. A referência ao Bedrock é limitada à ergonomia dos controles e da HUD.

## Compilação

O workflow `.github/workflows/build-launcher-android.yml` compila este projeto com Gradle 8.9 e Android SDK 35. O APK é publicado como artefato debug do GitHub Actions.

## Licenças

O projeto Android novo é separado da implementação antiga. Qualquer biblioteca ou motor de terceiros que venha a ser incorporado deverá ter sua licença, avisos e obrigações preservados. Não serão copiados componentes proprietários de outros launchers.

## Build atual

O workflow de Android compila exclusivamente `LunarHavenX-Android/` e faz checkout com `submodules: false`; o ponteiro antigo do Zalith foi removido da branch ativa.

## Motor de execução Java para Android

O plano de integração otimizada do runtime Java, instalador de versões, LWJGL/renderização, controles e critérios de teste está em [`docs/ANDROID-MOTOR-EXECUCAO.md`](../docs/ANDROID-MOTOR-EXECUCAO.md). Esse documento é um plano técnico: o motor ainda não está integrado e esta build ainda não inicia Minecraft Java.
