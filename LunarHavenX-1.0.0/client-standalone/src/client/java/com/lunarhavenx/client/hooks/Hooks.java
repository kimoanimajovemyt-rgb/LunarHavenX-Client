package com.lunarhavenx.client.hooks;

import com.lunarhavenx.client.gui.GuiLunarChat;
import com.lunarhavenx.client.gui.GuiLunarLoading;
import com.lunarhavenx.client.gui.GuiLunarMainMenu;
import com.lunarhavenx.client.hud.LunarHudOverlay;
import com.lunarhavenx.client.input.LunarKeybindManager;
import com.lunarhavenx.client.mobile.LunarMobileCompatibility;
import java.io.File;
import java.util.List;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.FileResourcePack;

/**
 * Pontos de ligação do cliente LunarHavenX com o Minecraft, SEM Forge.
 * O {@code HookTransformer} (pacote tweak) injeta chamadas a estes métodos estáticos nos métodos do jogo
 * listados em {@code lhx-hooks.txt} (gerado no build com os nomes ofuscados). Cada método aqui nunca
 * deve lançar exceção para o jogo: um erro no cliente não pode derrubar o Minecraft.
 */
public final class Hooks {
   private static boolean loadingScreenShown;
   private static boolean tickLogged;
   private static boolean overlayLogged;
   static volatile boolean overlayDrawn;
   static volatile int leftClicks;
   static volatile int rightClicks;
   private static boolean started;
   private static LunarHudOverlay hud;

   private Hooks() { }

   private static void log(String text) {
      System.out.println("[LunarHavenX] gancho: " + text);
   }

   /** Início de Minecraft.startGame: registra o JAR do cliente como pacote de recursos (texturas/idiomas). */
   public static void addResourcePack(List packs) {
      try {
         File jar = findOwnJar();
         if(jar == null) {
            log("AVISO: JAR do cliente não encontrado, recursos próprios indisponíveis");
            return;
         }
         packs.add(new FileResourcePack(jar));
         log("recursos registrados (" + jar.getName() + ")");
      } catch(Throwable t) {
         t.printStackTrace();
      }
   }

   /** Fim de Minecraft.startGame: teclas e ajustes iniciais (antes feitos no FMLInitializationEvent). */
   public static void onStarted() {
      try {
         LunarKeybindManager.get().register();
         LunarMobileCompatibility.applyRecommendedSettings();
         LunarMobileCompatibility.prepareClientTick();
         hud = new LunarHudOverlay();
         started = true;
         log("jogo iniciado, teclas LunarHavenX registradas");
      } catch(Throwable t) {
         t.printStackTrace();
      }
   }

   /** Fim de Minecraft.runTick (antes ClientTickEvent fase END). */
   public static void onTick() {
      if(!started) {
         return;
      }
      try {
         LunarMobileCompatibility.prepareClientTick();
         LunarKeybindManager.get().tick();
         if(SelfTest.ENABLED) {
            SelfTest.tick();
         }
         if(!tickLogged) {
            tickLogged = true;
            log("tick ativo");
         }
      } catch(Throwable t) {
         t.printStackTrace();
      }
   }

   /** Fim de GuiIngame.renderGameOverlay (antes RenderGameOverlayEvent.Post ALL). */
   public static void onRenderOverlay() {
      if(hud == null) {
         return;
      }
      try {
         Minecraft mc = Minecraft.getMinecraft();
         hud.onRender(new ScaledResolution(mc));
         overlayDrawn = true;
         if(!overlayLogged) {
            overlayLogged = true;
            log("HUD desenhado");
         }
      } catch(Throwable t) {
         t.printStackTrace();
      }
   }

   /** Início de Minecraft.displayGuiScreen: devolve a tela que deve ser aberta (antes GuiOpenEvent). */
   public static GuiScreen onGuiOpen(GuiScreen gui) {
      try {
         if(gui instanceof GuiChat && !(gui instanceof GuiLunarChat)) {
            return new GuiLunarChat();
         }
         if(gui instanceof GuiMainMenu) {
            if(!loadingScreenShown) {
               loadingScreenShown = true;
               log("tela de carregamento LunarHavenX aberta");
               return new GuiLunarLoading();
            }
            return new GuiLunarMainMenu();
         }
      } catch(Throwable t) {
         t.printStackTrace();
      }
      return gui;
   }

   /** Início de Minecraft.clickMouse (botão esquerdo). */
   public static void onLeftClick() {
      click(0);
   }

   /** Início de Minecraft.rightClickMouse (botão direito). */
   public static void onRightClick() {
      click(1);
   }

   private static void click(int button) {
      if(button == 0) {
         ++leftClicks;
      } else {
         ++rightClicks;
      }
      if(hud != null) {
         try {
            hud.onClick(button);
         } catch(Throwable t) {
            t.printStackTrace();
         }
      }
   }

   /** Acha o JAR do cliente no classpath: o que contém o arquivo lhx-hooks.txt. */
   private static File findOwnJar() {
      String cp = System.getProperty("java.class.path", "");
      for(String entry : cp.split(File.pathSeparator)) {
         if(!entry.endsWith(".jar")) {
            continue;
         }
         File f = new File(entry);
         if(!f.isFile()) {
            continue;
         }
         ZipFile zip = null;
         try {
            zip = new ZipFile(f);
            if(zip.getEntry("lhx-hooks.txt") != null) {
               return f;
            }
         } catch(Exception ignored) {
            // próximo
         } finally {
            if(zip != null) {
               try {
                  zip.close();
               } catch(Exception ignored) {
                  // nada
               }
            }
         }
      }
      return null;
   }
}
