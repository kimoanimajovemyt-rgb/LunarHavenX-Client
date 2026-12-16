package com.lunarhavenx.client.gui;

import com.lunarhavenx.client.config.LunarLanguageManager;
import com.lunarhavenx.client.config.LunarPlayProfileManager;
import com.lunarhavenx.client.config.LunarVisualSettings;
import com.lunarhavenx.client.cosmetics.LunarCosmeticManager;
import com.lunarhavenx.client.input.LunarKeybindManager;
import com.lunarhavenx.client.mobile.LunarMobileCompatibility;
import com.lunarhavenx.client.performance.LunarPerformanceManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/**
 * Tela de carregamento do LunarHavenX.
 *
 * A arte (lunarhavenx_loading_screen.png, 1280x720) traz o texto escrito na própria imagem. Para o
 * progresso, o FPS, a conta e a resolução serem reais, esses trechos são cobertos por painéis
 * desenhados aqui e redesenhados com os valores atuais. As posições abaixo estão no espaço 1280x720
 * da imagem e são convertidas para a resolução da janela.
 */
public class GuiLunarLoading extends GuiScreen {
   private static final ResourceLocation BACKGROUND = new ResourceLocation("lunarhavenx", "textures/gui/lunarhavenx_loading_screen.png");
   private static final ResourceLocation FALLBACK_BACKGROUND = new ResourceLocation("lunarhavenx", "textures/gui/lunarhavenx_menu_background.png");
   private static final float ART_W = 1280.0F;
   private static final float ART_H = 720.0F;
   private static final long MIN_DURATION_MS = 1700L;

   private static final String[] STAGE_LABELS = new String[]{
      "Sistema de Módulos", "HUD e Interface", "Configurações",
      "Gamepad e Controles", "Cosméticos e Skins", "Desempenho",
      "Recursos de PvP", "Multiplataforma", "Pronto para jogar!"
   };
   private static final int TOTAL_STAGES = STAGE_LABELS.length;

   private static final int COLOR_TEXT = 0xFFEAF6FF;
   private static final int COLOR_MUTED = 0xFF9CB4D8;
   private static final int COLOR_CYAN = 0xFF36D9FF;
   private static final int COLOR_PANEL = 0xEA061636;
   private static final int COLOR_CHIP = 0xFF071B47;
   private static final int COLOR_TRACK = 0xFF0B2A66;

   private long openedAt;
   private int completedStages;
   private float shownProgress;
   private boolean backgroundAvailable;
   private boolean prepared;
   private boolean captured;

   public void initGui() {
      this.openedAt = Minecraft.getSystemTime();
      this.completedStages = 0;
      this.shownProgress = 0.0F;
      this.prepared = false;
      this.backgroundAvailable = LunarUi.hasTexture(BACKGROUND);
   }

   /** Executa a próxima etapa real de inicialização. Uma falha não derruba o jogo. */
   private void runStage(int stage) {
      try {
         switch(stage) {
         case 0: LunarVisualSettings.get(); break;
         case 1: LunarLanguageManager.get(); break;
         case 2: LunarPlayProfileManager.get(); break;
         case 3: LunarKeybindManager.get(); break;
         case 4: LunarCosmeticManager.get(); break;
         case 5: LunarPerformanceManager.get(); break;
         case 6: this.backgroundAvailable = LunarUi.hasTexture(BACKGROUND); break;
         case 7: LunarMobileCompatibility.isAndroid(); break;
         default: break;
         }
      } catch(Throwable t) {
         t.printStackTrace();
      }
   }

   public void updateScreen() {
      if(this.completedStages < TOTAL_STAGES) {
         this.runStage(this.completedStages);
         ++this.completedStages;
      }
      this.prepared = this.completedStages >= TOTAL_STAGES;
      if(this.prepared && this.shownProgress >= 0.995F && Minecraft.getSystemTime() - this.openedAt >= MIN_DURATION_MS) {
         Minecraft.getMinecraft().displayGuiScreen(new GuiLunarMainMenu());
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      // A barra anda de forma suave até a fração de etapas concluídas e também respeita o tempo mínimo.
      long elapsed = Minecraft.getSystemTime() - this.openedAt;
      float timeCap = Math.min(1.0F, (float)elapsed / (float)MIN_DURATION_MS);
      float target = Math.min((float)this.completedStages / (float)TOTAL_STAGES, timeCap);
      this.shownProgress += (target - this.shownProgress) * 0.18F;
      if(target - this.shownProgress < 0.002F) {
         this.shownProgress = target;
      }

      ResourceLocation art = this.backgroundAvailable ? BACKGROUND : FALLBACK_BACKGROUND;
      boolean drawn = this.drawArt(art);
      if(!drawn && art != FALLBACK_BACKGROUND) {
         drawn = this.drawArt(FALLBACK_BACKGROUND);
      }
      if(!drawn) {
         drawRect(0, 0, this.width, this.height, 0xFF020A24);
      }

      // Os painéis dinâmicos só fazem sentido sobre a arte completa (com o texto na imagem).
      if(this.backgroundAvailable && drawn) {
         this.drawLiveChips();
         this.drawLiveProgress();
         this.drawLiveResolution();
      } else {
         this.drawPlainProgress();
      }

      this.captureForSelfTest();
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   /** Só no autoteste do CI: guarda uma captura da tela de carregamento no meio do progresso. */
   private void captureForSelfTest() {
      if(this.captured || this.shownProgress < 0.6F || System.getenv("LHX_SELFTEST") == null) {
         return;
      }
      this.captured = true;
      try {
         net.minecraft.util.ScreenShotHelper.saveScreenshot(this.mc.mcDataDir, this.mc.displayWidth,
            this.mc.displayHeight, this.mc.getFramebuffer());
         System.out.println("[LunarHavenX] selftest: captura da tela de carregamento salva");
      } catch(Throwable t) {
         System.out.println("[LunarHavenX] selftest: captura da tela de carregamento falhou: " + t);
      }
   }

   private boolean drawArt(ResourceLocation texture) {
      if(!LunarUi.hasTexture(texture)) {
         return false;
      }
      try {
         this.mc.getTextureManager().bindTexture(texture);
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         // Escala a imagem inteira para a janela (a versão anterior mostrava só um canto dela).
         drawScaledCustomSizedModalRect(0, 0, 0.0F, 0.0F, (int)ART_W, (int)ART_H, this.width, this.height, ART_W, ART_H);
         return true;
      } catch(RuntimeException ignored) {
         return false;
      } finally {
         try {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         } catch(RuntimeException ignored) {
         }
      }
   }

   private int sx(float artX) {
      return Math.round(artX * (float)this.width / ART_W);
   }

   private int sy(float artY) {
      return Math.round(artY * (float)this.height / ART_H);
   }

   private void fillArt(float x1, float y1, float x2, float y2, int color) {
      drawRect(this.sx(x1), this.sy(y1), this.sx(x2), this.sy(y2), color);
   }

   private void drawLiveChips() {
      // FPS
      this.fillArt(858.0F, 38.0F, 938.0F, 56.0F, COLOR_CHIP);
      this.drawCenteredString(this.fontRendererObj, String.valueOf(Minecraft.getDebugFPS()), this.sx(898.0F), this.sy(40.0F), COLOR_TEXT);
      // Conta que vai entrar no jogo
      this.fillArt(974.0F, 38.0F, 1066.0F, 56.0F, COLOR_CHIP);
      String name = this.mc.getSession() != null ? this.mc.getSession().getUsername() : "Jogador";
      String clipped = this.fontRendererObj.trimStringToWidth(name, Math.max(30, this.sx(88.0F)));
      this.drawCenteredString(this.fontRendererObj, clipped, this.sx(1020.0F), this.sy(40.0F), COLOR_TEXT);
   }

   private void drawLiveProgress() {
      // Painel que cobre o texto fixo da imagem (título, barra, porcentagem e lista).
      this.fillArt(360.0F, 506.0F, 976.0F, 630.0F, COLOR_PANEL);
      this.fillArt(360.0F, 506.0F, 976.0F, 507.0F, 0xFF1D5FD1);
      this.fillArt(360.0F, 629.0F, 976.0F, 630.0F, 0xFF1D5FD1);

      int percent = Math.min(100, Math.round(this.shownProgress * 100.0F));
      String title = this.prepared && percent >= 100 ? "TUDO PRONTO!" : "CARREGANDO MÓDULOS...";
      this.drawCenteredString(this.fontRendererObj, title, this.sx(640.0F), this.sy(514.0F), COLOR_TEXT);

      int barLeft = this.sx(374.0F);
      int barRight = this.sx(900.0F);
      int barTop = this.sy(534.0F);
      int barBottom = Math.max(barTop + 6, this.sy(548.0F));
      drawRect(barLeft - 1, barTop - 1, barRight + 1, barBottom + 1, 0xFF1D5FD1);
      drawRect(barLeft, barTop, barRight, barBottom, COLOR_TRACK);
      int filled = barLeft + Math.round((float)(barRight - barLeft) * this.shownProgress);
      if(filled > barLeft) {
         drawRect(barLeft, barTop, filled, barBottom, COLOR_CYAN);
         drawRect(barLeft, barTop, filled, barTop + Math.max(1, (barBottom - barTop) / 3), 0xFFB5F0FF);
      }
      this.drawString(this.fontRendererObj, percent + "%", barRight + this.sx(10.0F), barTop, COLOR_TEXT);

      float[] columnX = new float[]{384.0F, 574.0F, 778.0F};
      float[] rowY = new float[]{566.0F, 585.0F, 604.0F};
      for(int i = 0; i < TOTAL_STAGES; ++i) {
         int column = i / 3;
         int row = i % 3;
         int x = this.sx(columnX[column]);
         int y = this.sy(rowY[row]);
         boolean done = i < this.completedStages;
         this.drawTick(x, y, done ? COLOR_CYAN : 0xFF2C4C86);
         this.drawString(this.fontRendererObj, STAGE_LABELS[i], x + 11, y, done ? COLOR_TEXT : COLOR_MUTED);
      }
   }

   /** Marca de verificação feita de pequenos quadrados, sem depender de glifos da fonte. */
   private void drawTick(int x, int y, int color) {
      int[][] points = new int[][]{{0, 4}, {1, 5}, {2, 6}, {3, 5}, {4, 4}, {5, 3}, {6, 2}, {7, 1}};
      for(int i = 0; i < points.length; ++i) {
         drawRect(x + points[i][0], y + points[i][1] - 1, x + points[i][0] + 1, y + points[i][1], color);
      }
   }

   private void drawLiveResolution() {
      this.fillArt(64.0F, 656.0F, 230.0F, 694.0F, 0xE004122E);
      this.drawString(this.fontRendererObj, "Tema: Lunar", this.sx(66.0F), this.sy(662.0F), COLOR_MUTED);
      this.drawString(this.fontRendererObj, "Resolução: " + this.mc.displayWidth + "x" + this.mc.displayHeight,
         this.sx(66.0F), this.sy(676.0F), COLOR_MUTED);
   }

   /** Versão simples, usada só se a arte não existir no pacote de recursos. */
   private void drawPlainProgress() {
      int panelWidth = Math.max(180, Math.min(500, this.width - 32));
      int left = (this.width - panelWidth) / 2;
      int top = Math.max(18, this.height - 72);
      drawRect(left, top, left + panelWidth, top + 50, COLOR_PANEL);
      this.drawString(this.fontRendererObj, "CARREGANDO MÓDULOS...", left + 10, top + 8, COLOR_TEXT);
      int barLeft = left + 10;
      int barRight = left + panelWidth - 46;
      drawRect(barLeft, top + 26, barRight, top + 34, COLOR_TRACK);
      drawRect(barLeft, top + 26, barLeft + Math.round((float)(barRight - barLeft) * this.shownProgress), top + 34, COLOR_CYAN);
      this.drawString(this.fontRendererObj, Math.round(this.shownProgress * 100.0F) + "%", barRight + 6, top + 26, COLOR_TEXT);
   }

   public boolean doesGuiPauseGame() {
      return false;
   }
}
