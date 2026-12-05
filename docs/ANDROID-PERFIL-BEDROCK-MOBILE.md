# Perfil de controles Java Mobile — especificação Android

## Objetivo

Adicionar ao LunarHavenX Client para Android um perfil opcional de controles e HUD inspirado na experiência de toque do Minecraft Bedrock. O LunarHavenX continua sendo exclusivamente um cliente de Minecraft Java Edition: o perfil adapta a entrada e a apresentação no celular, sem transformar o jogo em Bedrock.

A inspiração é de usabilidade mobile, não uma implementação do código, protocolo, interface proprietária ou regras internas do Bedrock.

## Decisão de arquitetura: Java Edition sem ponte Bedrock

O escopo do LunarHavenX **não inclui**:

- Geyser, Floodgate ou qualquer ponte Bedrock ↔ Java integrada ao cliente.
- Emulação ou tradução do protocolo de rede Bedrock.
- Proxy, encaminhador ou conversor para permitir que servidores Java recebam conexões Bedrock.
- Reprodução das regras de combate Bedrock dentro do Minecraft Java.

O cliente inicia Minecraft Java e conecta-se a servidores Java usando a rede e o protocolo normais da versão selecionada. A compatibilidade com um servidor depende da versão Java e das regras desse servidor, não de uma ponte Bedrock.

## Escopo funcional

### 1. Controles touch configuráveis

- Analógico virtual de movimento com posição, tamanho e opacidade ajustáveis.
- Botões independentes para pular, agachar, correr, atacar, usar/interagir e soltar item, conforme suporte do motor e da versão.
- Layouts selecionáveis: clássico, dividido e compacto.
- Editor de HUD com arrastar e redimensionar; zonas de toque não podem bloquear menus ou gestos do Android.
- Multitoque: mover a câmera enquanto outro dedo mantém uma ação, respeitando a entrada nativa do motor.
- Botão para restaurar o layout padrão e perfis por versão Java.
- Opção para ocultar ou reposicionar elementos na tela, sem encobrir informações importantes.

### 2. Câmera, sensibilidade e FOV

- Sensibilidade de câmera ajustável, com eixo horizontal/vertical separado e opção de inverter o eixo vertical.
- Curva de resposta e zona morta ajustáveis para toque e gamepad, quando suportadas pelo motor.
- FOV configurável por perfil; o valor final respeita os limites e a implementação da versão Java selecionada.
- Pré-visualização e botão para restaurar valores padrão.
- Persistência local das preferências, sem sincronizar credenciais ou dados sensíveis.

### 3. Gamepad e teclado/mouse

- Preservar a detecção de controles Android já iniciada.
- Permitir remapeamento de botões, inversão de eixos e ajuste de zona morta.
- Perfis independentes para toque, controle e teclado/mouse.
- Encaminhar os eventos ao motor Java apenas quando sua integração estiver disponível.
- Evitar entradas duplicadas quando mais de um método de controle estiver conectado.

### 4. HUD informativa para PvP

- Indicadores opcionais de FPS, ping, coordenadas e status de entrada, conforme os dados realmente disponíveis.
- Indicador visual de cooldown apenas quando a versão/motor expuser esse dado de forma confiável.
- Elementos reposicionáveis e redimensionáveis.
- Nenhum indicador poderá revelar jogadores ocultos, informações não disponíveis ao jogador ou dados privilegiados do servidor.

## Referência da Preview/Beta Bedrock 27.0.20

Notas oficiais:
https://feedback.minecraft.net/hc/en-us/articles/50854070328845-Minecraft-Beta-Preview-27-0-20

A publicação oficial foi publicada em **2 de dezembro de 2026** e identifica 27.0.20 como Beta & Preview (versão de testes, sujeita a instabilidade), não como lançamento estável definitivo de 2027.

Mudanças verificadas nas notas oficiais que são relevantes para a experiência mobile:

- **Entrada Use:** novas pressões de Use não devem ser bloqueadas por um atraso de entrada herdado da ação anterior. Isso não remove cooldowns de itens nem restrições para abrir inventário. No Java, o LunarHavenX deve evitar bloqueios artificiais na camada de interface, mas respeitar integralmente o cooldown e a resposta do jogo/servidor.
- **Botões touch presos:** foi corrigido um caso em que botões de toque podiam continuar pressionados após o dedo ser levantado enquanto os controles estavam ocultos. Nosso requisito é liberar a ação em UP, CANCEL, perda de foco, pausa e ocultação/desanexação do HUD.
- **Sliders:** arrastar a barra deve mover o indicador continuamente, em vez de atualizar apenas ao soltar. A tela Compose atualiza os valores durante onValueChange; os valores só são persistidos quando o usuário toca em Salvar.
- **Notificação de besta:** a correção de notificação atrasada de conclusão de recarga não deve fazer a próxima entrada Use ser descartada. A integração Java deverá testar sequências rápidas sem contornar regras do item.
- **Cooldown na hotbar:** a nota esclarece que os overlays da hotbar/off-hand indicam cooldown de uso de item, não cooldown de ataque. Se o motor Java fornecer dados confiáveis, a HUD deve manter esses conceitos separados; não inferir cooldown de ataque a partir do overlay de uso.
- **Alcance de ataque/interação:** a 27.0.20 altera o cálculo para o ponto mais próximo da hitbox de mobs, em mundos com versão-base 1.27.0 ou superior. É uma regra de gameplay Bedrock e fica explicitamente fora do escopo do cliente Java.

Fonte oficial:
https://feedback.minecraft.net/hc/en-us/articles/50854070328845-Minecraft-Beta-Preview-27-0-20

A nota 27.0.20 não é tratada como uma reformulação geral do PvP nem como uma nova configuração completa de controles. O LunarHavenX adota os princípios de resposta de entrada, cancelamento seguro e clareza de interface; não copia regras de combate ou protocolo Bedrock.

## Perfil específico: Minecraft Java 1.8.9

O perfil 1.8.9 reutiliza a camada visual e o rastreamento multitoque, mas deve possuir um adaptador de entrada próprio para o cliente/motor legado. Não presumir que o caminho de entrada das versões modernas seja compatível com 1.8.9.

Requisitos do perfil:
- Respeitar os atalhos configurados pelo jogador; os rótulos e ações dos botões touch representam ações do jogo, não teclas fixas impostas pelo LunarHavenX.
- Encaminhar movimento, pulo, agachar, correr, ataque, uso/interação e soltar item pela camada de entrada normal da instância Java 1.8.9.
- Preservar o comportamento de ataque, intervalo entre ataques, alcance, hitboxes, dano, knockback, invulnerabilidade e validações do servidor exatamente como fornecidos pelo jogo e pelo servidor.
- Não adicionar clique automático, repetição artificial de ataque, macros, assistência de mira, alteração de temporização ou geração de pacotes de combate.
- Manter multitoque para movimentação e câmera simultâneas; liberar ações em UP/CANCEL, pausa, perda de foco e ocultação/desanexação do HUD.
- Manter configurações touch separadas por versão, para que preferências da 1.8.9 não sobrescrevam perfis de versões modernas.

Critérios de validação 1.8.9:
1. Confirmar que cada botão touch aciona a mesma ação que o atalho correspondente configurado no jogo.
2. Confirmar que soltar ou cancelar um toque sempre libera a ação.
3. Confirmar que dois ou mais dedos não liberam acidentalmente ações uns dos outros.
4. Comparar o comportamento em servidor de teste com teclado/mouse e touch, sem modificar regras ou temporização de combate.
5. Só declarar o perfil jogável após integração com o motor 1.8.9 e teste em aparelho Android físico.

**Estado:** especificação definida; adaptador 1.8.9 e integração com o motor ainda não implementados. A interface de configuração e o estado multitoque, isoladamente, não significam que o cliente já execute Minecraft Java no Android.

## Integridade do PvP e compatibilidade com servidores

O perfil não modifica alcance, hitboxes, velocidade, knockback, cooldowns, dano, invulnerabilidade, temporização de ataques, pacotes de combate ou validação anticheat. Não adiciona autoclicker, macros de combate, aim assist, radar oculto, x-ray ou bypass de anticheat.

As entradas são equivalentes às ações normais do jogador e passam pelas regras da versão Java em execução. O objetivo é conforto e acessibilidade de controle, não vantagem artificial.

## Critérios de aceitação

1. Um toque pressionado e depois cancelado nunca deixa um botão virtual preso; ocultar o HUD, pausar ou perder foco libera todas as ações ativas.
2. Multitoque permite movimentar e controlar a câmera simultaneamente.
3. Sensibilidade, FOV e tamanho/posição/opacidade dos botões são salvos e restaurados corretamente.
4. Mudanças de perfil não alteram atributos ou pacotes de combate enviados ao servidor.
5. Toque, gamepad e teclado/mouse não geram entradas duplicadas.
6. O cliente conecta diretamente a servidores Java, sem ponte ou protocolo Bedrock.
7. Validar em aparelho físico Android e em pelo menos uma versão Java integrada antes de declarar o recurso pronto.

## Estado atual

**Implementado na camada do aplicativo:** tela de configuração de controles Java Mobile, seleção de layout (clássico/dividido/compacto), ajuste de tamanho do analógico e botões, opacidade, sensibilidade horizontal/vertical, FOV, inversão do eixo vertical e visibilidade dos botões de ação. As preferências podem ser salvas localmente e carregadas novamente; a tela inclui uma prévia visual do HUD.

**Implementado como fundação de entrada:** MobileTouchInputState rastreia múltiplos ponteiros, permite liberar cada dedo separadamente e limpa todas as ações quando o HUD é ocultado. O componente MobileTouchActionButton implementa o ciclo de pressionar/manter/soltar e libera o ponteiro em UP ou cancelamento da composição. Ele expõe um callback para o futuro adaptador de entrada Java, mas ainda não está conectado ao HUD em jogo nem ao motor Java.

**Ainda pendente:** arrastar livremente os elementos do HUD, ligar o callback dos botões ao mapeamento de teclas/ações normais da versão Java em execução, encaminhar sensibilidade/FOV ao jogo e integrar gamepad/toque ao motor Minecraft Java. A tela de gamepad existente ainda valida eventos Android, mas não controla o personagem. O motor Minecraft Java também não está integrado. Não anunciar os controles como jogáveis até passar por testes reais no aparelho e em uma versão Java.
