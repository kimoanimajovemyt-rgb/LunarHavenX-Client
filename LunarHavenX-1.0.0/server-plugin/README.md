# LunarHavenX — plugin de autenticação para Paper

Plugin inicial para servidores Paper que usam `online-mode=false`. Ele mantém o jogador bloqueado até que ele autentique uma conta LunarHavenX na API do projeto.

## Requisitos

- Paper 1.20.4 ou superior (compilado contra a API Paper 1.20.4).
- Java 17 ou superior, conforme a versão do Paper.
- Serviço LunarHavenX Accounts hospedado e acessível por HTTPS.
- Conta LunarHavenX cujo nome de perfil seja igual ao nick usado para entrar no servidor.

## Instalação

1. Baixe o artefato `LunarHavenX-Paper-1.0.0.jar` no workflow **Build LunarHavenX Paper plugin** do GitHub Actions.
2. Coloque o JAR na pasta `plugins` do servidor Paper.
3. Inicie o servidor uma vez para gerar `plugins/LunarHavenX/config.yml`.
4. Edite `api-root` para a raiz Yggdrasil do serviço, por exemplo `https://contas.seudominio.com/api/yggdrasil/`.
5. Reinicie o servidor e teste com uma conta de teste.

## Como o jogador entra

1. Entra no servidor usando o nick que corresponde ao perfil LunarHavenX.
2. O servidor mantém o jogador bloqueado.
3. Digita `/lhx login NomeDaConta`.
4. Digita a senha na próxima mensagem do chat. O plugin cancela essa mensagem e a envia por HTTPS à API para autenticar; ela não é publicada no chat normal.
5. Após autenticar, o jogador é liberado nessa sessão.

Use `/lhx status` para consultar o estado, `/lhx cancel` para cancelar a tentativa e `/lhx identity off|on` para ocultar ou mostrar sua identificação no TAB.

## Identidade de client e sincronização de skins

- O plugin recebe a marca padrão do client (`MC|Brand` ou `minecraft:brand`) e o canal opcional `LHX|Identity`.
- O mod Forge LunarHavenX 1.8.9 anuncia o nome e a versão pelo canal `LHX|Identity`; outros clients são identificados apenas quando anunciam uma marca reconhecível.
- O TAB mostra etiquetas curtas como LHX, Lunar, Badlion, CMPACK, Forge ou Fabric. A marca é autodeclarada pelo cliente e pode ser omitida ou falsificada; não é uma prova de autenticidade.
- Depois do login LunarHavenX, o plugin consulta o perfil assinado no serviço de contas e aplica a propriedade de textura ao perfil Paper do jogador. O Paper atualiza a aparência para os clientes conectados.
- Para skins hospedadas no domínio próprio, cada client precisa aceitar o domínio de texturas informado pelo serviço LunarHavenX (por exemplo, via configuração compatível com authlib-injector). Clientes vanilla sem essa configuração podem continuar mostrando a skin padrão. A identificação no TAB funciona independentemente da skin.
- A sincronização só ocorre em servidores que instalaram e configuraram este plugin. Ela não altera servidores públicos aleatórios nem contorna regras de outros servidores.

**Privacidade:** embora a mensagem seja cancelada antes do chat normal, plugins de terceiros que também escutem eventos de chat podem ter acesso ao texto. Instale somente plugins confiáveis e não habilite logging de mensagens privadas. Nunca use a mesma senha de outros serviços.

## Limitações importantes desta primeira versão

- Este plugin valida usuário e senha contra o endpoint Yggdrasil, mas não substitui o login online oficial do Minecraft.
- Em `online-mode=false`, o servidor continua atribuindo UUID offline. O plugin não altera UUID, não garante skins/capas e não torna o servidor equivalente a um servidor premium.
- A senha trafega do cliente para o servidor de jogo e do servidor para a API; HTTPS é obrigatório na API. Para produção, o próximo passo recomendado é substituir o envio de senha por um fluxo de código temporário/device authorization.
- A autenticação vale apenas durante a sessão atual; o jogador precisa autenticar novamente ao reconectar.
- Teste primeiro em servidor privado. Não exponha a API de contas nem o servidor a público antes de concluir a revisão de segurança do serviço.

## Compilar

Na pasta `LunarHavenX-1.0.0`:

```sh
gradle :server-plugin:clean :server-plugin:build
```

O JAR final fica em `server-plugin/build/libs/LunarHavenX-Paper-1.0.0.jar`.
