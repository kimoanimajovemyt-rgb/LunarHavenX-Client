# LunarHavenX Identity & Skin Sync

## Objetivo

Oferecer um protocolo opcional para servidores Paper exibirem no TAB o client anunciado por cada jogador e distribuírem a skin da conta LunarHavenX autenticada.

## Componentes

1. **LunarHavenX Accounts** — cadastro, login, perfil, upload autenticado de PNG e propriedade Yggdrasil textures assinada.
2. **LunarHavenX Client** — envia sua identidade pelo canal LHX|Identity.
3. **LunarHavenX Paper Plugin** — lê a marca do client, atualiza o TAB e aplica a propriedade de textura do perfil autenticado.

## Protocolo de identidade

Canal legado: LHX|Identity.

Payload binário, na ordem:
- byte: versão do protocolo (atualmente 1).
- UTF: identificador do client (LunarHavenX).
- UTF: versão do client (por exemplo 0.5.9-alpha).

O plugin também observa MC|Brand e minecraft:brand para reconhecer marcas conhecidas de outros clients. A marca é uma declaração do próprio cliente: não é prova de autenticidade e pode ser falsificada. O plugin não deve usar essa informação para conceder permissões, privilégios ou vantagens.

## TAB

O plugin exibe uma etiqueta curta antes do nick, quando habilitado:
- [LHX]
- [Lunar]
- [Badlion]
- [CMPACK]
- [Forge]
- [Fabric]
- [Minecraft] ou [Outro]

O jogador pode ocultar sua própria etiqueta com /lhx identity off e reativá-la com /lhx identity on. O administrador pode desativar o recurso em show-client-identity-in-tab.

## Fluxo de skins

1. O usuário autentica uma conta LunarHavenX no servidor.
2. O plugin consulta o perfil pelo nome no endpoint Yggdrasil.
3. O plugin busca a propriedade textures assinada do perfil.
4. O Paper aplica a propriedade ao perfil do jogador sem trocar o UUID da sessão do servidor.
5. O Paper atualiza o perfil enviado aos clientes conectados.

O backend valida skins PNG de 64x64 ou 64x32, limita o tamanho do upload e associa o arquivo ao UUID da conta. O plugin não aceita URLs arbitrárias enviadas pelo jogador.

## Compatibilidade e limites

- O TAB de identidade requer o plugin no servidor. Em servidores sem o plugin, não existe um canal universal para forçar uma etiqueta no TAB.
- O handshake LunarHavenX é enviado pelo módulo Forge 1.8.9. Outros clients aparecem conforme a marca que anunciam; alguns podem ocultá-la ou usar marcas genéricas.
- Skins de domínio próprio precisam ser aceitas pelo cliente. Clients com configuração compatível com skinDomains/authlib-injector podem carregar o domínio LunarHavenX. Clients vanilla podem rejeitar URLs fora do domínio oficial de texturas e continuar mostrando a skin padrão.
- Servidores públicos não são modificados remotamente. O administrador precisa instalar e configurar o plugin, e o servidor precisa confiar no serviço de contas.
- A autenticação e a skin da conta LunarHavenX não falsificam sessão Microsoft, UUID premium ou assinatura Mojang.
- O recurso inicial do plugin foi compilado contra Paper 1.20.4; outras versões precisam de build e testes próprios.

## Configuração do plugin

Em plugins/LunarHavenX/config.yml:
- api-root: raiz HTTPS da API Yggdrasil, terminando em /api/yggdrasil/.
- show-client-identity-in-tab: habilita ou desabilita etiquetas do TAB.
- skin-sync-enabled: habilita ou desabilita aplicação da skin após login.

## Estado da implementação

Implementado no código:
- Manager Paper para identificar marca e atualizar o TAB.
- Canal de identidade enviado pelo mod Forge 1.8.9.
- Consulta de perfil Yggdrasil assinado e aplicação da propriedade textures após autenticação.
- Opção individual para ocultar a identificação no TAB.

Ainda necessário:
- Executar e corrigir os workflows de compilação do plugin e do mod.
- Testar com servidor Paper real e jogadores usando diferentes clients.
- Criar a tela de upload/seleção de skin no launcher desktop e no Android.
- Integrar o mesmo handshake ao módulo Fabric 1.21.1.
- Hospedar o serviço de contas com HTTPS, domínio de texturas permitido, monitoramento, backups e fluxo de recuperação de conta.
