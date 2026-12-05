# Contas vinculadas e compatibilidade entre edições

## Objetivo

O LunarHavenX mantém uma identidade central própria e associa a ela perfis verificados de cada edição. Uma autorização Microsoft pode fornecer a identidade Xbox (XUID/Gamertag) e, quando a conta também possui Minecraft Java, o perfil Java (UUID/nome). Os identificadores permanecem separados.

## Matriz de compatibilidade

| Edição | Identidade | Inicialização e rede |
|---|---|---|
| Java Edition | UUID e nome Java oficiais | O launcher JVM inicia versões Java suportadas. Servidores online-mode exigem autenticação Java válida. |
| Bedrock Edition | XUID e Gamertag Xbox | O launcher mantém a identidade Xbox, mas o jogo Bedrock precisa de um cliente Bedrock compatível instalado/licenciado. A autenticação não converte um cliente Java em Bedrock. |
| Rust Edition / Horizon | Perfil Java, se o projeto o exigir | Integração via executável/API oficial do projeto, somente após confirmar formato de instalação, argumentos e autenticação suportados pela versão do Horizon. |
| LunarHavenX ID | ID interno emitido pelo backend | Identidade central para vincular os perfis; não substitui credenciais oficiais das edições. |

## Servidores

- Servidores Bedrock aceitam clientes que falem o protocolo Bedrock e concluam a autenticação Xbox/Microsoft exigida pelo servidor.
- Um jogador Bedrock pode entrar em um servidor Java somente quando o administrador oferece uma ponte como Geyser e configura a autenticação/permissões adequadas.
- Uma conta Bedrock, por si só, não é uma licença/perfil Java e não autentica em servidores Java online-mode.
- Servidores Java offline-mode ou plugins de terceiros não devem ser apresentados como autenticação oficial Microsoft.

## Segurança e privacidade

- O fluxo Microsoft deve usar OAuth Device Code; o LunarHavenX nunca solicita nem recebe a senha Microsoft.
- O backend deve verificar a identidade Microsoft/Xbox no servidor antes de vincular XUID, Gamertag ou UUID Java. Nunca confie em identificadores enviados livremente pelo launcher.
- Não registre access tokens, refresh tokens, códigos de dispositivo ou credenciais em logs.
- O protótipo local persiste refresh token Microsoft no arquivo da conta. Antes de distribuição pública, migrar para armazenamento seguro do sistema operacional (Windows Credential Manager/DPAPI, macOS Keychain, Android Keystore) e proteger tokens do backend com criptografia em repouso.
- Vinculação/desvinculação deve exigir sessão autenticada, confirmação recente e proteção contra vincular a mesma identidade a várias contas.

## Estado desta implementação

O modelo local Account agora reserva campos separados para xboxXuid, bedrockGamertag e lunarHavenXId, e AccountStore os preserva sem alterar contas antigas. A autenticação Microsoft existente no launcher atualmente conclui o fluxo até o perfil Java; ela ainda não extrai nem persiste o XUID/Gamertag. A tela Bedrock, o fluxo OAuth Xbox-only, a vinculação verificada no backend e o lançador do Horizon ainda precisam ser implementados e testados antes de anunciar suporte funcional.
