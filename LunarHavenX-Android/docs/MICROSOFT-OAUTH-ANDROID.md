# Login Microsoft no Android — configuração do aplicativo

O LunarHavenX Android usa o SDK oficial MSAL para Android. O aplicativo é um **cliente público**: não deve conter client secret. O ID do aplicativo (client ID) é um identificador público, não uma senha.

## 1. Registrar o aplicativo no Microsoft Entra

Acesse o [Centro de administração do Microsoft Entra](https://entra.microsoft.com/) com uma conta que tenha permissão para registrar aplicativos.

1. Abra **Identity > Applications > App registrations** e escolha **New registration**.
2. Dê o nome **LunarHavenX Client Android**.
3. Em tipos de conta, selecione **Accounts in any organizational directory and personal Microsoft accounts** para permitir contas Microsoft pessoais e organizacionais. Se o projeto for limitado a contas pessoais, a configuração poderá ser restringida posteriormente.
4. Conclua o registro e copie o campo **Application (client) ID** da página Overview. Esse é o único valor de configuração que precisamos nesta etapa.
5. Em **Authentication**, adicione a plataforma **Android**. Registre o nome do pacote e o hash de assinatura de cada variante que será testada:
   - Debug: `com.lunarhavenx.android.dev`
   - Release: `com.lunarhavenx.android`
6. Use a opção de gerar o *development signature hash* para Debug e siga o comando indicado pelo portal Microsoft. Para Release, use o certificado de assinatura oficial de Release e registre seu hash separadamente.
7. Salve as duas configurações Android. O portal gera os URIs MSAL correspondentes no formato `msauth://PACOTE/HASH`.
8. Em **Authentication > Advanced settings**, confirme **Allow public client flows** como **Yes**, se solicitado pela configuração MSAL.

A Microsoft documenta o formato Android como `msauth://<PACKAGE_NAME>/<SIGNATURE_HASH>`; pacote e hash precisam corresponder à assinatura instalada. Consulte a documentação oficial antes de publicar novas variantes.

## 2. Configurar o ID público no Gradle

Não coloque o ID em código-fonte Kotlin e não crie um client secret.

No computador que compila o projeto, abra o arquivo de propriedades global do Gradle:

- Windows: `%USERPROFILE%\.gradle\gradle.properties`
- Linux/macOS: `~/.gradle/gradle.properties`

Se o arquivo não existir, crie-o. Acrescente:

```properties
MICROSOFT_CLIENT_ID=COLE_AQUI_O_APPLICATION_CLIENT_ID
```

Substitua o texto de exemplo pelo GUID **Application (client) ID** copiado do portal. Não inclua aspas. A propriedade global fica fora do repositório e é lida pelo Gradle durante a compilação.

Para CI, configure a variável de ambiente protegida `ORG_GRADLE_PROJECT_MICROSOFT_CLIENT_ID` no ambiente de build. Não coloque o valor em arquivos de workflow versionados.

## 3. Verificação

Depois de configurar o ID:

1. Compile a variante Debug.
2. Instale no Android e abra **Contas > Entrar com Microsoft**.
3. Confirme que o navegador abre a tela Microsoft e retorna ao LunarHavenX.
4. Confirme que o token Xbox é protegido pelo Android Keystore.
5. Não considere a conta pronta para iniciar Minecraft ainda: Xbox Live, XSTS, Minecraft Services, perfil e entitlement Java são etapas seguintes.

Se o botão ainda indicar que falta configuração, confira se o GUID foi digitado corretamente e se o Gradle foi executado novamente após salvar o arquivo.

## Segurança

- Nunca compartilhe senha, código de autenticação, cookie, token de acesso ou refresh token.
- Nunca crie ou adicione client secret ao APK.
- Não envie o arquivo global `gradle.properties` ao GitHub.
- O client ID pode aparecer na configuração do aplicativo, mas é melhor mantê-lo fora dos commits para separar cada ambiente.
- Debug e Release usam assinaturas diferentes; cada hash precisa estar cadastrado no portal.

## Estado

O código MSAL e a leitura da propriedade Gradle estão preparados. O registro do aplicativo no Entra e o client ID real dependem do proprietário do aplicativo. O CI sem esse valor compila com o login desabilitado, por segurança.
