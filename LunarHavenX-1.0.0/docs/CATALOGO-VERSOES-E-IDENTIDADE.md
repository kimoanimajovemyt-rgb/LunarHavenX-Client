# LunarHavenX Client — catálogo de versões e identidade

## Experiência do launcher

O launcher desktop usa identidade visual original LunarHavenX (lua crescente, infinito e paleta azul/roxa), com banner temático gerado localmente para não depender de serviços externos.

A área principal não oferece seletor de mods ou Forge. O launcher baixa e inicia versões vanilla oficiais usando o manifesto público da Mojang.

## Catálogo

A lista de versões é carregada dinamicamente do manifesto oficial `version_manifest_v2.json`. São mostrados somente itens cujo tipo é `release`, incluindo versões antigas e atuais ainda presentes no manifesto. Snapshots e versões experimentais não entram na lista.

A versão selecionada é salva em `launcher.json` como `minecraftVersion`. A seleção inicial permanece em `1.8.9`.

## Runtime Java

O launcher escolhe e instala automaticamente um runtime Eclipse Temurin conforme a versão:

| Minecraft | Java |
| --- | --- |
| 1.8.x até 1.16.x | 8 |
| 1.17.x até 1.20.4 | 17 |
| 1.20.5 ou superior | 21 |

O runtime é armazenado em uma pasta própria dentro de `runtime/java{major}`. O caminho de Java configurado pelo usuário é respeitado quando corresponde à versão necessária.

## Limites e compatibilidade

- O launcher inicia Minecraft vanilla. Não instala Forge, Fabric, mods, shaders ou pacotes de clientes de terceiros.
- Perfis de memória e compatibilidade ajustam limites de RAM e parâmetros conservadores; não garantem FPS específico.
- A autenticação Microsoft requer configuração válida do cliente de autenticação; contas offline não entram em servidores que exigem autenticação oficial.
- Lunar Client, Badlion Client e CMPACK são referências de experiência de usuário, não componentes distribuídos ou copiados pelo LunarHavenX.
- O catálogo não implica que recursos proprietários desses clientes estejam implementados.

## Testes

Os testes offline cobrem a interpretação de versão Java e a persistência da versão escolhida. A compilação desktop deve ser validada pelo workflow **Build and test LunarHavenX desktop launcher** antes de gerar um novo instalador Windows.
