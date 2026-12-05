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

O repositório agora contém uma primeira implementação de desenvolvimento em `server-auth/`, com cadastro, login Yggdrasil, tokens, consulta de perfil, assinatura RSA de propriedades de skin e upload de PNG. O launcher desktop também já possui fluxo para entrar/criar conta e usa authlib-injector apontando para a API configurada.

**Ainda não existe domínio nem serviço hospedado.** O backend só funciona quando alguém o executa e configura. O protótipo ainda precisa de verificação de e-mail, recuperação de conta, banco/backup de produção, rate limiting distribuído, HTTPS público e revisão de segurança. Não use credenciais reais até essas etapas serem concluídas.

Para servidores que aceitam autenticação externa, o administrador precisa configurar o authlib-injector para confiar na raiz Yggdrasil LunarHavenX. Servidores offline/cracked sem authlib-injector ainda precisam de um plugin próprio, que não está pronto nesta etapa. Veja `server-auth/README.md` e `docs/SKINS_COMPATIBILIDADE.md`.

## Skins em servidores brasileiros e internacionais

A compatibilidade de skins depende da autenticação e da configuração do servidor, não do país onde ele está hospedado. Contas Microsoft usam os perfis oficiais; Ely.by exige que o servidor aceite esse provedor; contas offline não têm skin autenticada garantida. Contas próprias LunarHavenX só poderão ser reconhecidas por servidores que confiem no futuro serviço de sessão e, quando necessário, instalem a integração de servidor.

**Não é possível garantir que qualquer servidor público aceite qualquer provedor de conta.** O launcher não falsificará UUIDs, assinaturas ou sessões para contornar a autenticação do servidor.

Consulte [SKINS_COMPATIBILIDADE.md](SKINS_COMPATIBILIDADE.md) para a matriz de compatibilidade, arquitetura necessária e etapas pendentes.

## Armazenamento local

- **Windows:** perfis offline ficam em `account.json`; sessões Microsoft, Ely.by e LunarHavenX são protegidas com DPAPI no escopo do usuário atual e ficam em `account.dpapi`. Somente o mesmo usuário Windows pode recuperá-las. Ao trocar de conta Windows ou reinstalar o sistema sem migrar as chaves DPAPI, será necessário autenticar novamente.
- **Linux/macOS e Android:** até a integração do cofre nativo de cada plataforma, sessões online ficam somente em memória e exigem novo login ao reabrir o launcher. Não existe fallback de criptografia caseira.
- Arquivos antigos com tokens online em texto simples são descartados. Não grave tokens em logs, issues, arquivos de configuração ou backups comuns.

O Android ainda precisa integrar o armazenamento com Android Keystore; essa proteção não é fornecida pela implementação desktop DPAPI. O armazenamento mantém uma conta ativa por vez; um gerenciador com múltiplas contas salvas é uma melhoria separada.
