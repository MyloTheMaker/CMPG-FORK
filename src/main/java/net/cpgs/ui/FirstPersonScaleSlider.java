package net.cpgs.ui;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.Locale;
import net.cpgs.config.ExtraModelTransformSettings;
import net.cpgs.config.FirstPersonScaleSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.widget.AbstractSlider;
import net.minecraft.util.text.StringTextComponent;

public final class FirstPersonScaleSlider extends AbstractSlider {
   public static final int MODE_SCALE = 0;
   public static final int MODE_TRANSLATE_X = 1;
   public static final int MODE_TRANSLATE_Y = 2;
   public static final int MODE_TRANSLATE_Z = 3;
   public static final int MODE_THIRD_X = 4;
   public static final int MODE_THIRD_Y = 5;
   public static final int MODE_THIRD_Z = 6;
   public static final int MODE_ROTATE_X = 7;
   public static final int MODE_ROTATE_Y = 8;
   public static final int MODE_ROTATE_Z = 9;
   public static final int MODE_MORE_TOGGLE = 10;
   public static final int MODE_THIRD_HEADER = 11;
   public static final int MODE_ROTATION_HEADER = 12;
   public static final int MODE_RESET_ALL = 13;
   private static boolean extraShown;
   private static int resetGeneration;
   private String skinId;
   private final int mode;
   private int seenResetGeneration;

   public FirstPersonScaleSlider(int var1, int var2, int var3, int var4, String var5) {
      this(var1, var2, var3, var4, var5, 0);
   }

   public FirstPersonScaleSlider(int var1, int var2, int var3, int var4, String var5, int var6) {
      super(var1, var2, var3, var4, new StringTextComponent(""), toSliderValue(var5, var6));
      this.skinId = normalize(var5);
      this.mode = var6;
      this.seenResetGeneration = resetGeneration;
      this.updateMessage();
   }

   public void setSkin(String var1) {
      String var2 = normalize(var1);
      if (!var2.equals(this.skinId)) {
         this.skinId = var2;
         this.value = toSliderValue(var2, this.mode);
         this.updateMessage();
      }
   }

   public void setShown(boolean var1) {
      boolean var2 = var1;
      boolean var3 = var1;
      if (this.isExtraControl()) {
         var2 = var1 && extraShown;
         var3 = var2;
      } else if (this.isHeader()) {
         var2 = var1 && extraShown;
         var3 = false;
      } else if (this.mode == 10 || this.mode == 13) {
         var2 = var1;
         var3 = var1;
      }

      this.visible = var2;
      this.active = var3;
      this.syncAfterReset();
   }

   public boolean mouseClicked(double var1, double var3, int var5) {
      if (this.mode == 13 && this.visible && this.isMouseInside(var1, var3)) {
         this.resetCurrentSkin();
         return true;
      } else if (this.mode == 10 && this.visible && this.isMouseInside(var1, var3)) {
         extraShown = !extraShown;
         this.updateMessage();
         return true;
      } else {
         return this.isHeader() ? false : super.mouseClicked(var1, var3, var5);
      }
   }

   public boolean mouseDragged(double var1, double var3, int var5, double var6, double var8) {
      return this.mode != 10 && this.mode != 13 && !this.isHeader() ? super.mouseDragged(var1, var3, var5, var6, var8) : false;
   }

   protected void renderBg(MatrixStack var1, Minecraft var2, int var3, int var4) {
      if (this.isSliderMode()) {
         super.renderBg(var1, var2, var3, var4);
      }
   }

   public void render(MatrixStack var1, int var2, int var3, float var4) {
      this.syncAfterReset();
      super.render(var1, var2, var3, var4);
   }

   protected void updateMessage() {
      if (this.mode == 0) {
         this.setMessage(new StringTextComponent("Size " + String.format(Locale.ROOT, "%.2fx", this.getScale())));
      } else if (this.mode == 13) {
         this.setMessage(new StringTextComponent("Reset All"));
      } else if (this.mode == 10) {
         this.setMessage(new StringTextComponent("More Sliders"));
      } else if (this.mode == 11) {
         this.setMessage(new StringTextComponent("Third Person"));
      } else if (this.mode == 12) {
         this.setMessage(new StringTextComponent("Rotation"));
      } else if (this.isRotationMode()) {
         this.setMessage(new StringTextComponent(this.labelPrefix() + " " + String.format(Locale.ROOT, "%+.2f", this.getRotation())));
      } else if (this.isThirdPersonTranslationMode()) {
         this.setMessage(new StringTextComponent(this.labelPrefix() + " " + String.format(Locale.ROOT, "%+.2f", this.getThirdPersonTranslation())));
      } else {
         this.setMessage(new StringTextComponent(this.labelPrefix() + " " + String.format(Locale.ROOT, "%+.2f", this.getTranslation())));
      }
   }

   protected void applyValue() {
      if (this.mode == 0) {
         FirstPersonScaleSettings.setScale(this.skinId, this.getScale());
      } else if (this.isFirstPersonTranslationMode()) {
         FirstPersonScaleSettings.setTranslation(this.skinId, this.axis(), this.getTranslation());
      } else if (this.isThirdPersonTranslationMode()) {
         ExtraModelTransformSettings.setThirdPersonTranslation(this.skinId, this.axis(), this.getThirdPersonTranslation());
      } else if (this.isRotationMode()) {
         ExtraModelTransformSettings.setFirstPersonRotation(this.skinId, this.axis(), this.getRotation());
      }
   }

   private boolean isMouseInside(double var1, double var3) {
      return var1 >= (double)this.x
         && var3 >= (double)this.y
         && var1 < (double)(this.x + this.width)
         && var3 < (double)(this.y + this.height);
   }

   private float getScale() {
      float var1 = 0.25F + (float)this.value * 3.75F;
      return (float)Math.round(var1 * 20.0F) / 20.0F;
   }

   private float getTranslation() {
      float var1 = -8.0F + (float)this.value * 16.0F;
      return (float)Math.round(var1 * 20.0F) / 20.0F;
   }

   private float getThirdPersonTranslation() {
      float var1 = -0.3F + (float)this.value * 0.6F;
      return (float)Math.round(var1 * 100.0F) / 100.0F;
   }

   private float getRotation() {
      float var1 = -10.0F + (float)this.value * 20.0F;
      return (float)Math.round(var1 * 4.0F) / 4.0F;
   }

   private void resetCurrentSkin() {
      FirstPersonScaleSettings.setScale(this.skinId, 1.0F);
      FirstPersonScaleSettings.setTranslation(this.skinId, 0, 0.0F);
      FirstPersonScaleSettings.setTranslation(this.skinId, 1, 0.0F);
      FirstPersonScaleSettings.setTranslation(this.skinId, 2, 0.0F);
      ExtraModelTransformSettings.reset(this.skinId);
      resetGeneration++;
      this.syncAfterReset();
   }

   private void syncAfterReset() {
      if (this.seenResetGeneration != resetGeneration) {
         this.value = toSliderValue(this.skinId, this.mode);
         this.seenResetGeneration = resetGeneration;
         this.updateMessage();
      }
   }

   private int axis() {
      if (this.mode != 2 && this.mode != 5 && this.mode != 8) {
         return this.mode != 3 && this.mode != 6 && this.mode != 9 ? 0 : 2;
      } else {
         return 1;
      }
   }

   private String labelPrefix() {
      if (this.axis() == 1) {
         return "Y";
      } else {
         return this.axis() == 2 ? "Z" : "X";
      }
   }

   private boolean isFirstPersonTranslationMode() {
      return this.mode == 1 || this.mode == 2 || this.mode == 3;
   }

   private boolean isThirdPersonTranslationMode() {
      return this.mode == 4 || this.mode == 5 || this.mode == 6;
   }

   private boolean isRotationMode() {
      return this.mode == 7 || this.mode == 8 || this.mode == 9;
   }

   private boolean isExtraControl() {
      return this.isThirdPersonTranslationMode() || this.isRotationMode();
   }

   private boolean isHeader() {
      return this.mode == 11 || this.mode == 12;
   }

   private boolean isSliderMode() {
      return this.mode != 10 && this.mode != 13 && !this.isHeader();
   }

   private static double toSliderValue(String var0, int var1) {
      if (var1 == 0) {
         return toScaleSliderValue(FirstPersonScaleSettings.getScale(var0));
      } else if (var1 == 1 || var1 == 2 || var1 == 3) {
         return toTranslationSliderValue(FirstPersonScaleSettings.getTranslation(var0, axis(var1)));
      } else if (var1 != 4 && var1 != 5 && var1 != 6) {
         return var1 != 7 && var1 != 8 && var1 != 9 ? 0.5 : toRotationSliderValue(ExtraModelTransformSettings.getFirstPersonRotation(var0, axis(var1)));
      } else {
         return toThirdPersonTranslationSliderValue(ExtraModelTransformSettings.getThirdPersonTranslation(var0, axis(var1)));
      }
   }

   private static double toScaleSliderValue(float var0) {
      float var1 = FirstPersonScaleSettings.clamp(var0);
      return (double)((var1 - 0.25F) / 3.75F);
   }

   private static double toTranslationSliderValue(float var0) {
      float var1 = FirstPersonScaleSettings.clampTranslation(var0);
      return (double)((var1 - -8.0F) / 16.0F);
   }

   private static double toThirdPersonTranslationSliderValue(float var0) {
      float var1 = ExtraModelTransformSettings.clampTranslation(var0);
      return (double)((var1 - -0.3F) / 0.6F);
   }

   private static double toRotationSliderValue(float var0) {
      float var1 = ExtraModelTransformSettings.clampRotation(var0);
      return (double)((var1 - -10.0F) / 20.0F);
   }

   private static int axis(int var0) {
      if (var0 != 2 && var0 != 5 && var0 != 8) {
         return var0 != 3 && var0 != 6 && var0 != 9 ? 0 : 2;
      } else {
         return 1;
      }
   }

   private static String normalize(String var0) {
      return var0 == null ? "" : var0.trim();
   }
}
