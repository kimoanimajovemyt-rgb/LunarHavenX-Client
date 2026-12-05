# Auditoria técnica — LunarHavenX Client
Data: 2026-12-05
Branch auditada: `dev/launcher`

## Escopo e método

Revisão estática da árvore do repositório, documentação, workflows GitHub Actions, código do launcher desktop, camada Fabric 1.21.1 e aplicativo Android. Foram consultados logs de execuções recentes e anteriores. Esta auditoria não equivale a teste de gameplay em dispositivos ou servidores reais.

## Defeitos encontrados e ações

| Área | Achado | Estado |
|---|---|---|
| Release Android | O workflow de release baixava `LunarHavenX-Android-debug`, mas o workflow Android publica `LunarHavenX-Android-ABI-Variants`. | Corrigido nesta auditoria; aguarda execução de release para validação ponta a ponta. |
| Release Android | O texto da release mencionava suporte Bedrock/Horizon, contradizendo o escopo Java-only descrito na documentação Android. | Corrigido nesta auditoria; texto agora informa que o motor Java Android ainda está em desenvolvimento. |
| HTTP/autenticação | O cliente HTTP encaminhava cabeçalhos de autenticação a qualquer host indicado por redirecionamento. | Corrigido: só aceita HTTPS e remove Authorization/Cookie/Proxy-Authorization ao mudar de origem. A alteração passou nos testes do núcleo portátil e na compilação/empacotamento Windows. |
| Cache de downloads | Arquivos existentes eram aceitos apenas por tamanho quando o metadado também fornecia SHA-1; um arquivo corrompido de mesmo tamanho podia ser reutilizado. | Corrigido: tamanho e SHA-1 agora são verificados em conjunto; foram adicionados testes para cache válido e corrompido. testes do pacote portátil passaram no commit `b17af5b`; a revisão Windows posterior também passou. |
| Armazenamento de contas | `AccountStore` grava access token e refresh token em JSON; permissões POSIX são tentadas, mas ignoradas em plataformas que não as suportam. | Risco aberto: antes de habilitar login persistente em produção, implementar armazenamento protegido nativo (Windows Credential Manager/DPAPI e Android Keystore) ou não persistir tokens nessas plataformas. Não inserir tokens reais em testes/issues/logs. |
| Android gamepad | Execução antiga falhou em `GamepadInput.kt` por referências `it` não resolvidas e ambiguidade de tipos. O código atual foi compilado em execução posterior. | Compilação corrigida; integração ao motor Minecraft ainda pendente. |
| Android touch | O perfil salva configurações e apresenta prévia, mas a documentação e o código deixam claro que ainda não envia entradas ao jogo. | Pendente de integração ao motor Java. |
| Android runtime | O README informa que download/instalação completa, Java runtime, LWJGL, bibliotecas nativas e renderização ainda não foram integrados. | Bloqueador funcional para jogar Minecraft Java no Android. |
| Windows launcher | Workflow recente compilou, executou testes, verificou `--version`, empacotou app-image e gerou EXE. | CI aprovado; falta teste de instalação, login e jogo em Windows real. |
| Fabric 1.21.1 | O módulo Fabric compila e contém integração de HUD, métricas, teclas e editor. É um adaptador/protótipo, não prova que o cliente independente completo esteja pronto. | Build aprovado; integração final ao runtime próprio pendente. |
| Minecraft 1.8.9 | Há um módulo legado separado e workflow Forge, além de um adaptador legado no projeto desktop. | Compatibilidade real e fluxo de execução precisam de teste em jogo; não presumir suporte completo. |
| Contas Microsoft | Existe implementação de device-code flow e cadeia Xbox/XSTS/Minecraft. O próprio código exige um Application ID configurado e aprovado para a API Minecraft. | Não declarar login pronto sem credenciais de aplicação autorizadas, testes de entitlement e revisão de armazenamento/renovação de tokens. |
| Contas Android | A documentação declara que a tela é informativa e login remoto não está ativo. | Pendente; não solicitar senha ou token ao usuário. |
| HUD/TAB/cosméticos | Há protótipos e documentação em diferentes módulos; a presença de UI/arquivos não comprova sincronização com outros clientes ou exibição universal em servidores. | Exige implementação e teste de interoperabilidade; TAB entre clientes não pode ser garantida só pelo cliente. |
| Plataformas | Android é app nativo em construção; iOS e consoles têm limitações e não estão comprovados como clientes Java jogáveis. | Manter como roadmap, não como funcionalidade disponível. |

## Falhas históricas relevantes nos workflows

- Android: `GamepadInput.kt` teve erros Kotlin de referência/ambiguidade; execução posterior de APK passou.
- Android: `MobileTouchActionButton.kt` teve incompatibilidade `Long`/ `Int`; execução posterior de APK passou.
- Núcleo: `:tests:coreTest` falhou em execuções antigas; execução posterior do launcher desktop passou. O log antigo não identificou claramente o teste individual que falhou.
- Fabric: Maven Central respondeu HTTP 429 em downloads de dependências em execução antiga; execução posterior do módulo passou.
- PvP: workflow YAML teve chave `run` duplicada; arquivo foi corrigido e a execução posterior passou.
- Alguns runs antigos foram cancelados por concorrência; cancelamento não deve ser tratado como falha de código.

## Estado de CI observado

Execuções consultadas em 2026-12-05 incluem sucesso para:
- Launcher Windows, incluindo pacote portátil e EXE.
- APK Android debug e testes unitários.
- Cliente Fabric 1.21.1.
- Núcleo PvP e núcleo compartilhado.

A release ponta a ponta ainda não foi executada após a correção do nome do artefato.

## Critérios de pronto antes de anunciar LunarHavenX Client 1.0.0

1. Workflow de release baixa exatamente os artefatos produzidos e publica arquivos verificáveis.
2. Windows: instalar em máquina limpa, iniciar launcher, autenticar por fluxo oficial, instalar versão vanilla e abrir jogo.
3. Android: integrar runtime Java compatível, renderização/LWJGL e bibliotecas nativas; testar ARM64 e ARMv7 em aparelhos reais.
4. Ligar touch e gamepad ao motor de jogo; validar multitoque, foco, cancelamento e liberação de botões.
5. Validar cada adaptador de versão individualmente, incluindo 1.8.9 e 1.21.1; catálogo não é prova de compatibilidade.
6. Rever OAuth, entitlement Java, renovação e revogação; validar DPAPI no Windows em máquina real e implementar Android Keystore antes de declarar login persistente em todas as plataformas.
7. Confirmar HUD, skins/cosméticos e TAB com testes de servidor; não prometer que outros clientes mostrarão metadados exclusivos do LunarHavenX sem protocolo/servidor compatível.
8. Manter as regras de PvP justo: sem autoclicker, macros de combate, aim assist, reach, alteração de hitboxes, dano, knockback, cooldowns, X-ray, radar oculto ou bypass de anticheat.

## Referências de experiência e propriedade intelectual

O produto mantém Lunar Client, Badlion Client e CMPACK Client como referências de categorias e experiência PvP. Código, interface, arte, marca e implementação do LunarHavenX devem permanecer originais.

## Correções da segunda rodada

- `Http.openFollowing` agora exige HTTPS, limita redirecionamentos e não encaminha cabeçalhos de autenticação/cookies quando a origem muda.
- `VersionManager.upToDate` agora verifica o tamanho e o SHA-1 quando ambos existem; arquivos de cache corrompidos de mesmo tamanho não são reutilizados.
- Foram adicionados testes do núcleo para cache íntegro e cache corrompido; o workflow do pacote portátil passou no commit `b17af5b`.
- O motor de lançamento agora recebe a pasta real `libraries` e usa esse caminho no placeholder `${library_directory}`; foi adicionado teste de montagem de argumentos modernos.
- O armazenamento de contas foi atualizado: Windows usa DPAPI no escopo do usuário para sessões online; perfis offline continuam em JSON; plataformas sem cofre integrado mantêm sessões online apenas em memória. Arquivos legados com tokens em texto simples são descartados.

## Próxima rodada

A validação do núcleo portátil passou no commit `df6953f`, incluindo os testes de não persistência de tokens online. A execução Windows após a atualização visual da sessão temporária continua em andamento. Ainda é necessário revisar o fluxo de login Microsoft/claims e testar o instalador em uma máquina Windows real. Validar a nova implementação DPAPI no CI Windows e em máquina real. Implementar Android Keystore e cofres nativos de Linux/macOS antes de declarar login persistente nessas plataformas. Depois, planejar a integração real do motor Android. Nenhum teste de dispositivo/servidor foi declarado como concluído nesta auditoria.
