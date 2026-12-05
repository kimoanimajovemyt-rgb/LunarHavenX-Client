# LunarHavenX — suporte a várias versões

## Objetivo

Manter o Minecraft Java 1.8.9 para PvP clássico e adicionar suporte moderno sem tentar carregar um único mod em versões incompatíveis. Cada família do Minecraft possui APIs, Java mínimo e carregadores próprios.

## Estrutura atual

| Módulo | Plataforma | Estado |
| --- | --- | --- |
| `client-mod/` | Forge 1.8.9, Java 8 | Base existente; preservar compatibilidade |
| `client-fabric-1.21.1/` | Fabric 1.21.1, Java 21 | Primeiro adaptador moderno; HUD inicial e CI adicionados |
| `launcher-core/` | Launcher desktop | Inicialização atual focada em 1.8.9 |
| `launcher-android/` | Android | Derivado do Zalith Launcher; build debug precisa ser validado |

## Primeiro incremento moderno

O módulo Fabric 1.21.1 é independente do projeto Forge 1.8.9. Inclui:
- carregamento como mod client-side Fabric;
- HUD LunarHavenX simples;
- atalho SHIFT DIREITO para mostrar/ocultar o HUD;
- strings em português brasileiro e inglês;
- workflow separado para compilar e publicar o JAR como artefato.

O primeiro build de CI precisa passar antes de considerar esse módulo compilável. O JAR ainda precisa ser testado dentro do Minecraft 1.21.1 com Fabric Loader e Fabric API compatíveis.

## Próximas etapas

1. Fazer o build Fabric 1.21.1 passar e testar em jogo.
2. Migrar recursos do cliente antigo para módulos equivalentes modernos: editor de HUD, keystrokes, CPS, coordenadas, status, perfis e configurações.
3. Criar adaptadores por carregador/linha de versão (Fabric e NeoForge quando aplicável), sem compartilhar classes que dependam de APIs específicas do Minecraft.
4. Evoluir o launcher para catálogo de versões, instâncias isoladas, seleção de carregador e requisitos de Java por versão.
5. Unificar configurações e preferências em uma camada comum, mantendo implementações específicas em cada módulo.
6. Testar separadamente Windows, Android, GPU/renderizador, login, instalação e inicialização do jogo.

## Compatibilidade honesta

"Versões recentes" não significa que um JAR Fabric 1.21.1 funcione em todas as versões atuais. O módulo acima mira especificamente Minecraft 1.21.1. Cada outra versão ou carregador precisará de adaptação, dependências e testes próprios. O cliente Forge 1.8.9 continua separado.

## Licenças e identidade

Usar recursos e código originais do LunarHavenX. Não copiar código, assets, marcas ou serviços proprietários do Lunar Client, Badlion Client ou CMPack Client. Preservar as licenças e avisos dos projetos de terceiros que forem usados como dependências ou base.
