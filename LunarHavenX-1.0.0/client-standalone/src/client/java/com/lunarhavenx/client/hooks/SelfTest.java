package com.lunarhavenx.client.hooks;

import com.lunarhavenx.client.gui.GuiLunarCosmetics;
import com.lunarhavenx.client.gui.GuiLunarHudEditor;
import com.lunarhavenx.client.gui.GuiLunarKeybinds;
import com.lunarhavenx.client.gui.GuiLunarMainMenu;
import com.lunarhavenx.client.gui.GuiLunarModules;
import com.lunarhavenx.client.gui.GuiLunarProfiles;
import com.lunarhavenx.client.gui.GuiLunarServers;
import com.lunarhavenx.client.gui.GuiLunarSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

/**
 * Autoteste de CI, ativo SÓ quando a variável de ambiente LHX_SELFTEST=1 existe (o jogador comum nunca a tem).
 * Dirige o jogo sozinho depois do menu: abre as telas do cliente, cria um mundo plano de teste, confere o HUD,
 * simula cliques, confere as teclas e recarrega os recursos (como F3+T). Cada resultado vira uma linha
 * "[LunarHavenX] selftest: ..." que o teste de fumaça do launcher lê.
 */
final class SelfTest {
   static final boolean ENABLED = "1".equals(System.getenv("LHX_SELFTEST"));

   private static final String LOGO = "textures/gui/lunarhavenx_logo.png";
   private static int step;
   private static int wait;
   private static int total;
   private static int screenIndex;
   private static int clicksBefore;

   private SelfTest() { }

   private static void log(String s) {
      System.out.println("[LunarHavenX] selftest: " + s);
   }

   private static boolean hasLogo(Minecraft mc) {
      try {
         mc.getResourceManager().getResource(new ResourceLocation("lunarhavenx", LOGO));
         return true;
      } catch(Throwable t) {
         return false;
      }
   }

   private static GuiScreen screen(int i) {
      switch(i) {
      case 0: return new GuiLunarSettings(null);
      case 1: return new GuiLunarModules(null);
      case 2: return new GuiLunarKeybinds(null);
      case 3: return new GuiLunarCosmetics(null);
      case 4: return new GuiLunarProfiles(null);
      case 5: return new GuiLunarServers(null);
      case 6: return new GuiLunarHudEditor(null);
      default: return null;
      }
   }

   /** Chamado a cada tick do cliente (Hooks.onTick). */
   static void tick() {
      ++total;
      if(wait > 0) {
         --wait;
         return;
      }
      Minecraft mc = Minecraft.getMinecraft();
      try {
         switch(step) {
         case 0: // espera o menu principal LunarHavenX
            if(mc.currentScreen instanceof GuiLunarMainMenu) {
               log("menu principal aberto");
               wait = 60;
               step = 1;
            } else if(total > 20 * 120) {
               log("FALHA: menu principal não abriu");
               step = 99;
            }
            break;
         case 1: // percorre as telas do cliente
            GuiScreen s = screen(screenIndex);
            if(s == null) {
               mc.displayGuiScreen(null);
               log("telas abertas: " + screenIndex);
               step = 2;
               break;
            }
            mc.displayGuiScreen(s);
            ++screenIndex;
            wait = 30;
            break;
         case 2: // cria o mundo de teste
            log("criando mundo plano de teste");
            // Na tela virtual a janela não tem foco e o jogo abriria o menu de pausa sozinho.
            mc.gameSettings.pauseOnLostFocus = false;
            mc.launchIntegratedServer("LHXTeste", "LHXTeste", new WorldSettings(12345L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            total = 0;
            step = 3;
            break;
         case 3: // espera entrar no mundo
            if(mc.thePlayer != null && mc.theWorld != null && mc.currentScreen != null && !(mc.currentScreen instanceof GuiLunarMainMenu)) {
               // menu de pausa ou tela de carregamento do mundo ainda aberta: fecha
               if(total > 20 * 5) {
                  mc.displayGuiScreen(null);
               }
            } else if(mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null) {
               log("no mundo");
               wait = 60;
               step = 4;
            } else if(total > 20 * 150) {
               log("FALHA: não entrou no mundo");
               step = 99;
            }
            break;
         case 4: // teclas registradas e cliques
            int keys = 0;
            for(KeyBinding k : mc.gameSettings.keyBindings) {
               if(k.getKeyCategory() != null && k.getKeyCategory().startsWith("LunarHavenX")) {
                  ++keys;
               }
            }
            log("teclas LunarHavenX na lista de controles: " + keys);
            clicksBefore = Hooks.leftClicks + Hooks.rightClicks;
            KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
            KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode());
            wait = 20;
            step = 5;
            break;
         case 5:
            log("cliques contados pelo gancho: " + (Hooks.leftClicks + Hooks.rightClicks - clicksBefore));
            log("HUD desenhado no mundo: " + Hooks.overlayDrawn);
            log("recursos próprios antes de recarregar: " + hasLogo(mc));
            mc.refreshResources();
            wait = 100;
            step = 6;
            break;
         case 6:
            log("recursos próprios depois de recarregar (F3+T): " + hasLogo(mc));
            wait = 40;
            step = 7;
            break;
         case 7:
            log("concluído");
            step = 99;
            break;
         default:
            break;
         }
      } catch(Throwable t) {
         log("FALHA no passo " + step + ": " + t);
         t.printStackTrace();
         step = 99;
      }
   }
}
