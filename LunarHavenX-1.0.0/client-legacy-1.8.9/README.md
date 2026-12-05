# LunarHavenX — bridge legado 1.8.9

Este módulo é a primeira peça de compatibilidade para a geração Java 8 do Minecraft 1.8.9.

## Por que é isolado?

O Client Core moderno utiliza recursos de linguagem e bytecode mais recentes. O processo legado pode precisar executar com Java 8, então este módulo não depende do Client Core e compila com `--release 8`.

## Componentes

- `LegacyPvpSnapshot`: modelo imutável com FPS, ping, CPS, teclas, coordenadas, vida, armadura, efeitos e tempo de sessão.
- `LegacyBridgeCodec`: protocolo binário local com assinatura e versão, validação de dados e limites de tamanho.
- `LegacyBridgeChannel`: framing por stdin/stdout do processo filho, com comprimento prefixado, limite de frame e rejeição de cabeçalho truncado.

## Estado

- [x] Estrutura de módulo isolado.
- [x] Compilação de bytecode Java 8 configurada.
- [x] Snapshot neutro de métricas PvP.
- [x] Codec versionado e validação de pacotes.
- [x] Framing por streams locais e validação de frames.
- [x] Testes offline adicionados ao projeto.
- [ ] Conectar os streams ao processo real do jogo/runtime.
- [ ] Coleta de métricas a partir da sessão real 1.8.9.
- [ ] Renderização HUD e editor no jogo.
- [ ] Testes de instalação e multiplayer.

Este módulo ainda não é um cliente 1.8.9 jogável e não deve ser apresentado como tal. O protocolo define a fronteira de compatibilidade; a integração com o jogo e com o runtime próprio vem na próxima etapa.

## Segurança

O protocolo foi desenhado para transporte local iniciado pelo launcher. Não abre portas de rede, não transporta tokens de conta e não contém recursos de automação de combate ou evasão de anticheat.
