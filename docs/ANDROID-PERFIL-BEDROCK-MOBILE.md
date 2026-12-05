# Perfil Bedrock Mobile — especificação Android

## Objetivo

Adicionar ao LunarHavenX Client para Android um perfil opcional de controles inspirado na experiência de toque do Minecraft Bedrock. A implementação deve adaptar a interface e a entrada do Minecraft Java, sem incorporar código, arte ou componentes proprietários do Bedrock.

Este perfil é uma camada de entrada e apresentação. Não altera regras de combate do servidor, alcance, hitboxes, velocidade, knockback, cooldowns ou validação anticheat.

## Escopo funcional

### 1. Controles touch configuráveis

- Analógico virtual de movimento com posição, tamanho e opacidade ajustáveis.
- Botões independentes para pular, agachar, correr, atacar, usar/interagir e soltar item, conforme suporte do motor e da versão.
- Layouts selecionáveis: clássico, dividido e compacto.
- Editor de HUD com arrastar e redimensionar; zonas de toque não podem bloquear menus ou gestos do Android.
- Multitoque: mover a câmera enquanto outro dedo mantém uma ação, respeitando a entrada nativa do motor.
- Botão de restaurar layout padrão e perfis por versão.

### 2. Câmera, sensibilidade e FOV

- Sensibilidade de câmera ajustável, com eixo horizontal/vertical separado e opção de inverter eixo vertical.
- Curva de resposta e zona morta ajustáveis para toque e gamepad, quando suportadas pelo motor.
- FOV configurável por perfil; o valor final precisa respeitar os limites e a implementação da versão Java selecionada.
- Pré-visualização e botão para restaurar valores padrão.
- Persistência local das preferências, sem sincronizar credenciais ou dados sensíveis.

### 3. Gamepad e teclado/mouse

- Preservar a detecção de controles Android já iniciada.
- Permitir remapeamento de botões, inversão de eixos e ajuste de zona morta.
- Perfis independentes para toque, controle e teclado/mouse.
- Encaminhar os eventos ao motor Java apenas quando sua integração estiver disponível.

## Referência da Preview/Beta Bedrock 27.0.20

Notas oficiais publicadas em 2 de dezembro de 2026:
https://feedback.minecraft.net/hc/en-us/articles/50854070328845-Minecraft-Beta-Preview-27-0-20

Pontos relevantes para orientar a experiência mobile:

- A correção de botões de toque que podiam continuar pressionados depois de retirar o dedo inspira uma regra obrigatória do LunarHavenX: todo pointer/touch precisa liberar sua ação ao receber cancelamento, perder foco ou sair da tela.
- A correção de atraso entre ações de usar/interagir inspira testes de latência e de sequência de entradas. O cliente não deve remover cooldowns do jogo nem acelerar ações além das regras normais.
- A Preview ajusta, em mundos com versão base 1.27.0 ou superior, a medição de alcance de ataque/interação de mobs para considerar o ponto mais próximo da hitbox, em vez dos pés. Isso é lógica do jogo Bedrock e não será reproduzida como alteração de alcance no cliente Java.
- A interface Bedrock 27.0.20 também ajusta a apresentação de indicadores de cooldown para que overlays de hotbar/off-hand indiquem cooldowns de uso de item, não cooldowns de ataque. O LunarHavenX pode oferecer uma HUD informativa, sem inventar cooldowns nem alterar o combate.

A nota 27.0.20 não anuncia uma reformulação geral do PvP. Portanto, o perfil será descrito como controles e HUD inspirados no Bedrock mobile, e não como uma cópia do sistema de combate Bedrock.

## Critérios de aceitação

1. Um toque pressionado e depois cancelado nunca deixa um botão virtual preso.
2. Multitoque permite movimentar e controlar a câmera simultaneamente.
3. Sensibilidade, FOV, tamanho/posição/opacidade dos botões são salvos e restaurados corretamente.
4. Mudanças de perfil não alteram atributos ou pacotes de combate enviados ao servidor.
5. Toque, gamepad e teclado/mouse não geram entradas duplicadas.
6. Validar em aparelho físico Android e em pelo menos uma versão Java integrada antes de declarar o recurso pronto.

## Estado

Especificação de produto. O aplicativo Android ainda não possui o motor Minecraft Java integrado; portanto, a implementação inicial poderá salvar e pré-visualizar os ajustes, mas não aplicá-los dentro do jogo até a integração do motor e os testes de runtime.
