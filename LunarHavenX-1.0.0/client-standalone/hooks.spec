# Ganchos do cliente LunarHavenX no Minecraft 1.8.9 (SEM Forge), escritos com os nomes MCP stable_22.
# O build (McTool hooks) traduz para os nomes ofuscados e gera lhx-hooks.txt, lido pelo HookTransformer.
# Formato: QUANDO|classe|metodo+descritor|metodoEmHooks|descritorDoGancho[|campo|tipoDoCampo]
#   START        no início do método
#   END          antes de cada return
#   ARG1         troca o 1º argumento pelo valor devolvido pelo gancho
#   START_FIELD  no início, passando this.campo ao gancho

# recursos próprios (texturas/idiomas) como pacote de recursos padrão
START_FIELD|net/minecraft/client/Minecraft|startGame()V|addResourcePack|(Ljava/util/List;)V|defaultResourcePacks|Ljava/util/List;
# teclas e ajustes iniciais
END|net/minecraft/client/Minecraft|startGame()V|onStarted|()V
# tick do cliente
END|net/minecraft/client/Minecraft|runTick()V|onTick|()V
# HUD
END|net/minecraft/client/gui/GuiIngame|renderGameOverlay(F)V|onRenderOverlay|()V
# telas próprias (menu principal, carregamento, chat)
ARG1|net/minecraft/client/Minecraft|displayGuiScreen(Lnet/minecraft/client/gui/GuiScreen;)V|onGuiOpen|(Lnet/minecraft/client/gui/GuiScreen;)Lnet/minecraft/client/gui/GuiScreen;
# contador de CPS
START|net/minecraft/client/Minecraft|clickMouse()V|onLeftClick|()V
START|net/minecraft/client/Minecraft|rightClickMouse()V|onRightClick|()V
