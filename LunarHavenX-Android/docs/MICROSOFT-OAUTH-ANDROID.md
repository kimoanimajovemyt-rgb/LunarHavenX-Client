# Microsoft OAuth para Android

O módulo Android usa AppAuth para executar o fluxo Authorization Code com PKCE S256 em navegador externo.

## Configuração necessária

1. Registre um aplicativo no Microsoft Entra ID como cliente público para Android / Mobile and desktop applications.
2. Configure a URI de redirecionamento exatamente como `com.lunarhavenx.android://oauth2redirect`.
3. Habilite o fluxo de cliente público conforme a configuração indicada pelo portal Microsoft.
4. Defina o ID do aplicativo (client ID público) no `gradle.properties` local:

```properties
MICROSOFT_CLIENT_ID=seu-client-id-publico
```

O ID público não é uma senha. Não configure client secret em um aplicativo Android e não envie senhas, tokens ou códigos de autenticação para o repositório.

## Escopo desta etapa

- Abre o navegador para autenticação Microsoft.
- Usa Authorization Code + PKCE S256.
- Solicita `openid profile offline_access XboxLive.signin`.
- Troca o código por tokens e grava a resposta no cofre Android Keystore.
- O token é armazenado como sessão opaca; esta etapa ainda não valida Xbox Live, XSTS, Minecraft Services, perfil Java ou entitlement.

O endpoint está limitado a contas Microsoft pessoais (`consumers`) neste primeiro incremento. Suporte a contas organizacionais poderá ser avaliado separadamente. O aplicativo ainda não deve apresentar a conta como pronta para jogar até que as etapas Xbox/XSTS e Minecraft sejam implementadas e verificadas.

## Segurança e testes

O cliente Android é público e não contém client secret. A URI customizada deve corresponder exatamente ao registro do aplicativo. Erros não devem registrar tokens ou códigos. A validação real requer um ID de aplicativo registrado e teste em aparelho/emulador com uma conta de teste apropriada.
