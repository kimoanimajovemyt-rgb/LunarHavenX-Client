# LunarHavenX Client — política de PvP justo

## Princípio do produto

O LunarHavenX é um cliente independente para Minecraft Java, não um mod que o jogador precise instalar separadamente. Ele pode oferecer interface, HUD, ferramentas visuais, desempenho, personalização e ergonomia de entrada. A habilidade continua sendo do jogador: o cliente não deve decidir, automatizar ou ampliar ações de combate.

## Inspirações de produto

As referências escolhidas pelo projeto são:
1. Lunar Client — inspiração em categorias de HUD, experiência PvP, apresentação e ferramentas de cliente.
2. Badlion Client — inspiração em categorias de personalização, HUD e ferramentas visuais.
3. CMPACK Client — inspiração em categorias de recursos e experiência de cliente PvP.

Essas referências servem apenas para orientar categorias e necessidades do usuário. O LunarHavenX deve manter código, implementação, identidade visual, textos, ícones e recursos próprios. Não copiar código, assets, interfaces proprietárias, marcas ou elementos distintivos desses projetos.

## Permitido

- HUD configurável e informações que o próprio jogo/servidor disponibilize legitimamente.
- Contadores e indicadores visuais que não revelem informação oculta.
- Ajustes de interface, escala, posição, opacidade, FOV e sensibilidade dentro das opções normais do jogo.
- Perfis de controles para teclado/mouse, gamepad e toque, respeitando os bindings do jogador.
- Melhorias de desempenho, diagnóstico, estabilidade e acessibilidade.
- Cosméticos locais e identificação transparente do cliente, sem fingir ser outro produto.
- Exibição de ping, FPS e informações de sessão disponíveis legitimamente.

## Proibido

- Autoclicker, clicker automático, macros de combate, repetição artificial ou sequências de ataque automatizadas.
- Aim assist, aimbot, mira automática ou seleção automática de alvos.
- Reach ampliado, hitboxes alteradas, hitbox expansion, raio de interação/ataque modificado.
- Modificação de dano, knockback, velocidade de movimento, invulnerabilidade, cooldowns, temporização de ataques ou regras de combate.
- X-ray, radar de jogadores ocultos, ESP ou revelação de entidades/informações que o jogador não poderia legitimamente observar.
- Bypass de anticheat, ocultação de comportamento, falsificação de cliente, pacotes de combate manipulados ou evasão de verificações do servidor.
- Qualquer recurso que conceda vantagem competitiva automatizando habilidade, alterando mecânicas ou revelando informação oculta.

## Regras técnicas obrigatórias

1. Encaminhar ações de entrada pelos bindings e caminhos normais da versão Java selecionada.
2. Não fabricar eventos repetidos de ataque nem modificar a frequência de envio de ações.
3. Não substituir nem ignorar validações do cliente ou do servidor.
4. Em versões antigas, incluindo 1.8.9, respeitar exatamente a implementação original de combate e a autoridade do servidor.
5. Se um indicador depender de dados não disponíveis legitimamente, omiti-lo em vez de inferir ou revelar dados ocultos.
6. Manter os mesmos limites de fair play em Windows e Android; nenhum dispositivo recebe vantagens exclusivas.
7. Revisar cada recurso novo contra esta política antes de implementar e adicionar testes quando o comportamento puder afetar entrada ou combate.

## Critérios de aceitação para cada recurso PvP

- Descrever qual informação o recurso lê e de onde ela vem.
- Demonstrar que não automatiza decisão, mira, clique ou sequência de combate.
- Demonstrar que não altera alcance, hitboxes, dano, knockback, velocidade, cooldown ou temporização.
- Confirmar que não revela entidades ou dados ocultos.
- Testar que a entrada permanece compatível com o comportamento normal da versão e com as regras do servidor.
- Documentar limitações e não declarar compatibilidade sem teste.

## Estado

Esta política é normativa para novas funcionalidades. A existência deste documento não significa que o cliente completo ou todos os adaptadores de versão estejam implementados ou testados.
