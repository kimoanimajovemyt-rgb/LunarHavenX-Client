# Login Microsoft no Android — configuração do aplicativo

O LunarHavenX Android usa o SDK oficial MSAL para Android. O aplicativo é um **cliente público**: não deve conter client secret. O ID do aplicativo (client ID) é um identificador público, não uma senha.

## 1. Registrar o aplicativo no Microsoft Entra

Acesse o [Centro de administração do Microsoft Entra](https://entra.microsoft.com/) com uma conta que tenha permissão para registrar aplicativos.

1. Abra **Identity > Applications > App registrations** e escolha **New registration**.
2. Dê o nome **LunarHavenX Client Android**.
3. Em tipos de conta, selecione **Accounts in any organizational directory and personal Microsoft accounts** para permitir contas Microsoft pessoais e organizacionais. Se o projeto for limitado a contas pessoais, a configuração poderá ser restringida posteriormente.
4. Conclua o registro e copie o campo **Application (client) ID** da página Overview. Esse é o único valor de configuração que precisamos nesta etapa.
5. Em **Authentication > Add a platform > Android**, registre o nome do pacote e o hash de assinatura de cada variante que será testada. A Microsoft gera o redirect URI a partir desses dois dados; a assinatura precisa ser a mesma usada para assinar o APK instalado:
   - Debug: `com.lunarhavenx.android.dev`
   - Release: `com.lunarhavenx.android`
6. Use a opção de gerar o *development signature hash* para Debug e siga o comando indicado pelo portal Microsoft. Para Release, use o certificado de assinatura oficial de Release e registre seu hash separadamente. Se o portal ainda não tiver essas duas plataformas cadastradas, o login não completará o retorno ao app mesmo com o Client ID correto.
7. Salve as duas configurações Android. O portal gera os URIs MSAL correspondentes no formato `msauth://PACOTE/HASH`.
8. Em **Authentication > Advanced settings**, confirme **Allow public client flows** como **Yes**, se solicitado pela configuração MSAL.

A Microsoft documenta o formato Android como `msauth://<PACKAGE_NAME>/<SIGNATURE_HASH>`; pacote e hash precisam corresponder à assinatura instalada. Consulte a documentação oficial antes de publicar novas variantes.

## 2. Client ID integrado ao projeto

O Application (client) ID informado para esta aplicação já está definido como valor público padrão em `app/build.gradle.kts`. Ele não é uma senha nem um client secret e pode aparecer no APK, como é esperado em um cliente móvel público.

Se precisar compilar com outro registro Entra, é possível substituir o valor padrão sem alterar o repositório. No computador que compila o projeto, abra o arquivo de propriedades global do Gradle:

- Windows: `%USERPROFILE%\.gradle\gradle.properties`
- Linux/macOS: `~/.gradle/gradle.properties`

Se o arquivo não existir, crie-o. Para substituir o valor padrão, acrescente:

```properties
MICROSOFT_CLIENT_ID=SEU_APPLICATION_CLIENT_ID_ALTERNATIVO
```

Não inclua aspas. A propriedade global fica fora do repositório e é lida pelo Gradle durante a compilação. O CI pode usar `ORG_GRADLE_PROJECT_MICROSOFT_CLIENT_ID` para substituir o padrão quando necessário.

## 3. Verificação

Depois de concluir o registro e adicionar os hashes de assinatura Android correspondentes no Entra:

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
- O Client ID público desta aplicação está versionado como padrão do build. Isso é normal para clientes móveis públicos; nunca versione client secrets, tokens ou credenciais privadas.
- Debug e Release usam assinaturas diferentes; cada hash precisa estar cadastrado no portal.

## 4. Etapas executadas depois do consentimento

Após o MSAL receber o token Microsoft com o escopo Xbox Live, o cliente executa a cadeia de autenticação em HTTPS. A autoridade MSAL usa `common` com a audiência `AzureADandPersonalMicrosoftAccount`, para contemplar contas pessoais e organizacionais conforme o público configurado no Entra:

1. Xbox User Authentication: troca o token Microsoft por um Xbox User Token.
2. XSTS: solicita o token XSTS para o relying party do Minecraft Services, usando o sandbox RETAIL.
3. Minecraft Services: troca o XSTS por um token de sessão Minecraft.
4. Entitlements: consulta `/entitlements/mcstore` e só aceita identificadores conhecidos de produto Java (`game_minecraft` ou `product_minecraft`).
5. Perfil: consulta `/minecraft/profile` e exige UUID e nome antes de concluir o login.
6. Cofre: salva somente o token Minecraft final e os metadados mínimos no Android Keystore AES-GCM. Tokens Xbox/XSTS ficam apenas em memória durante a troca.

As requisições têm timeout, limite de resposta, HTTPS obrigatório e redirecionamentos desativados. Respostas de erro não são registradas nem exibidas integralmente, para evitar exposição de dados de autenticação. O cliente não envia tokens para o servidor do LunarHavenX.

## Estado e limites de validação

O código MSAL, a troca Xbox/XSTS, a verificação de entitlement Java, a consulta do perfil e o armazenamento da sessão Minecraft estão implementados. Há testes unitários para reconhecer identificadores de entitlement Java e rejeitar respostas vazias ou de outros produtos.

Ainda são necessários a confirmação das plataformas Android e dos hashes de assinatura Debug/Release no Entra e o teste real em aparelho. O Client ID informado já está integrado como padrão do build. O build de CI não substitui a validação de login real nem comprova que uma conta específica possui a licença.
