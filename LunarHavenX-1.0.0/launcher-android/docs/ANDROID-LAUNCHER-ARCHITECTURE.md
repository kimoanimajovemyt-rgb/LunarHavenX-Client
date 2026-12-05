# LunarHavenX Android — arquitetura do launcher próprio

## Objetivo

Evoluir o aplicativo Android para um launcher LunarHavenX com interface e fluxos próprios, compartilhando contratos de dados e serviços com o LunarHavenX PC. O aplicativo não deve depender das telas do launcher upstream para navegação, seleção de instâncias, contas ou importação.

## Regra de migração

Não remover o motor de execução Minecraft Java, bibliotecas nativas, gerenciamento de arquivos, renderização, controles de toque ou código de compatibilidade antes de existir uma implementação substituta testada. A substituição é incremental: primeiro serviços e contratos; depois telas próprias; por último remover dependências visuais upstream. Manter GPL-3.0 e avisos aplicáveis ao código derivado.

## Módulos propostos

- `launcher-domain`: modelos independentes de UI: GameInstance, GameVersion, LoaderProfile, AccountProfile, ImportManifest.
- `launcher-data`: repositórios de instâncias, preferências e metadados; armazenamento seguro de credenciais Android.
- `launcher-import`: leitura e validação de pacotes .lhxpack, ZIP de instâncias e manifestos exportados.
- `launcher-auth`: adaptadores OAuth Microsoft, Ely.by/Yggdrasil e LunarHavenX. Nunca importar tokens ou senhas em pacotes.
- `launcher-runtime-android`: ponte para o runtime Java/LWJGL e bibliotecas nativas por ABI.
- `launcher-ui-android`: interface Compose LunarHavenX, navegação, seletor de instância, contas e configurações.
- `launcher-touch`: perfis de controles touch configuráveis.

## Fluxos de produto

### Início
Selecionar instância, visualizar versão do Minecraft e loader, escolher conta, ajustar memória e iniciar jogo.

### Instâncias
Listar instalações locais; filtrar por Vanilla/Fabric/Forge/NeoForge; importar arquivo; validar bibliotecas, assets, natives e compatibilidade Android; mostrar claramente itens ausentes ou incompatíveis. Não prometer que módulos Windows/macOS ou componentes proprietários de outro launcher executem no Android.

### Importar do PC
Aceitar .lhxpack, arquivos exportados e ZIPs suportados. O importador deve:
1. validar tamanho e SHA-256 antes de extrair;
2. rejeitar caminhos absolutos, `..`, links simbólicos e arquivos fora do destino;
3. extrair em diretório temporário e só então finalizar a importação;
4. validar manifest/version/loader e listar dependências ausentes;
5. nunca importar credenciais, tokens OAuth, cookies ou segredos;
6. preservar a instalação existente em caso de erro.

### Contas
Adicionar contas por autenticação interativa no Android. Guardar tokens no Android Keystore; não armazenar senhas em texto simples. Offline apenas quando o modo/servidor permitir.

## Compatibilidade de importação

- LunarHavenX PC: suportar o formato .lhxpack e exportador oficial.
- Vanilla/Fabric/Forge/NeoForge: importar apenas estruturas reconhecidas e compatíveis com runtime Android.
- Lunar Client, Badlion e CMPack: permitir importar instâncias/arquivos de Minecraft e configurações exportáveis pelo usuário; não copiar nem executar módulos proprietários, binários desktop ou arquivos protegidos desses produtos.
- O nome da origem é metadado informativo, não garantia de compatibilidade.

## Requisitos de qualidade

- Testes unitários para parser/validador e testes de segurança de arquivo.
- Testes instrumentados para navegação, importação cancelada e persistência.
- Matriz CI ARMv7 e ARM64 independente.
- Testar instalação, login, importação e inicialização real em dispositivos físicos antes de release.
- Métricas de tamanho e tempo de inicialização; otimização sem remover recursos essenciais.

## Estado

Este documento define a arquitetura-alvo. A branch ainda contém uma aplicação Android derivada do ZalithLauncher como base de runtime. A arquitetura própria só deve ser declarada implementada quando os módulos, telas, importador, autenticação e testes estiverem no código e validados.