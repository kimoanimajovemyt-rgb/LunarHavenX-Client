# LunarHavenX — compatibilidade com Winlator, GameHub e GameNative

## Objetivo

Criar uma edição móvel leve do launcher, com interface Android nativa, e manter um pacote Windows portátil para testes em camadas de compatibilidade Android. Não existe um único binário que seja simultaneamente APK Android e EXE Windows.

## Componentes do projeto

- **APK Android nativo:** usar o módulo `launcher-android/` (base Zalith Launcher 2) como ponto de partida. É a opção recomendada para executar Minecraft Java no Android; não depende de Wine/Box64 para a interface do launcher.
- **EXE/portable Windows:** usar o módulo desktop Swing e seu runtime Windows x64 empacotado. Esse pacote pode ser testado em ambientes Wine/Box64/FEX, mas não há garantia de que todas as funções do launcher ou o runtime Java funcionem em cada ambiente.
- **Minecraft Bedrock:** é um cliente/plataforma separado. Nem Wine nem a versão Windows do launcher transformam o APK em um cliente Bedrock; precisa de implementação Bedrock própria e autenticação Xbox/Microsoft válida.
- **Horizon/Rust Edition:** só poderá ser iniciado quando houver uma interface de instalação/execução suportada pelo próprio projeto. Não presumir compatibilidade por ser um programa Windows.

## Diferenças entre os ambientes

### Winlator

Winlator executa aplicações Windows x86/x64 por meio de Wine e tradução de CPU (Box64/Box86). A documentação do projeto recomenda configurações por aplicativo e observa que o desempenho depende do processador, GPU, driver e versão do ambiente. O LunarHavenX deve ser testado como aplicativo Windows x64 independente, sem exigir DirectX ou aceleração 3D para a tela do launcher.

Perfil inicial de teste:
- container Windows x86_64;
- resolução inicial 960×540 em aparelhos modestos; 1280×720 apenas se a interface e o aparelho mantiverem estabilidade;
- Box64 em preset padrão/compatibilidade primeiro; experimentar Performance apenas após confirmar estabilidade;
- manter o launcher em 2D e limitar animações, sombras e efeitos de fundo;
- instalar apenas dependências realmente exigidas pelo runtime; não distribuir DLLs aleatórias.

### GameHub

GameHub é um ambiente Android para jogos/aplicações Windows com sua própria integração e versões de camadas de compatibilidade. A possibilidade de importar e manter um launcher Java genérico depende da versão do GameHub. Não declarar suporte oficial antes de testar instalação, abertura, login, download de arquivos e inicialização do jogo.

### GameNative

GameNative é orientado principalmente a bibliotecas de jogos (Steam, Epic, GOG e Amazon) e aplica configurações por jogo. Não presumir que ele aceite qualquer launcher Windows arbitrário como um jogo importado. A integração deve ser considerada experimental até existir um caminho oficialmente suportado e testes reproduzíveis.

## Perfis de desempenho implementados no launcher desktop

O launcher desktop agora oferece três perfis selecionáveis na interface:

- **Padrão (equilibrado):** mantém o G1GC e respeita a memória configurada pelo usuário.
- **Baixo consumo:** limita a memória do Minecraft a 2 GB e usa SerialGC para reduzir a quantidade de threads de coleta.
- **Compatibilidade (Winlator / GameHub):** limita a memória do Minecraft a 3 GB e usa SerialGC como configuração conservadora para testes em camadas de tradução.

O perfil é salvo em `launcher.json`. Os limites são tetos, não alocação automática. O usuário ainda deve escolher uma quantidade compatível com a RAM disponível. Esses ajustes reduzem a pressão de memória e threads, mas não garantem maior FPS e não corrigem incompatibilidades de Wine/Box64, drivers ou runtimes.

O seletor está no launcher Windows. Ele não altera o APK Android nativo e não deve ser interpretado como configuração interna do GameNative.

## Recomendações iniciais para o Samsung Galaxy A30s

O aparelho será usado como primeiro alvo de teste, mas há variantes de memória diferentes. Começar pelo APK Android nativo, fechar aplicativos pesados em segundo plano e testar uma versão vanilla antes de adicionar Forge/mods. Registrar a variante de RAM, versão do Android e temperatura percebida durante o teste. Não usar um valor fixo de RAM como universal para todas as variantes.

Para Winlator/GameHub, começar com resolução 960×540 e perfil Compatibilidade. Só aumentar resolução ou memória após confirmar estabilidade. Não manter o launcher e o Minecraft simultaneamente abertos em múltiplos containers.

## Otimizações no LunarHavenX

1. Preferir o APK nativo no Android sempre que disponível.
2. Usar uma tela inicial simples, sem vídeo de fundo, blur ou animações contínuas.
3. Carregar imagens e texturas em resolução adequada ao tamanho exibido; usar cache limitado.
4. Não manter processos de monitoramento em segundo plano quando o launcher estiver ocioso.
5. Fazer downloads em fila, com retomada e verificação de hash.
6. Permitir ao usuário reduzir efeitos visuais e limitar FPS da interface.
7. Não baixar nem iniciar runtimes, mods ou executáveis sem confirmação e validação de integridade.
8. Não armazenar senhas Microsoft. Usar OAuth oficial e armazenamento seguro de tokens no Android.
9. Manter configurações separadas por ambiente; nunca aplicar opções de Box64/Winlator ao APK Android nativo.
10. Publicar perfis de desempenho como recomendações selecionáveis, nunca forçar valores universais que possam causar instabilidade ou superaquecimento.

## Plano de validação

Cada ambiente precisa de uma matriz de testes independente:

| Teste | APK Android nativo | Winlator | GameHub | GameNative |
|---|---|---|---|---|
| Instalar/abrir launcher | obrigatório | teste EXE | experimental | experimental |
| Login Microsoft | validar no Android | validar fluxo do EXE | validar fluxo do EXE | validar fluxo do EXE |
| Login LunarHavenX | validar no Android | validar fluxo do EXE | validar fluxo do EXE | validar fluxo do EXE |
| Download de versão | obrigatório | obrigatório | obrigatório se suportado | obrigatório se suportado |
| Iniciar Minecraft Java | validar runtime Android | validar runtime Windows | validar runtime Windows | validar runtime Windows |
| Gamepad/toque | Android nativo | mapear controles | mapear controles | mapear controles |
| Suspender/retomar | obrigatório | obrigatório | obrigatório | obrigatório |

Registrar para cada teste: modelo do dispositivo, SoC/GPU, RAM, versão Android, versão do ambiente, versão Wine/Box64/FEX, resultado e log sem tokens pessoais.

## Estado

Este documento define a arquitetura e os critérios de aceitação. Ele não declara que o EXE atual já funciona em Winlator, GameHub ou GameNative. É necessário executar os testes reais em cada ambiente antes de anunciar compatibilidade. A compatibilidade com GameNative é especialmente experimental porque o projeto é centrado em bibliotecas de jogos, não em launchers genéricos.

## Referências técnicas

- Winlator: https://github.com/winebox64/winlator
- GameNative: https://github.com/utkarshdalal/GameNative
- GameHub: https://www.gamesir.com/ (aplicativo e suporte variam por versão)
