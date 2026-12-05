# Compatibilidade de skins — LunarHavenX Client

## Objetivo

Exibir as skins legítimas dos jogadores independentemente de o servidor estar no Brasil ou em outro país. A localização do servidor não muda o protocolo de skins: o que importa é o método de autenticação e a configuração do servidor.

**Limite técnico:** nenhum launcher consegue obrigar todos os servidores públicos a aceitar uma identidade ou skin que o próprio servidor não confia. A LunarHavenX não deve falsificar sessões Microsoft, UUIDs, assinaturas ou respostas de autenticação.

## Como cada tipo de conta funciona

| Conta | Skin do próprio jogador | Skin dos outros jogadores | Condição |
|---|---|---|---|
| Microsoft | Sim, pelo perfil Minecraft autenticado | Sim, quando os jogadores usam perfis reconhecidos pelo serviço oficial | Servidor Java em modo online com autenticação oficial |
| Ely.by | Sim, quando a sessão e o perfil Ely.by são aceitos | Depende do provedor de autenticação/skins usado pelo servidor | O servidor precisa aceitar Ely.by, normalmente com authlib-injector ou configuração equivalente |
| Offline | Não há skin autenticada garantida | Jogadores offline podem aparecer sem skin ou com skin padrão | O servidor precisa oferecer um sistema de skins próprio; o cliente não pode impor a skin aos demais |
| Conta LunarHavenX | Sim, após login no serviço de contas e envio de skin | Sim, em servidores Paper com o plugin e em clients que aceitam o domínio de texturas LunarHavenX | Backend hospedado em HTTPS, plugin Paper e domínio de textura confiável pelo client |

## Regras de compatibilidade

1. **Servidores oficiais/online:** usar a sessão Microsoft real e o UUID do perfil autenticado. A skin é obtida pelos mecanismos normais do Minecraft.
2. **Servidores Ely.by:** só anunciar compatibilidade quando o servidor validar o provedor Ely.by. O authlib-injector no cliente, sozinho, não converte um servidor oficial em servidor Ely.by.
3. **Servidores offline/cracked:** a skin precisa ser fornecida por um plugin/mod ou serviço de skins que o servidor aceite. O launcher não deve alterar UUIDs para tentar contornar autenticação.
4. **Conta própria LunarHavenX:** precisa de um serviço HTTPS de autenticação e perfis compatível com Yggdrasil/authlib-injector. Para que outros jogadores vejam a skin, o servidor também precisa confiar nesse serviço. A skin deve ser validada (PNG 64x64 ou 64x32 conforme suporte), ter limites de tamanho e ser vinculada ao perfil autenticado.
5. **Versões e carregadores:** a compatibilidade precisa ser testada separadamente por versão do Minecraft, Forge/Fabric/NeoForge e servidor. O módulo Forge atual é para 1.8.9; o módulo Fabric é um adaptador separado para 1.21.1.

## Arquitetura necessária para skins LunarHavenX

- **API de conta/perfil:** login, UUID estável, token curto e revogável, perfil e metadados de skin.
- **API de sessão Yggdrasil compatível:** endpoints de autenticação, validação, join, hasJoined e perfil assinado, seguindo o protocolo esperado pelo Authlib.
- **Armazenamento de skins:** upload autenticado, validação de imagem, remoção e histórico mínimo; nunca aceitar URL arbitrária como fonte de imagem sem validação.
- **Integração de servidor:** plugin para Paper/Spigot ou mod equivalente para servidores que operem em modo offline, ou configuração do authlib-injector para servidores que escolham confiar no provedor LunarHavenX.
- **Cliente:** carregar skin apenas de perfil verificado, respeitar cache/expiração e usar textura padrão quando o serviço estiver indisponível.

## Integração inicial no repositório

- O backend já possui upload autenticado de PNG 64x64 ou 64x32, armazenamento por UUID e propriedade de textura assinada no endpoint de perfil.
- O plugin Paper consulta o perfil Yggdrasil assinado após a autenticação e aplica a propriedade de textura ao perfil do jogador. O Paper reenvia o perfil aos clientes conectados.
- O plugin recebe MC|Brand, minecraft:brand e LHX|Identity, e apresenta a identificação no TAB. O comando /lhx identity off|on permite ocultar ou mostrar a própria etiqueta.
- O mod Forge 1.8.9 envia o canal LHX|Identity com nome e versão do LunarHavenX.
- A marca dos outros clients é autodeclarada e pode ser omitida ou falsificada; não é uma identificação criptográfica.

## O que falta antes de anunciar suporte universal

- Hospedar e proteger o backend LunarHavenX em domínio HTTPS.
- Completar e testar todos os endpoints Yggdrasil/authlib-injector e a rotação de tokens.
- Concluir e testar o plugin Paper opcional para redes que queiram aceitar contas LunarHavenX.
- Testar com servidores reais em modo online, Ely.by e offline, em cada versão suportada.
- Documentar para administradores que a integração é opcional e exige configuração do servidor.

## Estado atual do repositório

- Microsoft: o launcher já usa o fluxo de autenticação Microsoft existente; skins oficiais devem funcionar nos servidores que aceitam essa sessão.
- Ely.by: o launcher desktop prepara o authlib-injector; isso não garante que servidores oficiais aceitem a identidade Ely.by.
- Offline: identidade local, sem skin autenticada garantida.
- LunarHavenX: backend de desenvolvimento já aceita upload de skin e gera propriedade de textura assinada; plugin Paper e handshake de identidade inicial foram adicionados. Ainda faltam hospedagem segura, teste real com Paper e clients, interface de upload no launcher e suporte equivalente no módulo Fabric.
- A instalação de cliente atualmente cobre o módulo Forge 1.8.9; o módulo Fabric 1.21.1 ainda é separado.

Não compartilhe senhas, tokens de sessão ou arquivos de conta ao pedir suporte.
