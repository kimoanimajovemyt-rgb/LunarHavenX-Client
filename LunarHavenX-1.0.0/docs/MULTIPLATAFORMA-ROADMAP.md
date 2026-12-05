# LunarHavenX Client — estratégia multiplataforma

## Princípio

O LunarHavenX terá uma identidade e um ecossistema de contas únicos, mas não tentará executar o mesmo binário em todos os sistemas. Cada plataforma terá um aplicativo nativo e uma integração adequada às regras e capacidades do sistema operacional.

O produto principal em desenvolvimento é um cliente independente do Minecraft Java Edition. Não é um mod obrigatório. Forge/Fabric são apenas opções de compatibilidade no PC/Android quando tecnicamente suportados.

## Matriz de plataformas

| Plataforma | Produto planejado | Situação real | Caminho de entrega |
|---|---|---|---|
| Windows 10/11 x64 | Launcher e cliente Java próprios | Launcher desktop existe; engine/integração LHX ainda incompleta | EXE/portable via GitHub Actions; testar Java, gráficos, login, instalação e multiplayer |
| Android ARM64 | Launcher e cliente Java próprios | App Kotlin/Compose existe; engine Java/LWJGL ainda não integrada | APK debug primeiro; depois release assinado, runtime, renderizador, controles touch/gamepad e testes reais |
| Android ARMv7/x86/x86_64 | Builds condicionais | Splits declarados não comprovam que todos os binários nativos existem | Só publicar ABI após runtime e bibliotecas nativas disponíveis e testes em hardware/emulador adequado |
| iOS/iPadOS | App complementar LunarHavenX inicialmente; cliente Java somente se viável | Não há cliente Java iOS funcional no repositório | Swift/SwiftUI para conta, perfil, skins e gestão remota. Não prometer gameplay Java; validar runtime/JIT, renderização Metal, políticas da App Store e desempenho antes |
| Xbox / PlayStation / Nintendo Switch | Integração com servidores compatíveis e experiência de conta/skin quando suportada | Não existe launcher instalável nem cliente próprio de console | Consoles usam plataformas fechadas e lojas/SDKs aprovados. Qualquer aplicativo nativo exige autorização, SDK e certificação do fabricante. Não tentar sideload, jailbreak ou contornar proteções |
| Servidores Java | Plugin opcional LunarHavenX | Plugin Paper inicial em desenvolvimento | Administrador instala plugin; sincronização de skin e etiqueta no TAB só onde suportado |
| Bedrock / cross-play | Compatibilidade por servidor/proxy | Não equivale a instalar o LunarHavenX dentro do console | Geyser/proxy e plugins podem conectar jogadores Bedrock a servidores Java quando configurados pelo operador; não transformam o console em launcher Java |

## Componentes compartilhados

- **LHX Account API:** identidade, sessão, perfil e preferências.
- **Skin Service:** upload, validação, armazenamento e metadados de skins.
- **LHX Core Contracts:** modelos de conta, versão, instância, skin e preferências em APIs estáveis.
- **Client Identity Protocol:** identificação opcional para servidores que instalarem o plugin.
- **Design System:** marca, cores, ícones e linguagem visual comuns, com interfaces nativas em cada sistema.

Não compartilhar tokens em texto puro entre dispositivos. Cada aplicativo autentica o usuário de forma independente e guarda sessões em armazenamento seguro da plataforma.

## Ordem de desenvolvimento

### Fase 1 — Windows (plataforma principal)
1. Consolidar o launcher, instalador e atualização.
2. Concluir instalação vanilla e inicialização sem Forge/Fabric.
3. Criar a camada LHX Client independente com adaptadores específicos por versão.
4. Integrar login, skins e configurações ao jogo.
5. Testar em máquina real e registrar versões/GPU suportadas.

### Fase 2 — Android
1. Manter o app Kotlin/Compose independente.
2. Integrar catálogo, downloads, bibliotecas, Java runtime e camada gráfica compatível.
3. Integrar controles touch/gamepad e gestão de memória real por instância.
4. Integrar autenticação e skins com armazenamento seguro.
5. Testar cada ABI individualmente; não inferir suporte por configuração Gradle.

### Fase 3 — iOS/iPadOS
1. Criar primeiro um aplicativo complementar SwiftUI para conta, perfil, skins e configurações.
2. Implementar autenticação segura com o mesmo serviço de contas.
3. Pesquisar e prototipar runtime Java e renderização compatíveis com iOS/Metal, respeitando políticas da Apple.
4. Só anunciar cliente Java jogável após prova técnica, revisão das regras da plataforma e testes em dispositivos reais.
5. Se a execução Java não for viável, manter o app complementar como produto iOS e oferecer integração por conta/servidor, sem alegar gameplay nativo.

### Fase 4 — Consoles
1. Não prometer um launcher instalável de Minecraft Java em consoles.
2. Avaliar somente integrações oficiais e autorizadas pelos fabricantes.
3. Priorizar compatibilidade do serviço de contas/skins em servidores e proxies que aceitem jogadores Bedrock.
4. Qualquer app de console depende de acesso oficial ao programa de desenvolvedores, SDK, aprovação e certificação. Sem isso, não existe distribuição legítima do cliente.

## Regras de segurança e distribuição

- Não solicitar credenciais Microsoft fora do fluxo oficial de autenticação.
- Não armazenar senhas em texto puro.
- Não incluir chaves privadas, service-role keys ou segredos no aplicativo.
- Não distribuir arquivos proprietários do Minecraft; obter arquivos oficiais por meio dos serviços autorizados.
- Não copiar código, recursos, marca ou interface de Lunar Client, Badlion, CMPACK, Zalith ou outros projetos.
- Preservar licenças e avisos das bibliotecas utilizadas.
- Não contornar bloqueios de plataforma, assinatura, loja ou anti-cheat.

## Critérios para chamar cada versão de pronta

Uma plataforma só pode ser marcada como suportada depois de:
- compilação reproduzível;
- instalação limpa;
- autenticação real;
- download e inicialização do jogo, quando aplicável;
- renderização e controles;
- conexão a servidor;
- validação de atualização e recuperação de falhas;
- testes em hardware real;
- publicação de limitações e versões testadas.

Um workflow verde comprova somente as etapas que ele executou; não prova que o jogo funciona em todas as plataformas.
