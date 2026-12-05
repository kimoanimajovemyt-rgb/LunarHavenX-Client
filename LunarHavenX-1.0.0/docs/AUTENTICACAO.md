# Autenticação do LunarHavenX

O launcher oferece provedores distintos. Cada provedor tem limitações próprias e não deve ser tratado como substituto dos demais.

## Microsoft

Fluxo oficial *device code*: Microsoft → Xbox Live → XSTS → Minecraft Services. O launcher não recebe a senha Microsoft.

1. Registre um aplicativo cliente público no portal Azure para contas pessoais.
2. Configure o Application (client) ID e os fluxos públicos.
3. A API do Minecraft pode exigir aprovação do aplicativo pela Mojang/Microsoft.
4. Informe o ID ao launcher ou use `LHX_MS_CLIENT_ID`.

Não reutilize o ID de outro launcher.

## Offline

A conta offline cria uma identidade local a partir do nome escolhido. Não há verificação de propriedade de Minecraft, skins autenticadas ou identidade online. Servidores com `online-mode=true` rejeitam esse tipo de sessão. Use somente em mundos locais ou servidores que autorizem explicitamente esse modo.

Nome permitido: 3–16 caracteres ASCII, letras, números e sublinhado.

## Ely.by

O launcher usa o endpoint Yggdrasil oficial `https://authserver.ely.by/auth/authenticate`. O login aceita usuário/e-mail, senha e, opcionalmente, o código 2FA anexado no formato exigido pelo serviço. A senha só é mantida temporariamente durante a solicitação e não é gravada em `account.json`.

Para que o jogo reconheça a conta e use o serviço de sessão/skins, o launcher instala o authlib-injector oficial como Java agent. O JAR é baixado da página oficial de releases e validado por SHA-256 antes de ser executado. O parâmetro de integração `ely.by` segue a documentação Ely.by.

- [Documentação Ely.by — autenticação Minecraft](https://docs.ely.by/en/minecraft-auth.html)
- [Documentação Ely.by — authlib-injector](https://docs.ely.by/en/authlib-injector.html)
- [Releases oficiais do authlib-injector](https://github.com/yushijinhun/authlib-injector/releases)

A compatibilidade precisa ser validada por versão do Minecraft/carregador. A configuração atual do launcher desktop ainda inicia a instalação 1.8.9; ela não comprova suporte Ely.by em todas as versões modernas.

## Conta própria LunarHavenX

A opção aparece como em desenvolvimento e não aceita credenciais enquanto o serviço não estiver pronto. Para lançar contas próprias de verdade, o projeto precisa hospedar um backend HTTPS com:

- cadastro e verificação de e-mail;
- armazenamento de senha com hash forte e salt (nunca senha em texto puro);
- autenticação com limitação de tentativas e proteção contra abuso;
- tokens de sessão revogáveis e com expiração;
- recuperação de conta e gestão de perfis;
- API de sessão compatível com Yggdrasil/authlib-injector, caso as contas devam entrar em servidores que validem esse provedor;
- política de privacidade, exclusão de conta e suporte.

O repositório ainda não contém backend implantado nem domínio/API oficial. Por isso, a opção não finge criar contas ou validar senhas. O serviço deve ser desenvolvido e hospedado separadamente antes de ativar o botão.

## Skins em servidores brasileiros e internacionais

A compatibilidade de skins depende da autenticação e da configuração do servidor, não do país onde ele está hospedado. Contas Microsoft usam os perfis oficiais; Ely.by exige que o servidor aceite esse provedor; contas offline não têm skin autenticada garantida. Contas próprias LunarHavenX só poderão ser reconhecidas por servidores que confiem no futuro serviço de sessão e, quando necessário, instalem a integração de servidor.

**Não é possível garantir que qualquer servidor público aceite qualquer provedor de conta.** O launcher não falsificará UUIDs, assinaturas ou sessões para contornar a autenticação do servidor.

Consulte [SKINS_COMPATIBILIDADE.md](SKINS_COMPATIBILIDADE.md) para a matriz de compatibilidade, arquitetura necessária e etapas pendentes.

## Armazenamento local

`%APPDATA%\\.lunarhavenx\\account.json` guarda nome, UUID, tipo de conta e tokens necessários; nunca grava senhas. Em sistemas POSIX o arquivo recebe permissão 600. No Windows ainda falta integração com DPAPI/Windows Credential Manager. Até essa melhoria, proteja a conta do usuário do sistema operacional e não compartilhe esse arquivo.

O armazenamento atual mantém uma conta ativa por vez; um gerenciador com múltiplas contas salvas é uma melhoria separada.
