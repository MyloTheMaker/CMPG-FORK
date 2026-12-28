package net.cpgs.ui;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.cpgs.anim.GunSliders;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.anim.GunToggle;
import net.cpgs.anim.GunToggles;
import net.cpgs.config.GunOptions;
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
   private static final int SLIDER_HEIGHT = 27;
   private final String skin;
   private final long opened = System.currentTimeMillis();
   private int page;
   /** The slider that is being moved, or -1. */
   private int moving = -1;
   /** The numbers of the two for the volume, which are on every gun. */
   private static final int VOLUME = 100;
   private static final int VOLUME_WIDTH = 74;

   public GunToggleScreen(String skin) {
      super(new TranslationTextComponent("screen.customizableportalgunskins.toggles"));
      this.skin = skin;
   }

   private List<GunToggle> toggles() {
      return CustomModelManager.getToggles(this.skin);
   }

   private List<String> sliders() {
      return CustomModelManager.getSliders(this.skin);
   }

   /** The wheel makes room for the sliders on its right. */
   private float centerX() {
      return (float)this.width / 2.0F - (this.sliders().isEmpty() ? 0.0F : Math.min(62.0F, (float)this.width / 6.0F));
   }

   private int slidersLeft() {
      return (int)(this.centerX() + this.outer() + 18.0F);
   }

   private int slidersWidth() {
      return Math.min(120, this.width - this.slidersLeft() - 10);
   }

   private int slidersTop() {
      return this.height / 2 - this.sliders().size() * SLIDER_HEIGHT / 2;
   }

   private int sliderAt(double mouseX, double mouseY) {
      int place = (int)Math.floor((mouseY - (double)this.slidersTop()) / (double)SLIDER_HEIGHT);
      return mouseX >= (double)(this.slidersLeft() - 6) && place >= 0 && place < this.sliders().size() ? place : -1;
   }

   private int volumeTop(int which) {
      return this.height - 4 - (2 - which) * 24;
   }

   /** The volume in the corner the mouse is on: 0 for the own gun, 1 for all others, or -1. */
   private int volumeAt(double mouseX, double mouseY) {
      int which = (int)Math.floor((mouseY - (double)this.volumeTop(0)) / 24.0);
      return mouseX >= 4.0 && mouseX < (double)(VOLUME_WIDTH + 12) && which >= 0 && which < 2 ? which : -1;
   }

   private void moveSlider(double mouseX) {
      if (this.moving >= VOLUME) {
         GunOptions.setVolume(this.moving == VOLUME, (float)((mouseX - 8.0) / (double)VOLUME_WIDTH));
      }

      if (this.moving >= 0 && this.moving < this.sliders().size()) {
         GunSliders.set(this.skin, this.sliders().get(this.moving), (float)((mouseX - (double)this.slidersLeft()) / (double)this.slidersWidth()));
      }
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
      if (this.moving >= 0 || this.sliderAt(mouseX, mouseY) >= 0 || this.volumeAt(mouseX, mouseY) >= 0) {
         return -1;
      }

      double x = mouseX - (double)this.centerX();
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
      if (this.toggles().isEmpty() && this.sliders().isEmpty()) {
         this.onClose();
      }
   }

   @Override
   public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
      List<GunToggle> toggles = this.toggles();
      int count = this.count();
      int hovered = this.pointedAt((double)mouseX, (double)mouseY);
      float centerX = this.centerX();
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

      List<String> sliders = this.sliders();
      int left = this.slidersLeft();
      int wide = this.slidersWidth();
      // Every corner of a bar has a colour of its own.
      RenderSystem.shadeModel(7425);

      for (int i = 0; i < sliders.size(); i++) {
         int top = this.slidersTop() + i * SLIDER_HEIGHT;
         float value = GunSliders.get(this.skin, sliders.get(i));
         boolean lit = this.moving == i || this.moving < 0 && this.sliderAt((double)mouseX, (double)mouseY) == i;
         bar(pose, (float)(left - 6), (float)top, (float)(left + wide + 6), (float)(top + SLIDER_HEIGHT - 2), lit ? 0xD0303A4C : 0xB010141C, lit ? 0xD0303A4C : 0xB010141C);
         if (isHue(sliders.get(i))) {
            for (int part = 0; part < 12; part++) {
               bar(pose, (float)left + (float)(wide * part) / 12.0F, (float)(top + 14), (float)left + (float)(wide * (part + 1)) / 12.0F, (float)(top + 20), rainbow((float)part / 12.0F), rainbow((float)(part + 1) / 12.0F));
            }
         } else {
            bar(pose, (float)left, (float)(top + 14), (float)(left + wide), (float)(top + 20), 0xFF2A3342, 0xFF2A3342);
            bar(pose, (float)left, (float)(top + 14), (float)left + (float)wide * value, (float)(top + 20), 0xFF1E6FB8, 0xFF7CC4FF);
         }

         float knob = (float)left + (float)wide * value;
         bar(pose, knob - 2.5F, (float)(top + 11), knob + 2.5F, (float)(top + 23), 0xFF10141C, 0xFF10141C);
         bar(pose, knob - 1.5F, (float)(top + 12), knob + 1.5F, (float)(top + 22), 0xFFFFFFFF, 0xFFFFFFFF);
      }

      for (int i = 0; i < 2; i++) {
         int top = this.volumeTop(i);
         float value = GunOptions.getVolume(i == 0);
         int back = this.moving == VOLUME + i || this.moving < 0 && this.volumeAt((double)mouseX, (double)mouseY) == i ? 0xD0303A4C : 0xB010141C;
         float knob = 8.0F + (float)VOLUME_WIDTH * value;
         bar(pose, 4.0F, (float)top, (float)(VOLUME_WIDTH + 12), (float)(top + 22), back, back);
         bar(pose, 8.0F, (float)(top + 14), (float)(8 + VOLUME_WIDTH), (float)(top + 18), 0xFF2A3342, 0xFF2A3342);
         bar(pose, 8.0F, (float)(top + 14), knob, (float)(top + 18), 0xFF1E6FB8, 0xFF7CC4FF);
         bar(pose, knob - 1.5F, (float)(top + 12), knob + 1.5F, (float)(top + 20), 0xFFFFFFFF, 0xFFFFFFFF);
      }

      RenderSystem.shadeModel(7424);
      RenderSystem.enableCull();
      RenderSystem.enableTexture();
      RenderSystem.disableBlend();

      for (int i = 0; i < 2; i++) {
         this.font.drawShadow(matrices, new TranslationTextComponent("screen.customizableportalgunskins.volume." + i), 8.0F, (float)(this.volumeTop(i) + 3), 0xFFFFFF);
      }

      for (int i = 0; i < sliders.size(); i++) {
         this.font.drawShadow(matrices, GunSliders.label(sliders.get(i)), (float)left, (float)(this.slidersTop() + i * SLIDER_HEIGHT + 3), 0xFFFFFF);
      }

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

      if (count > 0) {
         drawCenteredString(matrices, this.font, this.title, (int)centerX, (int)centerY - 4, 0xFFFFFF);
      }

      if (this.pages() > 1) {
         drawCenteredString(matrices, this.font, new StringTextComponent(this.page + 1 + " / " + this.pages()), (int)centerX, (int)centerY + 7, 0x98A2B0);
      }

      super.render(matrices, mouseX, mouseY, partialTicks);
   }

   private static boolean isHue(String id) {
      return id.contains("hue") || id.equals("color") || id.equals("colour");
   }

   private static int rainbow(float turn) {
      return 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(turn % 1.0F, 0.85F, 1.0F);
   }

   private static void bar(Matrix4f pose, float left, float top, float right, float bottom, int from, int to) {
      BufferBuilder buffer = Tessellator.getInstance().getBuilder();
      // 7 is a list of rectangles
      buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
      point(buffer, pose, left, top, from);
      point(buffer, pose, left, bottom, from);
      point(buffer, pose, right, bottom, to);
      point(buffer, pose, right, top, to);
      Tessellator.getInstance().end();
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
      if (button == 0 && this.sliderAt(mouseX, mouseY) >= 0) {
         this.moving = this.sliderAt(mouseX, mouseY);
         this.moveSlider(mouseX);
         return true;
      }

      if (button == 0 && this.volumeAt(mouseX, mouseY) >= 0) {
         this.moving = VOLUME + this.volumeAt(mouseX, mouseY);
         this.moveSlider(mouseX);
         return true;
      }

      return button == 0 && this.use(this.pointedAt(mouseX, mouseY)) || super.mouseClicked(mouseX, mouseY, button);
   }

   @Override
   public void mouseMoved(double mouseX, double mouseY) {
      this.moveSlider(mouseX);
   }

   @Override
   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      if (this.moving >= 0) {
         this.save();
         this.moving = -1;
         return true;
      }

      return super.mouseReleased(mouseX, mouseY, button);
   }

   @Override
   public void removed() {
      if (this.moving >= 0) {
         this.save();
      }
   }

   private void save() {
      if (this.moving >= VOLUME) {
         GunOptions.save();
      } else {
         GunSliders.save();
      }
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
