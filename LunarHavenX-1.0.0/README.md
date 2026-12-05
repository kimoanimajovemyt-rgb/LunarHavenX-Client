# LunarHavenX Client

Launcher e projeto de cliente Minecraft Java com identidade original LunarHavenX, para PC e Android.

## Experiência planejada

- Catálogo dinâmico de versões release vanilla da Mojang, de versões antigas às atuais.
- Minecraft vanilla como perfil padrão, sem obrigar o jogador a instalar modpacks, texturas, shaders ou mods de terceiros.
- Identidade LunarHavenX, banner e telas de carregamento temáticas.
- Contas e configurações de launcher conforme os provedores efetivamente configurados.
- Recursos PvP originais do cliente, por adaptadores específicos de versão: HUD, FPS, ping, vida, armadura, coordenadas e futuras opções como CPS/keystrokes.
- PC e Android com identidade e funções equivalentes, usando interfaces nativas próprias de cada plataforma.

## Estrutura

- `launcher-core/` e `launcher-desktop/`: núcleo e launcher PC.
- `launcher-android/`: app Android derivado do Zalith Launcher 2, com identidade LunarHavenX e workflow de APK debug.
- `client-mod/`: fontes do cliente legado Forge 1.8.9.
- `client-fabric-1.21.1/`: primeiro adaptador moderno Fabric com HUD PvP inicial.
- `server-auth/` e `server-plugin/`: serviços experimentais de autenticação e integração de servidor.
- `tests/`, `scripts/`, `.github/workflows/` e `docs/`: testes, automação e documentação.

## Compatibilidade — leia antes de publicar

O launcher vanilla pode descobrir versões release pelo manifesto oficial, mas os recursos PvP não são universais: cada versão/loader exige um adaptador e testes próprios. O módulo Fabric atual é específico para Minecraft 1.21.1. A base Forge 1.8.9 é separada. Não anuncie HUD/voz em todas as versões antes de compilar e testar cada adaptador.

O Simple Voice Chat oficial requer cliente e servidor compatíveis e não oferece suporte oficial ao Android. A voz mobile exige implementação independente. A meta de 256 MB ainda não foi medida nem garantida.

O app Android deriva do Zalith Launcher 2 e deve conservar a licença GPL-3.0, avisos de copyright e termos adicionais exigidos pelo projeto upstream. A interface Android é nativa e não é uma cópia literal da interface Swing do PC.

Lunar Client, Badlion Client e CMPACK servem apenas como referências de experiência; o LunarHavenX deve manter código, HUD, arte e identidade próprios.

## CI e publicação

Workflows do GitHub Actions validam os componentes separadamente. Um build bem-sucedido não prova compatibilidade em aparelho real, login, áudio, servidor ou gameplay. APK debug não é release de distribuição. Consulte os workflows e artefatos do branch `dev/launcher` antes de publicar.
