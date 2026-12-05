# Catálogo de versões do LunarHavenX

## Catálogo exibido

O launcher consulta o manifesto oficial do Minecraft Java:

`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`

O catálogo atual inclui:
- **Release**: versões estáveis, incluindo versões históricas como 1.8.9, 1.12.2, 1.16.5, 1.20.x e 1.21.x, conforme publicadas no manifesto.
- **Snapshot**: prévias oficiais de desenvolvimento, separadas das versões estáveis.

Versões Beta e Alpha antigas não são exibidas no catálogo suportado. Elas usam formatos de metadados e caminhos de execução legados que ainda precisam de um executor separado; não devem ser anunciadas como compatíveis antes de testes próprios.

## Android

A tela **Versões** agora:
- consulta a lista completa de releases e snapshots do manifesto;
- oferece pesquisa por identificador (por exemplo, `1.8.9`);
- filtra lançamentos, snapshots ou ambos;
- salva a versão selecionada em preferências locais e restaura a escolha ao reabrir o app.

**Importante:** o launcher Android ainda não possui o runtime Java/LWJGL necessário para executar Minecraft Java. A seleção e o catálogo funcionam, mas não significam que o jogo já possa ser instalado ou iniciado no Android.

## Windows

O launcher desktop usa a mesma lista suportada pelo núcleo (`VersionManager.supportedVersions()`), mantém a versão selecionada em `launcher.json` e encaminha o identificador escolhido ao instalador/serviço de execução existente.

O núcleo baixa metadados e arquivos de jogo pelos endpoints oficiais da Mojang. Cada versão é guardada em `versions/<id>/`; bibliotecas e assets usam os diretórios compartilhados previstos pelo formato oficial.

## Requisitos de Java

A versão de Java não deve ser inferida apenas pelo número de Minecraft. O launcher deve priorizar o campo `javaVersion.majorVersion` do JSON oficial de cada versão e selecionar um runtime compatível. Como referência histórica comum:
- Minecraft 1.16.5 e anteriores: Java 8;
- Minecraft 1.17.x: Java 16;
- Minecraft 1.18 até 1.20.4: Java 17;
- Minecraft 1.20.5 em diante: Java 21.

O JSON oficial da versão é a fonte de verdade, inclusive para snapshots e mudanças futuras.

## Critérios antes de declarar compatibilidade

Uma versão só deve ser marcada como plenamente compatível depois de:
1. baixar o JSON oficial e validar seu SHA-1;
2. baixar o client JAR, bibliotecas, natives e assets necessários;
3. resolver corretamente argumentos modernos e legados do JSON;
4. selecionar o runtime Java exigido;
5. iniciar o jogo em um ambiente real e confirmar menu, mundo e multiplayer.

A presença de uma versão no catálogo significa que ela foi publicada no manifesto; não é, por si só, prova de que todos os recursos do cliente ou todos os sistemas operacionais já foram testados nessa versão.
