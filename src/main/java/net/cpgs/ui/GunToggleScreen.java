package net.cpgs.ui;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.anim.GunToggle;
import net.cpgs.anim.GunToggles;
import net.cpgs.model.CustomModelManager;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.IReorderingProcessor;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * The toggle wheel. Hold the key, point and let go to switch one thing, or tap the key to keep the wheel open and click
 * as many as you like.
 */
public final class GunToggleScreen extends Screen {
   private static final int PER_PAGE = 8;
   private static final long HOLD = 250L;
   private final String skin;
   private final long opened = System.currentTimeMillis();
   private int page;

   public GunToggleScreen(String skin) {
      super(new TranslationTextComponent("screen.customizableportalgunskins.toggles"));
      this.skin = skin;
   }

   private List<GunToggle> toggles() {
      return CustomModelManager.getToggles(this.skin);
   }

   private int pages() {
      return Math.max(1, (this.toggles().size() + PER_PAGE - 1) / PER_PAGE);
   }

   private int count() {
      return Math.max(0, Math.min(PER_PAGE, this.toggles().size() - this.page * PER_PAGE));
   }

   private float outer() {
      return Math.min(110.0F, (float)Math.min(this.width, this.height) * 0.42F);
   }

   /** The place on this page the mouse points at, or -1. The first one is at the top, the rest follow clockwise. */
   private int pointedAt(double mouseX, double mouseY) {
      double x = mouseX - (double)this.width / 2.0;
      double y = mouseY - (double)this.height / 2.0;
      int count = this.count();
      if (count == 0 || Math.hypot(x, y) < (double)(this.outer() * 0.3F)) {
         return -1;
      }

      double turn = Math.atan2(x, -y) / (Math.PI * 2.0) + 0.5 / (double)count;
      return (int)((turn - Math.floor(turn)) * (double)count) % count;
   }

   private boolean use(int place) {
      if (place < 0 || place >= this.count()) {
         return false;
      }

      GunToggle toggle = this.toggles().get(this.page * PER_PAGE + place);
      GunToggles.flip(this.skin, toggle);
      this.minecraft.getSoundManager().play(SimpleSound.forUI(SoundEvents.UI_BUTTON_CLICK, GunToggles.isOn(this.skin, toggle) ? 1.25F : 0.95F));
      return true;
   }

   @Override
   public void tick() {
      if (this.toggles().isEmpty()) {
         this.onClose();
      }
   }

   @Override
   public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
      List<GunToggle> toggles = this.toggles();
      int count = this.count();
      int hovered = this.pointedAt((double)mouseX, (double)mouseY);
      float centerX = (float)this.width / 2.0F;
      float centerY = (float)this.height / 2.0F;
      float outer = this.outer();
      float inner = outer * 0.42F;
      Matrix4f pose = matrices.last().pose();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableTexture();
      RenderSystem.disableCull();

      for (int i = 0; i < count; i++) {
         boolean on = GunToggles.isOn(this.skin, toggles.get(this.page * PER_PAGE + i));
         float edge = outer + (i == hovered ? 5.0F : 0.0F);
         int color = on ? (i == hovered ? 0xE03A95E8 : 0xC01E6FB8) : (i == hovered ? 0xD0303A4C : 0xB010141C);
         slice(pose, centerX, centerY, inner, edge, i, count, color);
         slice(pose, centerX, centerY, edge + 1.5F, edge + 4.0F, i, count, on ? 0xFF7CC4FF : 0xFF5A6474);
      }

      RenderSystem.enableCull();
      RenderSystem.enableTexture();
      RenderSystem.disableBlend();

      for (int i = 0; i < count; i++) {
         GunToggle toggle = toggles.get(this.page * PER_PAGE + i);
         boolean on = GunToggles.isOn(this.skin, toggle);
         double angle = Math.PI * 2.0 * (double)i / (double)count;
         int x = Math.round(centerX + (float)Math.sin(angle) * (inner + outer) / 2.0F);
         int y = Math.round(centerY - (float)Math.cos(angle) * (inner + outer) / 2.0F);
         List<IReorderingProcessor> lines = this.font.split(new StringTextComponent(toggle.label), Math.max(40, (int)(outer - inner) - 4));
         int top = y - (lines.size() * 10 + 10) / 2;

         for (int line = 0; line < lines.size(); line++) {
            this.font.drawShadow(matrices, lines.get(line), (float)(x - this.font.width(lines.get(line)) / 2), (float)(top + line * 10), 0xFFFFFF);
         }

         drawCenteredString(matrices, this.font, new TranslationTextComponent(on ? "options.on" : "options.off"), x, top + lines.size() * 10, on ? 0xBFE4FF : 0x98A2B0);
      }

      drawCenteredString(matrices, this.font, this.title, (int)centerX, (int)centerY - 4, 0xFFFFFF);
      if (this.pages() > 1) {
         drawCenteredString(matrices, this.font, new StringTextComponent(this.page + 1 + " / " + this.pages()), (int)centerX, (int)centerY + 7, 0x98A2B0);
      }

      super.render(matrices, mouseX, mouseY, partialTicks);
   }

   private static void slice(Matrix4f pose, float centerX, float centerY, float inner, float outer, int place, int count, int color) {
      int steps = Math.max(3, 72 / count);
      double gap = count == 1 ? 0.0 : 0.018;
      double from = Math.PI * 2.0 * ((double)place - 0.5) / (double)count + gap;
      double to = Math.PI * 2.0 * ((double)place + 0.5) / (double)count - gap;
      BufferBuilder buffer = Tessellator.getInstance().getBuilder();
      // 5 is a triangle strip
      buffer.begin(5, DefaultVertexFormats.POSITION_COLOR);

      for (int i = 0; i <= steps; i++) {
         double angle = from + (to - from) * (double)i / (double)steps;
         float x = (float)Math.sin(angle);
         float y = -(float)Math.cos(angle);
         point(buffer, pose, centerX + x * inner, centerY + y * inner, color);
         point(buffer, pose, centerX + x * outer, centerY + y * outer, color);
      }

      Tessellator.getInstance().end();
   }

   private static void point(BufferBuilder buffer, Matrix4f pose, float x, float y, int color) {
      buffer.vertex(pose, x, y, 0.0F).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      return button == 0 && this.use(this.pointedAt(mouseX, mouseY)) || super.mouseClicked(mouseX, mouseY, button);
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
      this.page = Math.floorMod(this.page - (int)Math.signum(amount), this.pages());
      return true;
   }

   @Override
   public boolean keyPressed(int key, int scanCode, int modifiers) {
      if (GunStateTracker.TOGGLES_KEY.matches(key, scanCode)) {
         this.onClose();
         return true;
      }

      return super.keyPressed(key, scanCode, modifiers);
   }

   @Override
   public boolean keyReleased(int key, int scanCode, int modifiers) {
      if (GunStateTracker.TOGGLES_KEY.matches(key, scanCode) && System.currentTimeMillis() - this.opened > HOLD) {
         double scale = (double)this.width / (double)this.minecraft.getWindow().getScreenWidth();
         this.use(this.pointedAt(this.minecraft.mouseHandler.xpos() * scale, this.minecraft.mouseHandler.ypos() * scale));
         this.onClose();
         return true;
      }

      return super.keyReleased(key, scanCode, modifiers);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
