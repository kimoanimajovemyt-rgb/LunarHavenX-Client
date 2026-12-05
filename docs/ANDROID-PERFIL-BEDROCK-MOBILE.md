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

A referência serve apenas para orientar qualidade de interação mobile:

- A regra de liberar uma ação quando o toque é cancelado, perde foco ou sai da tela é obrigatória para evitar botões virtuais presos.
- A latência entre ações de usar/interagir deve ser testada sem remover cooldowns ou acelerar ações além das regras normais.
- Ajustes de alcance e hitbox específicos do Bedrock não serão reproduzidos no Java.
- Indicadores de cooldown devem ser informativos e corresponder aos dados reais da versão Java, sem alterar combate.

A nota 27.0.20 não é tratada como uma reformulação geral do PvP. O perfil é de controles e HUD mobile inspirados no Bedrock, não uma cópia do sistema de combate Bedrock.

## Integridade do PvP e compatibilidade com servidores

O perfil não modifica alcance, hitboxes, velocidade, knockback, cooldowns, dano, invulnerabilidade, temporização de ataques, pacotes de combate ou validação anticheat. Não adiciona autoclicker, macros de combate, aim assist, radar oculto, x-ray ou bypass de anticheat.

As entradas são equivalentes às ações normais do jogador e passam pelas regras da versão Java em execução. O objetivo é conforto e acessibilidade de controle, não vantagem artificial.

## Critérios de aceitação

1. Um toque pressionado e depois cancelado nunca deixa um botão virtual preso.
2. Multitoque permite movimentar e controlar a câmera simultaneamente.
3. Sensibilidade, FOV e tamanho/posição/opacidade dos botões são salvos e restaurados corretamente.
4. Mudanças de perfil não alteram atributos ou pacotes de combate enviados ao servidor.
5. Toque, gamepad e teclado/mouse não geram entradas duplicadas.
6. O cliente conecta diretamente a servidores Java, sem ponte ou protocolo Bedrock.
7. Validar em aparelho físico Android e em pelo menos uma versão Java integrada antes de declarar o recurso pronto.

## Estado atual

**Implementado na camada do aplicativo:** tela de configuração de controles Java Mobile, seleção de layout (clássico/dividido/compacto), ajuste de tamanho do analógico e botões, opacidade, sensibilidade horizontal/vertical, FOV, inversão do eixo vertical e visibilidade dos botões de ação. As preferências podem ser salvas localmente e carregadas novamente; a tela inclui uma prévia visual do HUD.

**Ainda pendente:** arrastar livremente os elementos do HUD, transformar os controles virtuais em entradas reais de toque, encaminhar sensibilidade/FOV ao jogo em execução e integrar gamepad/toque ao motor Minecraft Java. A tela de gamepad existente ainda valida eventos Android, mas não controla o personagem. O motor Minecraft Java também não está integrado. Não anunciar os controles como jogáveis até passar por testes reais no aparelho e em uma versão Java.
