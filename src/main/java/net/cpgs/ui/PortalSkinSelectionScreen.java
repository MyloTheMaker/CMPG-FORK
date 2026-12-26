package net.cpgs.ui;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import net.cpgs.portal.PortalSkinCatalog;
import net.cpgs.portal.PortalSkinDefinition;
import net.cpgs.portal.PortalSkinSettings;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.MainWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.common.sorted.portal.PortalEnd;

public class PortalSkinSelectionScreen extends Screen {
   private static final ResourceLocation TEXTURE = new ResourceLocation("portalmod", "textures/gui/skinselector.png");
   private static final ResourceLocation PORTAL_TEXTURE = new ResourceLocation("portalmod", "textures/portal/open_white.png");
   private static final int WIDTH = 328;
   private static final int HEIGHT = 172;
   private static final int PREVIEW_X = 211;
   private static final int PREVIEW_Y = 11;
   private static final int PREVIEW_WIDTH = 100;
   private static final int PREVIEW_HEIGHT = 100;
   private static final int SKIN_LIST_X = 8;
   private static final int SKIN_LIST_Y = 18;
   private static final int SKIN_LIST_WIDTH = 189;
   private static final int SKIN_LIST_HEIGHT = 142;
   private static final int SKIN_ENTRY_HEIGHT = 30;
   private static final int SCROLLBAR_THUMB_U = 336;
   private static final int SCROLLBAR_THUMB_V = 0;
   private static final int SCROLLBAR_THUMB_EDGE_HEIGHT = 4;
   private static final int SCROLLBAR_THUMB_CENTER_HEIGHT = 6;
   private static final int SCROLLBAR_THUMB_WIDTH = 7;
   private static final int SCROLL_AMOUNT = 15;
   private static final String[] MODE_FILTER_LABELS = new String[]{"All", "Pulse", "Gradient Spin", "Wave"};
   private static final String[] MODE_FILTER_MODES = new String[]{"", "pulse", "gradient_spin", "wave"};
   private final Screen lastScreen;
   private final List<PortalSkinSelectionScreen.PortalSkinEntry> entries = new ArrayList<>();
   private PortalSkinSelectionScreen.PortalSkinEntry selectedEntry;
   private Button modeFilterButton;
   private int modeFilterIndex;
   private Rectangle listRegion;
   private Rectangle scrollbarRegion;
   private float scrollOffset;
   private boolean draggingScrollbar;
   private float draggingScrollbarRelativeY;
   private long shownCatalogVersion = -1L;

   public PortalSkinSelectionScreen(Screen var1) {
      super(new StringTextComponent("Portal Skins"));
      this.lastScreen = var1;
   }

   protected void func_231160_c_() {
      PortalSkinCatalog.ensureLoaded();
      this.modeFilterIndex = 0;
      this.listRegion = new Rectangle(this.getX() + 8, this.getY() + 18, 189, 142);
      this.scrollbarRegion = new Rectangle(this.listRegion.x + this.listRegion.width + 1, this.listRegion.y + 1, 7, this.listRegion.height - 2);
      this.initEntries(this.currentPreferredSkinId());
      PortalSkinCatalog.refreshNow();
      this.modeFilterButton = (Button)this.func_230480_a_(
         new Button(this.getX(), this.getY() - 24, 108, 20, new StringTextComponent(this.modeFilterLabel()), var1x -> this.advanceModeFilter())
      );
      int var1 = this.getY() + 172 + 1;
      byte var2 = 79;
      byte var3 = 4;
      this.func_230480_a_(new Button(this.getX(), var1, var2, 20, new StringTextComponent("Clear"), var1x -> {
         PortalSkinSettings.clear();
         this.initEntries("");
         RelaySkinSync.onLocalPortalColorsChanged();
      }));
      this.func_230480_a_(
         new Button(this.getX() + var2 + var3, var1, var2, 20, new StringTextComponent("Primary"), var1x -> this.applySelection(PortalEnd.PRIMARY))
      );
      this.func_230480_a_(
         new Button(this.getX() + (var2 + var3) * 2, var1, var2, 20, new StringTextComponent("Secondary"), var1x -> this.applySelection(PortalEnd.SECONDARY))
      );
      this.func_230480_a_(
         new Button(
            this.getX() + (var2 + var3) * 3, var1, var2, 20, new StringTextComponent("Done"), var1x -> this.field_230706_i_.func_147108_a(this.lastScreen)
         )
      );
   }

   private void initEntries(String var1) {
      long var2 = PortalSkinCatalog.version();
      this.entries.clear();
      this.entries.add(new PortalSkinSelectionScreen.PortalSkinEntry("", "None", null));

      for (PortalSkinDefinition var5 : PortalSkinCatalog.visibleSkinsForOwnPlayer()) {
         if (this.shouldShowSkin(var5)) {
            if (var5.isRainbow()) {
               this.entries.add(new PortalSkinSelectionScreen.PortalSkinEntry(var5.id, var5.name));
            } else {
               this.entries.add(new PortalSkinSelectionScreen.PortalSkinEntry(var5.id, var5.name, var5.colors()));
            }
         }
      }

      this.selectedEntry = this.entries.get(0);
      String var7 = var1 == null ? "" : var1;

      for (PortalSkinSelectionScreen.PortalSkinEntry var6 : this.entries) {
         if (var6.id.equals(var7)) {
            this.selectedEntry = var6;
            break;
         }
      }

      this.scrollOffset = MathHelper.func_76131_a(this.scrollOffset, 0.0F, 1.0F);
      this.shownCatalogVersion = var2;
   }

   private void advanceModeFilter() {
      this.modeFilterIndex = (this.modeFilterIndex + 1) % MODE_FILTER_LABELS.length;
      if (this.modeFilterButton != null) {
         this.modeFilterButton.func_238482_a_(new StringTextComponent(this.modeFilterLabel()));
      }

      this.scrollOffset = 0.0F;
      this.initEntries(this.selectedSkinId());
   }

   private String modeFilterLabel() {
      return MODE_FILTER_LABELS[this.modeFilterIndex];
   }

   private boolean shouldShowSkin(PortalSkinDefinition var1) {
      String var2 = this.modeFilterMode();
      if (var2.isEmpty()) {
         return true;
      } else {
         return var1 != null && !var1.isRainbow() ? var2.equals(var1.mode) : false;
      }
   }

   private String modeFilterMode() {
      return MODE_FILTER_MODES[this.modeFilterIndex];
   }

   public void func_230430_a_(MatrixStack var1, int var2, int var3, float var4) {
      this.rebuildEntriesIfCatalogChanged();
      this.func_230446_a_(var1);
      Minecraft.func_71410_x().func_110434_K().func_110577_a(TEXTURE);
      func_238463_a_(var1, this.getX(), this.getY(), 0.0F, 0.0F, 328, 172, 512, 512);
      this.field_230712_o_.func_243248_b(var1, this.field_230704_d_, (float)this.getX() + 8.0F, (float)this.getY() + 6.0F, 4210752);
      this.renderSkinList(var1, var2, var3, var4);
      this.renderScrollbar(var1);
      this.renderPortalPreview(var1);
      this.renderRightPanelText(var1);
      super.func_230430_a_(var1, var2, var3, var4);
   }

   private void rebuildEntriesIfCatalogChanged() {
      long var1 = PortalSkinCatalog.version();
      if (var1 != this.shownCatalogVersion) {
         this.initEntries(this.selectedSkinId());
      }
   }

   private void renderPortalPreview(MatrixStack var1) {
      int var2 = 16777215;
      PortalSkinDefinition var3 = this.selectedSkinId().isEmpty() ? null : PortalSkinCatalog.get(this.selectedSkinId());
      if (var3 != null) {
         var2 = var3.colorAt(System.currentTimeMillis());
      }

      int var4 = this.getX() + 211;
      int var5 = this.getY() + 11;
      byte var6 = 42;
      byte var7 = 84;
      int var8 = var4 + (100 - var6) / 2;
      int var9 = var5 + (100 - var7) / 2;
      if (var3 != null && (var3.isGradientSpin() || var3.isWave())) {
         this.renderAnimatedPortalPreview(var1, var3, var8, var9, var6, var7);
      } else {
         this.renderTintedPortalPreview(var1, var8, var9, var6, var7, var2);
      }
   }

   private void renderTintedPortalPreview(MatrixStack var1, int var2, int var3, int var4, int var5, int var6) {
      float var7 = (float)(var6 >> 16 & 0xFF) / 255.0F;
      float var8 = (float)(var6 >> 8 & 0xFF) / 255.0F;
      float var9 = (float)(var6 & 0xFF) / 255.0F;
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.color4f(var7, var8, var9, 1.0F);
      Minecraft.func_71410_x().func_110434_K().func_110577_a(PORTAL_TEXTURE);
      func_238466_a_(var1, var2, var3, var4, var5, 0.0F, 0.0F, 16, 32, 16, 32);
      RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.disableBlend();
   }

   private void renderAnimatedPortalPreview(MatrixStack var1, PortalSkinDefinition var2, int var3, int var4, int var5, int var6) {
      byte var7 = 16;
      byte var8 = 32;
      long var9 = System.currentTimeMillis();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      Minecraft.func_71410_x().func_110434_K().func_110577_a(PORTAL_TEXTURE);

      for (int var11 = 0; var11 < var8; var11++) {
         int var12 = var4 + var11 * var6 / var8;
         int var13 = var4 + (var11 + 1) * var6 / var8;
         if (var13 > var12) {
            for (int var14 = 0; var14 < var7; var14++) {
               int var15 = var3 + var14 * var5 / var7;
               int var16 = var3 + (var14 + 1) * var5 / var7;
               if (var16 > var15) {
                  double var17 = ((double)var14 + 0.5) / (double)var7;
                  double var19 = ((double)var11 + 0.5) / (double)var8;
                  int var21 = animatedPreviewRgb(var2, var17, var19, var9);
                  float var22 = (float)(var21 >> 16 & 0xFF) / 255.0F;
                  float var23 = (float)(var21 >> 8 & 0xFF) / 255.0F;
                  float var24 = (float)(var21 & 0xFF) / 255.0F;
                  RenderSystem.color4f(var22, var23, var24, 1.0F);
                  func_238466_a_(var1, var15, var12, var16 - var15, var13 - var12, (float)var14, (float)var11, 1, 1, var7, var8);
               }
            }
         }
      }

      RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.disableBlend();
   }

   private static int animatedPreviewRgb(PortalSkinDefinition var0, double var1, double var3, long var5) {
      int[] var7 = var0.colors();
      int var8 = Math.min(var7.length, 8);
      if (var8 <= 1) {
         return var0.colorAt(var5);
      } else {
         double var9 = (double)(var5 % (long)var0.cycleMs) / (double)var0.cycleMs;
         double var11;
         if (var0.isWave()) {
            double var13 = Math.toRadians(var0.waveAngleDegrees);
            double var15 = Math.sin(var13);
            double var17 = Math.cos(var13);
            double var19 = var1 * 16.0 - 8.0;
            double var21 = var3 * 32.0 - 16.0;
            double var23 = var19 * var15 + var21 * var17;
            var11 = var23 / (Math.max(1.0, var0.waveWidthPixels) * (double)var8) + var9;
         } else {
            double var25 = Math.atan2(var3 - 0.5, var1 - 0.5);
            double var27 = var25 / (Math.PI * 2) + 0.5;
            var11 = var27 + var9;
         }

         double var26 = fract(var11) * (double)var8;
         int var28 = (int)Math.floor(var26);
         double var16 = smoothStep(fract(var26));
         return lerpRgb(var7[var28 % var8], var7[(var28 + 1) % var8], var16);
      }
   }

   private static double fract(double var0) {
      return var0 - Math.floor(var0);
   }

   private static double smoothStep(double var0) {
      double var2 = Math.max(0.0, Math.min(1.0, var0));
      return var2 * var2 * (3.0 - 2.0 * var2);
   }

   private static int lerpRgb(int var0, int var1, double var2) {
      int var4 = var0 >> 16 & 0xFF;
      int var5 = var0 >> 8 & 0xFF;
      int var6 = var0 & 0xFF;
      int var7 = var1 >> 16 & 0xFF;
      int var8 = var1 >> 8 & 0xFF;
      int var9 = var1 & 0xFF;
      int var10 = (int)Math.round((double)var4 + (double)(var7 - var4) * var2);
      int var11 = (int)Math.round((double)var5 + (double)(var8 - var5) * var2);
      int var12 = (int)Math.round((double)var6 + (double)(var9 - var6) * var2);
      return var10 << 16 | var11 << 8 | var12;
   }

   private void renderSkinList(MatrixStack var1, int var2, int var3, float var4) {
      var1.func_227860_a_();
      var1.func_227861_a_(0.0, (double)(-this.scrollOffset * (float)this.getScrollableRange()), 0.0);
      this.setupScissorTest(this.listRegion);

      for (PortalSkinSelectionScreen.PortalSkinEntry var6 : this.entries) {
         var6.render(var1, var2, var3, var4, var6 == this.selectedEntry);
      }

      RenderSystem.disableScissor();
      var1.func_227865_b_();
   }

   private void renderRightPanelText(MatrixStack var1) {
      int var2 = this.getX() + 214;
      int var3 = this.getY() + 116;
      int var4 = Math.max(180, this.field_230708_k_ - var2 - 12);
      FontRenderer var5 = this.field_230712_o_;
      var5.func_238405_a_(var1, fit("Selected: " + this.selectedName(), var5, var4), (float)var2, (float)var3, 16777215);
      this.renderPortalSkinLine(var1, "Primary: ", PortalSkinSettings.getSkinId(PortalEnd.PRIMARY), var2, var3 + 11, var4);
      this.renderPortalSkinLine(var1, "Secondary: ", PortalSkinSettings.getSkinId(PortalEnd.SECONDARY), var2, var3 + 22, var4);
   }

   private void renderPortalSkinLine(MatrixStack var1, String var2, String var3, int var4, int var5, int var6) {
      FontRenderer var7 = this.field_230712_o_;
      var7.func_238405_a_(var1, var2, (float)var4, (float)var5, 12632256);
      int var8 = var7.func_78256_a(var2);
      PortalSkinDefinition var9 = var3 != null && !var3.isEmpty() ? PortalSkinCatalog.get(var3) : null;
      String var10 = var3 != null && !var3.isEmpty() ? (var9 == null ? "Unknown" : var9.name) : "None";
      int var11 = var9 == null ? 12632256 : var9.colorAt(System.currentTimeMillis());
      var7.func_238405_a_(var1, fit(var10, var7, Math.max(0, var6 - var8)), (float)var4 + (float)var8, (float)var5, var11);
   }

   private void renderScrollbar(MatrixStack var1) {
      if (this.getListHeight() > this.listRegion.height) {
         Minecraft.func_71410_x().func_110434_K().func_110577_a(TEXTURE);
         int var2 = 0;
         int var3 = 0;
         this.blitScrollbarThumbPart(var1, var2, var3, 4);
         var2 += 4;

         for (var3 += 4; var2 < this.getScrollbarThumbHeight() - 4; var2 += 6) {
            this.blitScrollbarThumbPart(var1, var2, var3, 6);
         }

         var3 += 6;
         this.blitScrollbarThumbPart(var1, var2, var3, 4);
      }
   }

   private void blitScrollbarThumbPart(MatrixStack var1, int var2, int var3, int var4) {
      Rectangle var5 = this.getScrollbarThumbRegion();
      func_238463_a_(var1, var5.x, var5.y + var2, 336.0F, (float)(0 + var3), 7, var4, 512, 512);
   }

   public boolean func_231044_a_(double var1, double var3, int var5) {
      if (this.getListHeight() > this.listRegion.height && this.getScrollbarThumbRegion().contains(var1, var3)) {
         this.draggingScrollbar = true;
         this.draggingScrollbarRelativeY = (float)var3 - (float)this.getScrollbarThumbRegion().y;
         return true;
      } else {
         if (this.listRegion.contains(var1, var3)) {
            double var6 = var3 + (double)(this.scrollOffset * (float)this.getScrollableRange());

            for (PortalSkinSelectionScreen.PortalSkinEntry var9 : this.entries) {
               if (var9.contains(var1, var6)) {
                  this.selectedEntry = var9;
                  return true;
               }
            }
         }

         return super.func_231044_a_(var1, var3, var5);
      }
   }

   public boolean func_231048_c_(double var1, double var3, int var5) {
      this.draggingScrollbar = false;
      return super.func_231048_c_(var1, var3, var5);
   }

   public void func_212927_b(double var1, double var3) {
      if (this.draggingScrollbar && this.getScrollbarThumbRange() > 0) {
         this.scrollOffset = ((float)var3 - (float)this.scrollbarRegion.y - this.draggingScrollbarRelativeY) / (float)this.getScrollbarThumbRange();
         this.scrollOffset = MathHelper.func_76131_a(this.scrollOffset, 0.0F, 1.0F);
      }

      super.func_212927_b(var1, var3);
   }

   public boolean func_231043_a_(double var1, double var3, double var5) {
      if (this.listRegion.contains(var1, var3) && this.listRegion.height < this.getListHeight()) {
         this.scrollOffset = this.scrollOffset - (float)var5 * 15.0F / (float)this.getScrollableRange();
         this.scrollOffset = MathHelper.func_76131_a(this.scrollOffset, 0.0F, 1.0F);
         return true;
      } else {
         return super.func_231043_a_(var1, var3, var5);
      }
   }

   public void func_231175_as__() {
      this.field_230706_i_.func_147108_a(this.lastScreen);
   }

   private void applySelection(PortalEnd var1) {
      PortalSkinSettings.setSkinId(var1, this.selectedSkinId());
      RelaySkinSync.onLocalPortalColorsChanged();
   }

   private String selectedSkinId() {
      return this.selectedEntry == null ? "" : this.selectedEntry.id;
   }

   private String selectedName() {
      return this.selectedEntry == null ? "None" : this.selectedEntry.name;
   }

   private String currentPreferredSkinId() {
      String var1 = PortalSkinSettings.getSkinId(PortalEnd.PRIMARY);
      return var1 != null && !var1.isEmpty() ? var1 : PortalSkinSettings.getSkinId(PortalEnd.SECONDARY);
   }

   private String displaySkinName(String var1) {
      if (var1 != null && !var1.isEmpty()) {
         PortalSkinDefinition var2 = PortalSkinCatalog.get(var1);
         return var2 == null ? "Unknown" : var2.name;
      } else {
         return "None";
      }
   }

   private int getX() {
      return (this.field_230708_k_ - 328) / 2;
   }

   private int getY() {
      return (this.field_230709_l_ - 172) / 2;
   }

   private int getListHeight() {
      return this.entries.size() * 30;
   }

   private int getScrollableRange() {
      return Math.max(0, this.getListHeight() - this.listRegion.height);
   }

   private int getScrollbarThumbHeight() {
      if (this.getListHeight() <= 0) {
         return this.scrollbarRegion.height;
      } else {
         int var1 = (int)((float)this.listRegion.height / (float)this.getListHeight() * (float)this.scrollbarRegion.height);
         return Math.max(10, (var1 - 8) / 6 * 6 + 8);
      }
   }

   private int getScrollbarThumbRange() {
      return this.scrollbarRegion.height - this.getScrollbarThumbHeight();
   }

   private Rectangle getScrollbarThumbRegion() {
      return new Rectangle(
         this.scrollbarRegion.x, this.scrollbarRegion.y + (int)(this.scrollOffset * (float)this.getScrollbarThumbRange()), 7, this.getScrollbarThumbHeight()
      );
   }

   private void setupScissorTest(Rectangle var1) {
      MainWindow var2 = Minecraft.func_71410_x().func_228018_at_();
      double var3 = var2.func_198100_s();
      RenderSystem.enableScissor(
         (int)(var3 * (double)var1.x),
         (int)(var3 * (double)(this.field_230709_l_ - (var1.y + var1.height))),
         (int)(var3 * (double)var1.width),
         (int)(var3 * (double)var1.height)
      );
   }

   private static String fit(String var0, FontRenderer var1, int var2) {
      return var1.func_78256_a(var0) <= var2 ? var0 : var1.func_238412_a_(var0, var2);
   }

   private static String hex(int var0) {
      String var1 = Integer.toHexString(var0 & 16777215).toUpperCase();

      while (var1.length() < 6) {
         var1 = "0" + var1;
      }

      return "#" + var1;
   }

   private final class PortalSkinEntry {
      private final String id;
      private final String name;
      private final boolean hasColors;
      private final int[] colors;

      private PortalSkinEntry(String nullx, String nullxx) {
         this.id = nullx == null ? "" : nullx;
         this.name = nullxx != null && !nullxx.trim().isEmpty() ? nullxx.trim() : "Unnamed";
         this.hasColors = false;
         this.colors = new int[0];
      }

      private PortalSkinEntry(String nullx, String nullxx, int[] nullxxx) {
         this.id = nullx == null ? "" : nullx;
         this.name = nullxx != null && !nullxx.trim().isEmpty() ? nullxx.trim() : "Unnamed";
         this.hasColors = nullxxx != null && nullxxx.length > 0;
         this.colors = new int[this.hasColors ? nullxxx.length : 0];

         for (int var5 = 0; var5 < this.colors.length; var5++) {
            this.colors[var5] = nullxxx[var5] & 16777215;
         }
      }

      private int x() {
         return PortalSkinSelectionScreen.this.listRegion.x;
      }

      private int y() {
         return PortalSkinSelectionScreen.this.listRegion.y + PortalSkinSelectionScreen.this.entries.indexOf(this) * 30;
      }

      private boolean contains(double var1, double var3) {
         return var1 >= (double)this.x() && var1 < (double)(this.x() + 189) && var3 >= (double)this.y() && var3 < (double)(this.y() + 30);
      }

      private void render(MatrixStack var1, int var2, int var3, float var4, boolean var5) {
         int var6 = this.x();
         int var7 = this.y();
         FontRenderer var8 = PortalSkinSelectionScreen.this.field_230712_o_;
         if (var5) {
            RenderSystem.color4f(1.0F, 1.0F, 1.0F, 1.0F);
            Minecraft.func_71410_x().func_110434_K().func_110577_a(PortalSkinSelectionScreen.TEXTURE);
            AbstractGui.func_238463_a_(var1, var6, var7, 0.0F, 176.0F, 189, 30, 512, 512);
         }

         String var9 = PortalSkinSelectionScreen.fit("§l" + this.name, var8, 175);
         var8.func_238405_a_(var1, var9, (float)var6 + 7.0F, (float)var7 + 7.0F, 16777215);
         if (this.hasColors) {
            float var10 = (float)var6 + 7.0F;

            for (int var11 = 0; var11 < this.colors.length; var11++) {
               if (var11 > 0) {
                  var10 += (float)var8.func_78256_a(" ");
               }

               String var12 = PortalSkinSelectionScreen.hex(this.colors[var11]);
               var8.func_238405_a_(var1, var12, var10, (float)var7 + 17.0F, this.colors[var11]);
               var10 += (float)var8.func_78256_a(var12);
            }
         }
      }
   }
}
