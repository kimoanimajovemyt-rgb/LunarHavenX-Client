# Sistema de contas — LunarHavenX Android

## Objetivo

A conta LunarHavenX é a identidade central do cliente, compartilhada entre Windows e Android. Ela organiza perfis e preferências, mas não substitui a autenticação oficial do Minecraft nem concede propriedade do jogo.

O cliente continua sendo um cliente/launcher independente de Minecraft Java Edition, não um mod. A autenticação deve iniciar o jogo com a identidade real do jogador e respeitar os serviços oficiais.

## Tipos de acesso e identidades

### 1. Microsoft — Minecraft Java Edition

- Método principal e recomendado para jogar em servidores Java autenticados.
- Usar OAuth 2.0 Authorization Code com PKCE no navegador/sessão segura do sistema; o app nunca solicita nem recebe a senha Microsoft.
- Validar a cadeia oficial de autenticação Microsoft/Xbox/Minecraft e consultar o perfil Java.
- Exibir nome Java, UUID, skin e estado de acesso/propriedade conforme resposta dos serviços oficiais.
- Não aceitar UUID, nome ou token digitado manualmente como prova de identidade.
- Guardar tokens de renovação apenas em armazenamento seguro Android protegido por Android Keystore; tokens de acesso ficam em memória sempre que possível.
- Permitir sair/remover a conta e apagar tokens locais.

### 2. Microsoft com Xbox Game Pass para PC

- Não é um provedor de login separado: é uma condição de entitlement/licença associada à conta Microsoft.
- O estado de acesso depende da assinatura elegível estar ativa e do entitlement ser confirmado pelos serviços oficiais.
- Não presumir que uma assinatura Game Pass para console/mobile concede Minecraft Java para Android ou PC.
- Mostrar "Acesso via assinatura" apenas após confirmação oficial; caso contrário, mostrar "Acesso não confirmado".

### 3. Conta Microsoft sem licença Java

- Pode autenticar a identidade Microsoft/Xbox, mas não deve ser tratada como licença de Minecraft Java.
- Se o perfil Java ou entitlement não for confirmado, bloquear a inicialização de sessões autenticadas e explicar que é necessária uma licença elegível ou assinatura PC ativa.

### 4. Ely.by / provedores compatíveis com Yggdrasil

- Categoria opcional e separada de autenticação de terceiros, nunca apresentada como conta oficial Mojang/Microsoft.
- Só habilitar um provedor após revisão de segurança, documentação, endpoint explicitamente configurado e consentimento do usuário.
- Nunca enviar senha/token Microsoft para um provedor de terceiros.
- Não incluir endpoints arbitrários, listas de servidores de autenticação ou descoberta automática.
- O servidor de jogo precisa aceitar a identidade daquele provedor; uma conta de terceiros não substitui uma conta Microsoft em servidores que exigem autenticação oficial.
- Armazenamento e remoção de credenciais devem seguir o mesmo padrão de proteção; se o provedor exigir fluxo inseguro de senha, não integrar.

### 5. Perfil offline/local

- É apenas um perfil local de desenvolvimento/teste, não uma conta Minecraft autenticada.
- Não representa propriedade, não valida UUID oficial e não pode entrar em servidores que exigem autenticação online.
- Pode ser usado apenas em ambientes locais ou servidores configurados pelo administrador para autenticação offline.
- A interface deve rotular o perfil claramente como "Offline / não autenticado".
- Nunca gerar ou apresentar esse perfil como se fosse uma conta premium.

### 6. Contas Mojang/Legacy

- Não oferecer login Mojang/Legacy como método funcional.
- A migração Mojang → Microsoft terminou em 18 de dezembro de 2023; contas não migradas não podem mais concluir a migração pelos canais oficiais.
- Se o usuário selecionar "Mojang/Legacy", mostrar uma explicação e orientar a usar uma conta Microsoft elegível, sem coletar credenciais antigas.

### 7. Bedrock, Xbox gamertag e contas de plataforma

- Bedrock usa identidades Microsoft e, em consoles/celulares, também pode envolver a conta da plataforma (Xbox, PlayStation Network, Nintendo, Google ou Apple).
- Essas identidades não são métodos de autenticação para o cliente Java Android.
- Xbox gamertag é um identificador associado à conta Microsoft, não um tipo de conta Minecraft separado.
- Não implementar login PlayStation/Nintendo/Google/Apple como substituto de autenticação Java.
- O LunarHavenX Android permanece Java-only e não adiciona ponte Bedrock.

### 8. Demo

- Se os serviços oficiais disponibilizarem um perfil/demo elegível, tratar como modo de demonstração com limitações oficiais.
- Não oferecer demo como acesso completo a servidores Java PvP nem tentar contornar verificações de propriedade.

## Conta central LunarHavenX

A conta própria do cliente guarda somente dados necessários ao ecossistema LunarHavenX:
- identificador interno aleatório;
- nome de exibição e avatar próprio;
- preferências sincronizáveis (HUD, controles, versão preferida, tema);
- referências às identidades externas vinculadas, com estado e provedor;
- sessões próprias do LunarHavenX com expiração e revogação.

Ela não guarda senhas Microsoft, senhas de terceiros, tokens de acesso do Minecraft em nuvem própria, nem concede licença de jogo. Tokens externos ficam no dispositivo e protegidos pelo Android Keystore. A sincronização de configurações usa sessão própria e não precisa receber tokens de jogo.

## Arquitetura Android

- AccountProvider: contrato tipado para provedores MICROSOFT, YGGDRASIL_COMPATIBLE e OFFLINE_LOCAL.
- AccountRepository: lista, seleciona, desvincula e remove identidades.
- MicrosoftOAuthClient: fluxo PKCE e validação dos serviços oficiais.
- GameEntitlementService: confirma acesso Java; não confia apenas em cache visual.
- SecureTokenStore: armazenamento protegido por Android Keystore.
- LunarHavenAccountService: autenticação própria e sincronização de preferências.
- AccountUiState: estados SIGNED_OUT, AUTHENTICATING, AUTHENTICATED, ENTITLEMENT_REQUIRED, EXPIRED e ERROR.
- GameSessionFactory: cria sessão apenas depois da autenticação e entitlement compatíveis com o modo selecionado.

## Segurança e fair play

- Nunca registrar tokens, códigos OAuth, senhas ou cabeçalhos de autorização em logs.
- Nunca copiar sessão de outro launcher, dispositivo ou processo.
- Nunca aceitar token fornecido pelo usuário em campo de texto.
- Não falsificar perfil, UUID, skin, ownership, assinatura ou resposta de serviço.
- Logout revoga/remove o que for suportado e limpa tokens locais.
- Mensagens de erro não devem expor dados pessoais.
- Autenticação é independente da mecânica PvP: nenhuma conta recebe vantagens, alterações de combate ou bypass de anticheat.

## Estado de implementação

- A tela Android atual tem apenas perfil offline local e painéis informativos para Microsoft, Ely.by e LunarHavenX.
- Nenhum provedor remoto está conectado nesta etapa.
- Ainda faltam registro/configuração OAuth oficial, backend da conta LunarHavenX, implementação de armazenamento seguro, validação de entitlement e testes de login/logout/expiração.
- Não declarar login funcional até completar esses fluxos e testar em dispositivo Android físico.

## Fontes oficiais consultadas

- Minecraft Help — contas necessárias para jogar: https://help.minecraft.net/hc/pt-br/articles/19615552270221-Cuentas-requeridas-para-jugar-Minecraft
- Minecraft Help — fim da migração Mojang: https://help.minecraft.net/hc/pt-br/articles/19633473939981-Information-about-Mojang-Accounts-and-Microsoft-Account-Migration
- Minecraft Help — criação e login de conta: https://www.minecraft.net/pt-br/article/how-create-minecraft-account
- Minecraft Help — confirmar edições de PC: https://help.minecraft.net/hc/en-us/articles/6657208607501
\n\n## Cofre seguro Android (implementação inicial)\n\nO aplicativo Android agora contém `AndroidSecureSessionStore`, que criptografa payloads de sessão com AES-256-GCM usando uma chave não exportável do Android Keystore. O arquivo fica em `noBackupFilesDir`, é gravado com substituição atômica e não é incluído no backup do Android. A classe não faz login, não solicita senha e não cria tokens; ela será chamada pelo fluxo OAuth somente depois que a autorização Microsoft e a validação do perfil Java estiverem concluídas. Se o Keystore não puder abrir uma sessão, o usuário precisará autenticar novamente. A proteção por hardware depende do aparelho e não é presumida.\n