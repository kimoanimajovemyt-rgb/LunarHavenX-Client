# LunarHavenX — carregamento, HUD PvP e voz

## Telas de carregamento

### PC
O launcher desktop abre uma janela própria durante a preparação do Minecraft. Ela exibe a versão selecionada, progresso/mensagem e uma cor de destaque derivada da família da versão. A tela é desenhada em Swing e não baixa imagens, fontes ou texturas externas.

### Android
O script de preparação do app Android injeta uma camada Compose de carregamento enquanto o sistema de tarefas do launcher está ocupado. A camada usa componentes nativos, indicador de progresso e a identidade azul/ciano do LunarHavenX. Ela não adiciona resource packs.

## HUD PvP original

O módulo Fabric separado em `client-fabric-1.21.1` desenha um HUD textual/vetorial com:
- FPS;
- ping quando o jogador está conectado a um servidor;
- vida e armadura;
- coordenadas XYZ;
- tecla Shift Direito para ocultar/mostrar.

Não usa texturas, shaders, pacotes de recursos ou assets externos. O módulo atual é exclusivo para Fabric 1.21.1 e requer Fabric Loader + Fabric API + Java 21. Não é um HUD universal para todas as versões antigas, e ainda precisa ser integrado ao fluxo de instalação/execução do launcher antes de ser anunciado como parte ativada do jogo no PC e no Android.

## Simple Voice Chat — limites de compatibilidade

O Simple Voice Chat oficial exige o componente cliente e um componente servidor compatível. Em servidor Paper/Spigot, o servidor usa o plugin; o cliente Java precisa do mod correspondente. Em servidores Fabric, cliente e servidor usam o mod. <https://dev.modrepo.de/minecraft/voicechat/wiki/installation>

A documentação oficial declara que Android, ChromeOS e iOS não são sistemas suportados para executar o mod. Portanto:
- Não é correto declarar Simple Voice Chat funcional no launcher Android.
- O launcher Android não deve baixar ou ativar o mod automaticamente.
- No PC, a integração é possível para combinações suportadas de Minecraft/loader, mas ainda depende do servidor e da instalação do componente cliente.
- O módulo atual do LunarHavenX não inclui nem inicia o Simple Voice Chat.

A tabela oficial lista Fabric 1.21.1 como versão mantida para o Simple Voice Chat, e recomenda manter as versões do cliente e servidor na mesma família de compatibilidade. <https://dev.modrepo.de/minecraft/voicechat/wiki/supported_versions> <https://modrepo.de/minecraft/voicechat/wiki/compatibility>

## Meta de memória

256 MB pode ser uma meta experimental para o custo adicional de uma implementação de voz, mas não é um requisito oficial nem uma garantia. O consumo real depende de Minecraft, Java, áudio, codec, dispositivo, número de participantes e implementação. É necessário medir heap e memória nativa separadamente em PC e Android.

## Próximas etapas antes de anunciar como concluído

1. Compilar o launcher desktop e o APK Android.
2. Compilar o módulo Fabric e validar os nomes de métodos contra Minecraft 1.21.1.
3. Ligar o módulo PvP ao fluxo de instalação/execução do PC e avaliar o caminho de carregamento de mods do launcher Android sem expor uma seção de mods ao usuário.
4. Fazer teste em servidor real com componente de voz instalado.
5. Para Android, desenvolver uma implementação de áudio própria e compatível com o runtime mobile, ou deixar a voz indisponível nessa plataforma. Não prometer Simple Voice Chat oficial no Android.
