# LunarHavenX Accounts — serviço de desenvolvimento

Este módulo inicia um serviço de contas próprio com API compatível com o protocolo Yggdrasil usado pelo authlib-injector. Ele é uma base de desenvolvimento, **não um serviço público pronto para produção**.

## Executar localmente

Requer JDK 17+ e Gradle:

```sh
gradle :server-auth:run
```

Por padrão, a API escuta em `http://localhost:8787` e grava banco SQLite, skins e chave privada em `server-auth/data` (dependendo do diretório de execução). Configure antes de iniciar:

- `PORT`: porta HTTP local.
- `LHX_PUBLIC_ORIGIN`: origem pública HTTPS, por exemplo `https://accounts.seudominio.example`.
- `LHX_API_ROOT`: raiz da API Yggdrasil, por exemplo `https://accounts.seudominio.example/api/yggdrasil/`.
- `LHX_DATA_DIR`: diretório persistente e privado para banco, skins e chave de assinatura.

## Criar conta

`POST /account/register`:

```json
{"username":"Jogador123","email":"jogador@example.com","password":"uma-senha-forte-de-exemplo"}
```

A senha deve ter 12 a 128 caracteres. O servidor grava somente salt e hash PBKDF2-HMAC-SHA256, nunca a senha em texto puro.

## Entrar e enviar skin

Login Yggdrasil: `POST /api/yggdrasil/authserver/authenticate` com `username` (nome ou e-mail) e `password`. A resposta contém access token e perfil.

Upload de skin: `POST /account/skin`, cabeçalho `Authorization: Bearer TOKEN`, JSON:

```json
{"skinBase64":"BASE64_DO_ARQUIVO_PNG"}
```

Aceita PNG 64x64 ou 64x32, até 1 MB. A propriedade `textures` do perfil é assinada pela chave RSA do serviço. A chave privada deve permanecer secreta e ter backup protegido.

## Integração com servidores

Servidores que optarem por confiar no provedor podem configurar o authlib-injector com a raiz Yggdrasil publicada em `LHX_API_ROOT`. Isso precisa ser feito pelo administrador do servidor e requer DNS, HTTPS válido e a chave pública do provedor. O launcher, sozinho, não altera a autenticação de servidores de terceiros.

Para servidores Paper em modo offline, o repositório agora inclui um plugin inicial `server-plugin` que exige autenticação da conta LunarHavenX. Ele confirma o nome de perfil e libera o jogador, mas não converte o UUID offline nem garante skins/capas. Consulte `server-plugin/README.md` para instalação e limitações.

## Antes de abrir ao público — obrigatório

- Hospedar em domínio controlado pelo projeto, com HTTPS/TLS e proxy reverso.
- Adicionar verificação de e-mail e recuperação segura de conta.
- Usar banco gerenciado, backups testados, migrações e monitoramento.
- Guardar a chave RSA em segredo/secret manager; não versionar a pasta `data`.
- Trocar limites em memória por rate limiting distribuído e proteção contra abuso.
- Adicionar CAPTCHA/anti-automação quando apropriado, auditoria sem registrar senhas/tokens e política de privacidade.
- Revisão de segurança independente e testes de compatibilidade por versão do Minecraft.
- Nunca compartilhar tokens ou senhas no chat ou em issues.

O protótipo usa SQLite e rate limit em memória; não é alta disponibilidade e não substitui as etapas acima.
