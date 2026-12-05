# LunarHavenX Android — plano do motor Java

Status: **implementação parcial; o motor ainda não inicia o Minecraft**.

Este documento define a integração do motor de Minecraft Java no aplicativo Android independente LunarHavenX. A interface atual não deve anunciar que consegue iniciar o jogo até que as etapas abaixo estejam implementadas e testadas.

## Referências técnicas

- PojavLauncher / TeamPojavLauncher: https://github.com/TeamPojavLauncher/PojavLauncher
- Zalith Launcher 2: https://github.com/ZalithLauncher/ZalithLauncher2
- Amethyst (sucessor indicado pelo projeto PojavLauncher original): https://github.com/AngelAuraMC/Amethyst-Android

Usaremos esses projetos como referências de arquitetura e componentes de código aberto, não como autorização para copiar arquivos sem auditoria. Antes de portar qualquer arquivo, registrar repositório de origem, commit/tag, caminho, licença, copyright e alterações locais. Preservar avisos e disponibilizar o código-fonte correspondente quando a licença exigir. A licença varia por componente: não presumir que todo o conjunto usa a mesma licença.

## Arquitetura alvo

1. **LHX Runtime Manager**
   - Detectar ABI Android (prioridade inicial: arm64-v8a).
   - Selecionar runtime Java compatível com a versão do Minecraft.
   - Baixar sob demanda; não empacotar todos os JREs dentro do APK.
   - Verificar integridade por hash, extrair com segurança e manter cache por versão.
2. **LHX Game Installer**
   - Ler o manifesto oficial de versões.
   - Instalar JSON da versão, client JAR, libraries, assets e natives necessários.
   - Respeitar regras de download e bibliotecas nativas por SO/arquitetura.
   - Não redistribuir JARs, assets ou bibliotecas proprietárias do Minecraft no APK.
3. **LHX Launch Service**
   - Montar classpath, argumentos JVM e argumentos do jogo a partir dos metadados instalados.
   - Executar em serviço Android apropriado, registrar stdout/stderr e tratar cancelamento/saída.
   - Usar autenticação oficial OAuth Microsoft para contas Microsoft; nunca solicitar senha Microsoft diretamente.
4. **LHX Graphics Bridge**
   - Integrar LWJGL/GLFW adaptado ao Android e um renderizador compatível.
   - Isolar renderizadores por interface para permitir testes e substituição.
   - Não declarar suporte a uma GPU/renderizador sem teste real.
5. **LHX Input Layer**
   - Controles touch configuráveis, teclado, mouse e gamepad.
   - Ajuste de escala, sensibilidade e mapeamentos sem alterar arquivos do jogo.

## Plano de otimização

- APK enxuto: motor, JREs e componentes gráficos pesados são baixados quando necessários, com consentimento e indicação de tamanho.
- Primeiro alvo de execução: Android ARM64 (arm64-v8a); ARMv7 só após verificar suporte de todos os binários nativos. x86/x86_64 não devem ser anunciados como suportados só porque o Gradle gera splits.
- Instâncias isoladas: cada versão mantém suas libraries, natives, configurações e cache.
- Download resiliente: retomada, limite de concorrência configurável, validação de hash e limpeza de temporários.
- Memória: valor inicial conservador e ajustável, respeitando memória disponível e limites do Android; não prometer um valor fixo para todos os aparelhos.
- Gráficos: resolução interna configurável, limite de FPS, distância de renderização inicial conservadora e seleção de renderizador somente entre opções compatíveis.
- Energia/temperatura: evitar tarefas persistentes desnecessárias, permitir pausar downloads e avisar que desempenho pode cair por aquecimento.
- Diagnóstico: relatório local sem tokens, senhas ou dados pessoais.

## Marcos de entrega

- [x] Base de armazenamento seguro Android: cofre AES-256-GCM com chave Android Keystore, arquivo em diretório privado fora do backup e testes instrumentados adicionados. A execução desses testes ainda depende de dispositivo/emulador Android no CI.
- [ ] A. Runtime ARM64 instalado e validado com teste Java mínimo.
- [ ] B. Instalador baixa uma versão vanilla de fontes oficiais e valida todos os arquivos. (implementação inicial adicionada; falta validação de ponta a ponta no aparelho)
- [ ] C. Processo de jogo monta argumentos e inicia uma versão de teste sem interface gráfica, apenas para validar o runtime.
- [ ] D. Superfície gráfica Android/LWJGL abre e encerra sem travar o app.
- [ ] E. Minecraft vanilla inicia em aparelho físico ARM64.
- [ ] F. Login oficial, controles touch e multiplayer são testados.
- [ ] G. Testes de estabilidade, consumo de RAM, FPS, temperatura e bateria em aparelhos reais.
- [ ] H. Builds release, SBOM/avisos de licença e documentação de terceiros revisados.

## Critérios de aceite

Não marcar o motor como pronto por uma compilação Gradle isolada. A versão só será considerada jogável depois de instalar uma versão limpa, iniciar Minecraft vanilla em dispositivo físico suportado, abrir um mundo local, sair corretamente e repetir o teste após reiniciar o aplicativo.

## Estado atual

O módulo Android existente é uma interface Kotlin/Compose com consulta de versões. Ainda não contém runtime Java, integração gráfica Android/LWJGL, instalador completo, autenticação Microsoft funcional ou processo de execução do jogo. Portanto, o botão de iniciar deve continuar desativado até os marcos correspondentes serem concluídos.

## Implementação parcial — LHX Runtime Manager

A branch `dev/launcher` agora contém `JavaRuntimeManager.kt` e testes unitários para:

- Priorizar `arm64-v8a` quando o aparelho também anunciar ARMv7.
- Determinar a versão mínima de Java por família de versão, usando preferencialmente `javaVersion.majorVersion` do manifesto oficial.
- Reservar diretórios privados por ABI e versão principal do Java.
- Validar a presença do executável e os campos `JAVA_VERSION` e `OS_ARCH` do arquivo `release`.

**Limite desta entrega:** isto é detecção e validação local, não um runtime instalado. Ainda não há download, extração segura, verificação SHA-256 do pacote, teste de execução da JVM no Android nem teste físico ARM64. O marco A continua pendente até um runtime ARM64 real passar por um teste Java mínimo no aparelho.

## Implementação parcial — instalador e catálogo de runtimes Android

A branch `dev/launcher` agora contém `JavaRuntimePackageInstaller.kt`, `AndroidRuntimeCatalog.kt` e testes unitários. O instalador:

- Aceita pacotes ZIP e TAR.XZ com SHA-256 obrigatório.
- Restringe downloads a HTTPS e hosts aprovados para assets do GitHub, incluindo validação manual de redirecionamentos.
- Limita tamanho de download, tamanho extraído, quantidade de entradas e tamanho de arquivo individual.
- Bloqueia caminhos absolutos, traversal/ZIP Slip e links/tipos especiais em TAR.
- Extrai em diretório temporário privado e valida `release`, `bin/java`, versão Java e arquitetura antes de substituir uma instalação anterior.
- Mantém os runtimes dentro do armazenamento privado do aplicativo.

### Catálogo ARM64 inicial

Foram cadastrados pacotes Android ARM64 do projeto de builds OpenJDK usado pelo Amethyst, com os hashes SHA-256 publicados na página de releases:

| Java | Arquivo | SHA-256 |
|---|---|---|
| 17 | `jre17-android-arm64.tar.xz` | `e162c860fe05ee4a4e4af7606437419879f6c748386a7b09fa77d10db6a64091` |
| 21 | `jre21-android-arm64.tar.xz` | `8d41ec401ee59f7722df60ed991f81ad146e130452804bfdd8a05d3436f7bbfe` |
| 25 | `jre25-android-arm64.tar.xz` | `d3eb7afe2240c26728a1bb440502c5f18ac3883e932d202dd7f0c9bcbbce4c37` |

Fonte upstream: https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/tag/release

Os pacotes são baixados diretamente da fonte upstream no momento da instalação; não são incorporados ao APK. Os hashes estão fixados no código para impedir que um arquivo diferente seja instalado silenciosamente. A licença e os avisos de OpenJDK/terceiros ainda precisam ser revisados e incluídos na documentação de distribuição antes de qualquer lançamento público.

**O que ainda falta:** testes de compilação/CI, download real, extração real, validação do executável e execução de uma JVM mínima em dispositivo Android ARM64. A validação do arquivo `release` não prova, sozinha, que o binário consegue iniciar no aparelho. O marco A continua pendente até o teste físico passar.


## Implementação inicial — instalador de arquivos oficiais do Minecraft

A branch agora contém `MinecraftVersionInstaller.kt` e uma ação na tela inicial para instalar a versão selecionada. O instalador consulta o manifesto oficial, baixa o JSON da versão, o client JAR, bibliotecas Java comuns, o índice de assets e os objetos de assets. Quando os metadados fornecem tamanho e SHA-1, ambos são verificados; downloads usam HTTPS, hosts permitidos, diretórios privados, arquivos temporários e limites de tamanho.

**Limite importante:** os classificadores nativos desktop não são instalados como se fossem binários Android. Para 1.8.9, o pacote Java ARM64 8 também foi adicionado ao catálogo, com hash SHA-256 fixado. Isso prepara os arquivos e o runtime, mas não inicia o jogo.

**Ainda pendente para jogar 1.8.9:** integrar e auditar as bibliotecas nativas Android compatíveis com LWJGL 2, montar o classpath e argumentos JVM/jogo, conectar a superfície gráfica Android e validar login e entrada no jogo em aparelho físico. O botão Jogar permanece desativado até essa integração ser comprovada.
