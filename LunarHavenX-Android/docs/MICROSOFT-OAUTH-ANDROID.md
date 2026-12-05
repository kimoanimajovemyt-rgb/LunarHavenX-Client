# Login Microsoft no Android — MSAL + OAuth 2.0 / PKCE

O LunarHavenX Android usa a biblioteca oficial **Microsoft Authentication Library (MSAL) para Android**. Ela conduz o fluxo interativo pelo navegador, usa os mecanismos OAuth/OIDC compatíveis com clientes públicos e administra seu próprio cache de tokens. Não implementamos um client secret no APK.

## Configuração do aplicativo Microsoft

1. Registre o LunarHavenX como aplicativo Android no Microsoft Entra.
2. Use a ID de aplicativo (client ID) pública fornecida pelo portal.
3. Registre os dois identificadores de pacote, pois o projeto gera variantes diferentes:
   - Debug: `com.lunarhavenx.android.dev`
   - Release: `com.lunarhavenx.android`
4. Para cada variante, registre o URI MSAL calculado com o pacote e o hash SHA-1 do certificado de assinatura:
   `msauth://PACOTE/HASH_BASE64_DO_CERTIFICADO`
5. Habilite o fluxo de cliente público conforme a configuração recomendada pelo portal Microsoft.
6. No arquivo `LunarHavenX-Android/gradle.properties` local, defina:

```properties
MICROSOFT_CLIENT_ID=seu-client-id-publico
```

O hash muda conforme o certificado. Debug e release precisam usar os respectivos certificados/URIs. O manifesto recebe o applicationId de cada variante e a configuração MSAL calcula o hash do certificado instalado. Confira se os URIs calculados correspondem exatamente aos cadastrados no portal.

**Nunca adicione client secret, senha, código de autenticação ou token ao GitHub.** Aplicativos Android são clientes públicos; o client ID é um identificador público, não um segredo.

## O que está implementado nesta etapa

- Inicialização do MSAL para contas Microsoft pessoais e organizacionais.
- Solicitação interativa do escopo `XboxLive.signin`.
- Fluxo OAuth 2.0 com PKCE conduzido pelo SDK oficial.
- Persistência do token de acesso Xbox no cofre AES-GCM do Android Keystore.
- Cache de renovação de tokens gerenciado pelo MSAL, sem copiar refresh token para o cofre próprio.

## O que ainda não está concluído

Receber um token Microsoft/Xbox não comprova que o jogador possui Minecraft Java. Ainda será necessário implementar e testar a troca Xbox Live, XSTS, autenticação Minecraft Services, leitura do perfil e validação do entitlement Java. Até lá, o aplicativo não deve liberar o botão de iniciar o jogo como se a licença já estivesse confirmada.

## Testes

O build de CI consegue validar compilação, mas o login real exige client ID registrado, URIs corretos para os certificados usados e teste em Android físico/emulador. Não compartilhe credenciais pessoais para fazer esses testes.
