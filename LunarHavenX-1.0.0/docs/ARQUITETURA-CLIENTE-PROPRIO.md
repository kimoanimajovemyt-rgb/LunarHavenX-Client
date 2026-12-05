# Arquitetura do LunarHavenX Client próprio

## Decisão de produto

O LunarHavenX é um cliente próprio do Minecraft Java Edition, não um mod. O usuário instala o LunarHavenX, abre o launcher, autentica sua conta, escolhe uma versão e inicia o jogo diretamente pelo ambiente LunarHavenX.

Forge e Fabric são opcionais: podem ser instalados para executar modpacks ou mods compatíveis, mas o perfil básico LunarHavenX deve funcionar sem qualquer loader e sem exigir um JAR LunarHavenX dentro da pasta mods.

## Primeira implementação do LHX Client Core

Foi criado o módulo Gradle `client-core`, em Java 17 puro, sem dependência de Minecraft, Forge ou Fabric. Ele é a base compartilhada que os adaptadores de cada versão vão alimentar.

Implementado nesta primeira etapa:
- `PvpMetrics`: coleta local de CPS esquerdo/direito, teclas pressionadas, FPS e ping recebido do adaptador;
- `HudModule` e `HudModuleRegistry`: contrato e registro dos módulos nativos do HUD;
- `BuiltinHudModules`: catálogo inicial FPS, Ping, CPS, Teclas, Coordenadas, Armadura, Efeitos e Sessão;
- `ClientSettings`: preferências de HUD e estado dos módulos com validação;
- `ClientSettingsStore`: persistência atômica em `config/lunarhavenx/client.properties`;
- testes offline adicionados ao projeto de testes e workflow dedicado de CI.

**Limite desta etapa:** este núcleo ainda não desenha o HUD dentro do Minecraft e ainda não recebe eventos do jogo automaticamente. É necessário criar o adaptador nativo de runtime para cada versão e conectar renderização, input e dados reais. O código não exige que o jogador instale um mod separado; o objetivo é empacotá-lo como parte da distribuição do próprio cliente.

## Camadas da arquitetura

1. **LunarHavenX Launcher**
   - Interface, autenticação, catálogo de versões, downloads, instâncias e configurações.
   - Contas Microsoft, Ely.by/Yggdrasil e LunarHavenX; perfil offline apenas em contextos que aceitem esse modo.
   - Gerencia versões do Java e parâmetros de memória por instância.

2. **LHX Core**
   - Serviços independentes de plataforma: contas, perfil, skins, identidade, configurações, telemetria opcional e atualização.
   - APIs internas estáveis para Windows e Android.
   - Armazenamento seguro de tokens; nunca salvar senhas em texto puro.

3. **LunarHavenX Game Runtime**
   - Resolver a versão oficial escolhida e suas bibliotecas.
   - Preparar classpath, natives, assets e argumentos da JVM.
   - Iniciar o cliente Minecraft usando arquivos obtidos legalmente para a instalação do usuário.
   - No Windows, usar o runtime Java e as bibliotecas gráficas compatíveis com a versão.
   - No Android, integrar runtime Java e camada gráfica/LWJGL compatíveis; isso é um trabalho separado e ainda não está concluído.

4. **LHX Client Layer**
   - Recursos originais integrados ao próprio cliente: menu, HUD PvP, FPS, ping, teclas, cosméticos, skins e configurações.
   - Adaptadores por versão do Minecraft, sem assumir que uma única implementação funciona em todas as versões.
   - Os recursos básicos não podem depender de Forge/Fabric.

5. **Compatibilidade opcional**
   - Instalação opcional de Forge/Fabric e carregamento de mods de terceiros, quando suportados pela versão.
   - Os módulos atualmente chamados client-mod e client-fabric são protótipos/adaptadores; não representam o produto final nem podem ser anunciados como cliente independente.

6. **Serviços de conta e servidor**
   - Serviço LunarHavenX de autenticação e perfil.
   - Plugin opcional para servidores Paper, para sincronização de skins e identificação no TAB.
   - A skin só aparece em clientes/servidores que aceitem o método de textura configurado; o plugin não altera servidores remotos que não o instalarem.

## Fluxo esperado de inicialização

1. O usuário abre o LunarHavenX Launcher.
2. O launcher verifica atualizações e carrega o perfil de conta.
3. O usuário escolhe uma versão e uma instância.
4. O gerenciador obtém o manifesto e os arquivos oficiais necessários para essa versão.
5. O launcher instala/seleciona o Java e prepara bibliotecas, natives e assets.
6. O LHX Core prepara autenticação e perfil de jogo conforme o provedor.
7. O Game Runtime inicia o Minecraft.
8. A camada LHX Client carrega os recursos originais compatíveis com aquela versão.

## Distribuição e propriedade intelectual

- Não empacotar nem redistribuir JARs, assets, bibliotecas ou outros arquivos proprietários do Minecraft.
- Obter os arquivos oficiais por meio dos serviços oficiais e conforme os termos aplicáveis.
- Distribuir apenas código, recursos gráficos e componentes que o projeto tenha direito de distribuir.
- Não copiar código, marca, interface ou ativos de Lunar Client, Badlion, CMPACK, Zalith ou outros projetos.
- Manter avisos e licenças de bibliotecas de terceiros usadas legitimamente.

## Estado real do repositório

Já existem:
- Launcher desktop e núcleo de gerenciamento de versões.
- Aplicativo Android nativo independente em Kotlin/Compose.
- Protótipos de recursos de cliente em Forge 1.8.9 e Fabric 1.21.1.
- Serviço experimental de contas e skins.
- Plugin Paper inicial para identidade e sincronização de skin.

Ainda não existe um cliente independente completo:
- A camada LHX Client ainda está parcialmente dentro de protótipos de loader.
- A inicialização vanilla integrada ao cliente próprio precisa ser consolidada e validada.
- A engine Java/LWJGL para Android ainda não está concluída.
- O mesmo conjunto de recursos precisa ser migrado para uma arquitetura comum com adaptadores por versão.
- São necessários testes reais de login, download, inicialização, renderização, multiplayer e skins.

## Critério de aceitação da versão 1.0.0

A versão só poderá ser chamada de cliente próprio quando:
- Um perfil vanilla inicia sem Forge/Fabric e sem instalar um mod LunarHavenX.
- Os recursos principais do LHX aparecem no jogo através da camada própria do cliente.
- A seleção de versão, autenticação, download, atualização e inicialização são funcionais.
- O Windows é testado em máquina real.
- O Android possui runtime, renderização, controles e teste em aparelho real.
- A documentação informa claramente quais versões e plataformas foram realmente testadas.
