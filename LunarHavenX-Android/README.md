# LunarHavenX Client — Android independente

Este diretório contém o novo aplicativo Android nativo do LunarHavenX. Ele é um projeto separado, escrito em Kotlin e Jetpack Compose, e **não usa o Zalith Launcher como dependência nem como código-base de compilação**.

## Estado desta primeira etapa

- Aplicativo Android próprio, com identificador `com.lunarhavenx.android`.
- Interface inicial LunarHavenX com navegação Início, Versões, Contas e Ajustes.
- Consulta do manifesto oficial do Minecraft para listar versões release recentes.
- Workflow próprio que compila um APK debug sem baixar ou inicializar submódulos.
- Tela de controles com detecção de gamepads/joysticks Android, leitura de botões e eixos analógicos e mapeamento inicial.
- MinSdk 26 e toolchain Java 17.

## O que ainda não está pronto

Esta primeira etapa é a fundação visual e de projeto, não um launcher de Minecraft funcional completo. Ainda precisam ser desenvolvidos e testados:

1. Download e instalação completos de versões, bibliotecas, assets e runtimes Java.
2. Motor de execução do Minecraft Java para Android, incluindo integração gráfica/LWJGL e bibliotecas nativas compatíveis.
3. Autenticação OAuth Microsoft e provedores Ely.by/Yggdrasil e LunarHavenX, sem copiar tokens de outro dispositivo.
4. Conectar a camada de entrada de gamepad ao motor do Minecraft; a tela atual valida eventos Android, mas ainda não movimenta o personagem.
5. Controles touch configuráveis, perfis de desempenho e gerenciamento de instâncias.
6. Testes reais em ARM64 e ARMv7; a etapa inicial ainda não incorpora binários nativos do jogo.

O botão de iniciar jogo permanece indisponível até que o motor seja integrado. Não instale esta build esperando que ela já consiga entrar em um mundo ou servidor.

## Compilação

O workflow `.github/workflows/build-launcher-android.yml` compila este projeto com Gradle 8.9 e Android SDK 35. O APK é publicado como artefato debug do GitHub Actions.

## Licenças

O projeto Android novo é separado da implementação antiga. Qualquer biblioteca ou motor de terceiros que venha a ser incorporado deverá ter sua licença, avisos e obrigações preservados. Não serão copiados componentes proprietários de outros launchers.

## Build atual

O workflow de Android compila exclusivamente `LunarHavenX-Android/` e faz checkout com `submodules: false`; o ponteiro antigo do Zalith foi removido da branch ativa.

## Motor de execução Java para Android

O plano de integração otimizada do runtime Java, instalador de versões, LWJGL/renderização, controles e critérios de teste está em [`docs/ANDROID-MOTOR-EXECUCAO.md`](docs/ANDROID-MOTOR-EXECUCAO.md). Esse documento é um plano técnico: o motor ainda não está integrado e esta build ainda não inicia Minecraft Java.
