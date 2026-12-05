# Plano Android e iOS — LunarHavenX independente

## Android

O aplicativo Android em \`LunarHavenX-Android/\` é nativo, escrito em Kotlin/Jetpack Compose e independente do Zalith Launcher. Não deve usar o Zalith como código-base, dependência obrigatória ou identidade visual.

### Estado atual
- App nativo com navegação Início, Versões, Contas e Ajustes.
- Consulta do manifesto oficial do Minecraft para listar versões release.
- Workflow de APK debug.
- MinSdk 26 e toolchain Java 17.
- O perfil offline salvo localmente é apenas metadado; ainda não autentica uma sessão do jogo.
- A tela de memória é diagnóstico Android, não reserva memória para o Minecraft.

### Trabalho necessário
1. Download/instalação de manifests, bibliotecas, assets e natives.
2. Runtime Java compatível com Android.
3. Renderização/LWJGL e tradução gráfica adequadas ao dispositivo.
4. Inicialização vanilla independente de Forge/Fabric.
5. OAuth Microsoft e provedores adicionais com armazenamento seguro de sessão.
6. Skin Manager, controles touch/gamepad e perfis reais de desempenho.
7. Testes separados por ABI; declarar uma ABI no Gradle não fornece automaticamente bibliotecas nativas para ela.

O botão de iniciar jogo deve permanecer indisponível até que o runtime, autenticação, downloads e renderização estejam integrados e testados.

## iOS/iPadOS

### Primeira entrega viável
Criar um app complementar Swift/SwiftUI para:
- entrar na conta LunarHavenX;
- gerenciar perfil, preferências e skins;
- consultar dispositivos/instâncias e estado da conta;
- preparar configurações que serão sincronizadas com os outros clientes.

### Cliente Java
Um cliente Java Edition completo no iOS é uma pesquisa de viabilidade separada. Exige avaliar runtime Java, restrições de execução/JIT, renderização Metal, APIs gráficas e regras de distribuição da Apple. Não existe implementação jogável no repositório neste momento. Não prometer APK equivalente no iOS, nem afirmar que um app complementar executa Minecraft Java.

## Regra de publicação

Um app complementar iOS não deve ser anunciado como cliente de jogo. A versão Java iOS só será considerada suportada após protótipo funcional, revisão de políticas, testes em hardware real e validação de desempenho.
