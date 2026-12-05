# Tela de carregamento e TAB — LunarHavenX Client

Este documento define a implementação planejada para o cliente próprio. A integração visual só será considerada concluída depois de compilação, execução e testes em servidor.

## 1. Tela de carregamento exclusiva

### Identidade visual
- Marca: LunarHavenX Client, com identidade original.
- Paleta: preto/grafite, prata e vermelho de destaque.
- Elemento central: símbolo original de infinito integrado ao logotipo LHX.
- Fundo escuro com detalhes geométricos discretos; sem reproduzir telas, logotipos ou artes de outros clientes.
- Indicador de progresso animado e texto de status da etapa atual.
- Versão do cliente e versão do Minecraft selecionada em área secundária.

### Etapas exibidas
1. Inicialização do LunarHavenX.
2. Verificação do runtime e dos arquivos oficiais do Minecraft.
3. Preparação da versão e dos recursos.
4. Carregamento dos módulos nativos do cliente.
5. Entrada no menu principal.

O progresso deve refletir etapas reais. Não usar porcentagens falsas nem declarar que o jogo está pronto antes do runtime confirmar.

### Arquitetura
A tela pertence ao launcher/runtime próprio, não ao adaptador Fabric de referência. O componente visual deve receber eventos de progresso do inicializador por uma interface independente da versão do Minecraft. Deve existir tratamento de erro com mensagem compreensível e opção de tentar novamente ou abrir o registro técnico.

## 2. TAB com identificação de clientes

### Objetivo
Exibir a lista de jogadores e, quando houver informação confiável, uma identificação do cliente utilizado por cada jogador. A identificação deve funcionar nos dois sentidos: usuários do LunarHavenX podem visualizar clientes compatíveis de outros jogadores, e esses jogadores podem identificar o LunarHavenX.

### Limite técnico importante
Um cliente Minecraft não consegue descobrir de forma confiável o software de todos os outros jogadores apenas olhando a lista TAB. O nome do cliente normalmente é informação local ou uma mensagem de marca enviada ao servidor. Em servidores sem suporte, essa informação não é necessariamente retransmitida aos demais clientes.

Portanto, a TAB deve separar:
- **Identificado:** informação anunciada por protocolo compatível e validada pelo servidor.
- **Não informado:** o servidor não forneceu identificação.
- **Não verificado:** houve um anúncio, mas não existe validação suficiente.

Nunca inferir o cliente por skin, capa, nome, aparência, versão ou comportamento do jogador.

### Protocolo de interoperabilidade
- Definir um identificador de canal e um formato de mensagem públicos e documentados para o LunarHavenX.
- Anunciar somente marca e versão pública do cliente; nunca enviar tokens, dados de conta ou identificadores privados.
- Criar um plugin opcional de servidor que receba os anúncios dos jogadores e publique uma lista resumida e validada para os clientes conectados.
- Permitir que clientes de terceiros integrem o protocolo sem depender do LunarHavenX.
- Não exigir plugin para jogar: sem suporte do servidor, a TAB continua funcionando normalmente, mas mostra “Não informado”.
- Respeitar as regras do servidor e não tentar contornar bloqueios de mensagens ou sistemas antitrapaça.

### Campos da TAB
- Nome e status do jogador.
- Ping, quando fornecido pelo servidor.
- Identificação pública do cliente, quando validada.
- Indicador neutro “Não informado” quando não houver dados.
- Ícone original do LunarHavenX apenas para jogadores identificados pelo protocolo; ícones de terceiros só com especificação pública e autorização adequada.

### Privacidade e segurança
A identificação é uma declaração de software, não uma prova de identidade. Não coletar localização, e-mail, conta, endereço IP ou outros dados privados para preencher a TAB. Não permitir que um jogador falsifique a marca de outro cliente como se fosse verificada. O servidor deve controlar a distribuição dos dados e limitar o tamanho e a frequência das mensagens.

## 3. Critérios de conclusão
- Tela de carregamento testada no launcher e no runtime próprio.
- Transições reais entre as etapas, inclusive erro e recuperação.
- TAB testada em mundo local, servidor sem plugin e servidor com plugin.
- Jogadores de clientes compatíveis aparecem identificados; jogadores sem anúncio aparecem como “Não informado”.
- Testes de compatibilidade com versões alvo e confirmação de que a TAB padrão continua funcional.
- Nenhuma promessa de compatibilidade universal sem testes reais.

## 4. Sequência de implementação
1. Finalizar HUD independente e editor de widgets.
2. Integrar e validar os adaptadores das versões alvo.
3. Completar o runtime próprio e a inicialização do jogo.
4. Implementar a tela de carregamento no launcher/runtime.
5. Implementar o protocolo público, plugin de servidor e TAB estendida.
6. Executar testes e só então preparar os pacotes de distribuição.
