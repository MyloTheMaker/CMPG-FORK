package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.lang.reflect.Method;
import net.cpgs.anim.OscillatingTintState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.common.sorted.portalgun.skins.ColorPickerWidget;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.portalmod.common.sorted.portalgun.skins.SkinEntryWidget;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {SkinSelectorScreen.class},
   remap = false
)
public abstract class SkinSelectorTintCycleMixin extends Screen {
   @Shadow
   private SkinEntryWidget selectedSkin;
   @Shadow
   private ColorPickerWidget colorPickerWidget;
   @Unique
   private ColorPickerWidget cpgs$endColorPicker;
   @Unique
   private TextFieldWidget cpgs$cycleSpeedField;
   @Unique
   private TextFieldWidget cpgs$startHexField;
   @Unique
   private TextFieldWidget cpgs$endHexField;
   @Unique
   private Button cpgs$sameColorButton;

   private SkinSelectorTintCycleMixin() {
      super(new StringTextComponent(""));
   }

   @Inject(
      method = {"init"},
      at = {@At("RETURN")},
      remap = true
   )
   private void cpgs$initEndPicker(CallbackInfo var1) {
      int var2 = (this.field_230708_k_ - 328) / 2;
      int var3 = (this.field_230709_l_ - 172) / 2;
      this.cpgs$endColorPicker = new ColorPickerWidget(var2 + 333, var3 + 113, 75, 57);
      this.cpgs$cycleSpeedField = new TextFieldWidget(this.field_230712_o_, var2 + 333, var3 + 45, 75, 14, new StringTextComponent("Cycle Speed"));
      this.cpgs$cycleSpeedField.func_146203_f(8);
      this.cpgs$cycleSpeedField.func_200675_a(SkinSelectorTintCycleMixin::cpgs$isCycleSpeedText);
      this.cpgs$cycleSpeedField.func_146180_a(OscillatingTintState.getCycleSecondsText());
      this.cpgs$cycleSpeedField.func_212954_a(var0 -> {
         OscillatingTintState.setCycleSecondsFromText(var0);
         OscillatingTintState.save();
      });
      this.func_230480_a_(this.cpgs$cycleSpeedField);
      this.cpgs$startHexField = new TextFieldWidget(this.field_230712_o_, var2 + 222, var3 + 196, 75, 14, new StringTextComponent("Start Hex Code"));
      this.cpgs$startHexField.func_146203_f(7);
      this.cpgs$startHexField.func_200675_a(SkinSelectorTintCycleMixin::cpgs$isHexText);
      this.cpgs$startHexField.func_212954_a(var1x -> {
         if (this.cpgs$selectedSkinTintable() && this.colorPickerWidget != null) {
            Colour var2x = cpgs$parseHexColour(var1x);
            if (var2x != null) {
               this.cpgs$setPickerColor(this.colorPickerWidget, var2x);
               this.cpgs$pushSelectedColors();
               OscillatingTintState.save();
            }
         }
      });
      this.func_230480_a_(this.cpgs$startHexField);
      this.cpgs$endHexField = new TextFieldWidget(this.field_230712_o_, var2 + 337, var3 + 196, 75, 14, new StringTextComponent("End Hex Code"));
      this.cpgs$endHexField.func_146203_f(7);
      this.cpgs$endHexField.func_200675_a(SkinSelectorTintCycleMixin::cpgs$isHexText);
      this.cpgs$endHexField.func_212954_a(var1x -> {
         if (this.cpgs$selectedSkinTintable() && this.cpgs$endColorPicker != null) {
            Colour var2x = cpgs$parseHexColour(var1x);
            if (var2x != null) {
               this.cpgs$setPickerColor(this.cpgs$endColorPicker, var2x);
               this.cpgs$pushSelectedColors();
               OscillatingTintState.save();
            }
         }
      });
      this.func_230480_a_(this.cpgs$endHexField);
      this.cpgs$sameColorButton = new Button(var2 + 333, var3 + 72, 75, 20, new StringTextComponent("Same Color"), var1x -> {
         if (this.cpgs$selectedSkinTintable() && this.colorPickerWidget != null && this.cpgs$endColorPicker != null) {
            this.cpgs$setPickerColor(this.cpgs$endColorPicker, this.colorPickerWidget.getTint());
            this.cpgs$pushSelectedColors();
            this.cpgs$syncHexFieldsFromPickers();
            OscillatingTintState.save();
         }
      });
      this.cpgs$syncEndPickerToSelectedSkin();
      this.cpgs$syncHexFieldsFromPickers();
      this.cpgs$setTintControlsVisible(this.cpgs$selectedSkinTintable());
   }

   @Inject(
      method = {"renderColorPicker"},
      at = {@At("RETURN")}
   )
   private void cpgs$renderEndPicker(MatrixStack var1, int var2, int var3, float var4, CallbackInfo var5) {
      boolean var6 = this.cpgs$selectedSkinTintable();
      this.cpgs$setTintControlsVisible(var6);
      if (var6 && this.cpgs$endColorPicker != null) {
         int var7 = (this.field_230708_k_ - 328) / 2;
         int var8 = (this.field_230709_l_ - 172) / 2;
         this.field_230712_o_.func_238405_a_(var1, "Cycle Speed", (float)(var7 + 340), (float)(var8 + 33), 16777215);
         if (this.cpgs$cycleSpeedField != null) {
            this.cpgs$cycleSpeedField.func_230430_a_(var1, var2, var3, var4);
         }

         if (this.cpgs$sameColorButton != null) {
            this.cpgs$sameColorButton.func_230430_a_(var1, var2, var3, var4);
         }

         this.cpgs$endColorPicker.func_230430_a_(var1, var2, var3, var4);
         this.field_230712_o_.func_238405_a_(var1, "Start Color", (float)(var7 + 220), (float)(var8 + 174), 16777215);
         this.field_230712_o_.func_238405_a_(var1, "End Color", (float)(var7 + 338), (float)(var8 + 174), 16777215);
         this.cpgs$syncHexFieldsFromPickers();
         if (this.cpgs$startHexField != null) {
            this.cpgs$startHexField.func_230430_a_(var1, var2, var3, var4);
         }

         if (this.cpgs$endHexField != null) {
            this.cpgs$endHexField.func_230430_a_(var1, var2, var3, var4);
         }

         this.cpgs$pushSelectedColors();
      }
   }

   @Inject(
      method = {"selectEntry"},
      at = {@At("RETURN")}
   )
   private void cpgs$afterSelectEntry(SkinEntryWidget var1, boolean var2, CallbackInfo var3) {
      this.cpgs$syncEndPickerToSelectedSkin();
      this.cpgs$syncHexFieldsFromPickers();
      this.cpgs$setTintControlsVisible(this.cpgs$selectedSkinTintable());
      this.cpgs$pushSelectedColors();
   }

   @Inject(
      method = {"mouseClicked"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = true
   )
   private void cpgs$mouseClicked(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      if (this.cpgs$cycleSpeedField != null) {
         this.cpgs$cycleSpeedField.func_146195_b(false);
      }

      if (this.cpgs$startHexField != null) {
         this.cpgs$startHexField.func_146195_b(false);
      }

      if (this.cpgs$endHexField != null) {
         this.cpgs$endHexField.func_146195_b(false);
      }

      if (this.cpgs$selectedSkinTintable() && this.cpgs$cycleSpeedField != null && this.cpgs$cycleSpeedField.func_231044_a_(var1, var3, var5)) {
         this.cpgs$cycleSpeedField.func_146195_b(true);
         this.func_231035_a_(this.cpgs$cycleSpeedField);
         var6.setReturnValue(true);
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$startHexField != null && this.cpgs$startHexField.func_231044_a_(var1, var3, var5)) {
         this.cpgs$startHexField.func_146195_b(true);
         this.func_231035_a_(this.cpgs$startHexField);
         var6.setReturnValue(true);
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$endHexField != null && this.cpgs$endHexField.func_231044_a_(var1, var3, var5)) {
         this.cpgs$endHexField.func_146195_b(true);
         this.func_231035_a_(this.cpgs$endHexField);
         var6.setReturnValue(true);
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$sameColorButton != null && this.cpgs$sameColorButton.func_231044_a_(var1, var3, var5)) {
         var6.setReturnValue(true);
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$endColorPicker != null && this.cpgs$endColorPicker.func_231044_a_(var1, var3, var5)) {
         var6.setReturnValue(true);
      }
   }

   @Inject(
      method = {"keyPressed"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = true
   )
   private void cpgs$keyPressed(int var1, int var2, int var3, CallbackInfoReturnable<Boolean> var4) {
      if (this.cpgs$selectedSkinTintable() && this.cpgs$cycleSpeedField != null && this.cpgs$cycleSpeedField.func_212955_f()) {
         var4.setReturnValue(this.cpgs$cycleSpeedField.func_231046_a_(var1, var2, var3));
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$startHexField != null && this.cpgs$startHexField.func_212955_f()) {
         var4.setReturnValue(this.cpgs$startHexField.func_231046_a_(var1, var2, var3));
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$endHexField != null && this.cpgs$endHexField.func_212955_f()) {
         var4.setReturnValue(this.cpgs$endHexField.func_231046_a_(var1, var2, var3));
      }
   }

   @Inject(
      method = {"charTyped"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = true
   )
   private void cpgs$charTyped(char var1, int var2, CallbackInfoReturnable<Boolean> var3) {
      if (this.cpgs$selectedSkinTintable() && this.cpgs$cycleSpeedField != null && this.cpgs$cycleSpeedField.func_212955_f()) {
         var3.setReturnValue(this.cpgs$cycleSpeedField.func_231042_a_(var1, var2));
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$startHexField != null && this.cpgs$startHexField.func_212955_f()) {
         var3.setReturnValue(this.cpgs$startHexField.func_231042_a_(var1, var2));
      } else if (this.cpgs$selectedSkinTintable() && this.cpgs$endHexField != null && this.cpgs$endHexField.func_212955_f()) {
         var3.setReturnValue(this.cpgs$endHexField.func_231042_a_(var1, var2));
      }
   }

   @Inject(
      method = {"mouseReleased"},
      at = {@At("TAIL")},
      remap = true
   )
   private void cpgs$mouseReleased(double var1, double var3, int var5, CallbackInfoReturnable<Boolean> var6) {
      if (this.cpgs$endColorPicker != null) {
         this.cpgs$endColorPicker.mouseReleasedAnywhere(var5);
         this.cpgs$pushSelectedColors();
         this.cpgs$syncHexFieldsFromPickers();
         OscillatingTintState.save();
      }
   }

   @Inject(
      method = {"mouseMoved", "func_212927_b"},
      at = {@At("TAIL")},
      remap = false
   )
   private void cpgs$mouseDragged(double var1, double var3, CallbackInfo var5) {
      if (this.cpgs$selectedSkinTintable() && this.cpgs$endColorPicker != null) {
         this.cpgs$endColorPicker.func_212927_b(var1, var3);
         this.cpgs$pushSelectedColors();
         this.cpgs$syncHexFieldsFromPickers();
      }
   }

   @Unique
   private boolean cpgs$selectedSkinTintable() {
      return this.selectedSkin != null && this.selectedSkin.getSkin() != null && this.selectedSkin.getSkin().tintable;
   }

   @Unique
   private void cpgs$pushSelectedColors() {
      if (this.cpgs$selectedSkinTintable() && this.colorPickerWidget != null && this.cpgs$endColorPicker != null) {
         PortalGunSkin var1 = this.selectedSkin.getSkin();
         OscillatingTintState.set(var1.skin_id, this.colorPickerWidget.getTint(), this.cpgs$endColorPicker.getTint());
      }
   }

   @Unique
   private void cpgs$setTintControlsVisible(boolean var1) {
      if (this.cpgs$cycleSpeedField != null) {
         this.cpgs$cycleSpeedField.field_230693_o_ = var1;
         this.cpgs$cycleSpeedField.field_230694_p_ = var1;
         if (!var1) {
            this.cpgs$cycleSpeedField.func_146195_b(false);
         }
      }

      if (this.cpgs$startHexField != null) {
         this.cpgs$startHexField.field_230693_o_ = var1;
         this.cpgs$startHexField.field_230694_p_ = var1;
         if (!var1) {
            this.cpgs$startHexField.func_146195_b(false);
         }
      }

      if (this.cpgs$endHexField != null) {
         this.cpgs$endHexField.field_230693_o_ = var1;
         this.cpgs$endHexField.field_230694_p_ = var1;
         if (!var1) {
            this.cpgs$endHexField.func_146195_b(false);
         }
      }

      if (this.cpgs$sameColorButton != null) {
         this.cpgs$sameColorButton.field_230693_o_ = var1;
         this.cpgs$sameColorButton.field_230694_p_ = var1;
      }
   }

   @Unique
   private void cpgs$syncHexFieldsFromPickers() {
      if (this.cpgs$selectedSkinTintable()) {
         if (this.colorPickerWidget != null && this.cpgs$startHexField != null && !this.cpgs$startHexField.func_212955_f()) {
            String var1 = cpgs$toHexText(this.colorPickerWidget.getTint());
            if (!var1.equals(this.cpgs$startHexField.func_146179_b())) {
               this.cpgs$startHexField.func_146180_a(var1);
            }
         }

         if (this.cpgs$endColorPicker != null && this.cpgs$endHexField != null && !this.cpgs$endHexField.func_212955_f()) {
            String var2 = cpgs$toHexText(this.cpgs$endColorPicker.getTint());
            if (!var2.equals(this.cpgs$endHexField.func_146179_b())) {
               this.cpgs$endHexField.func_146180_a(var2);
            }
         }
      }
   }

   @Unique
   private void cpgs$syncEndPickerToSelectedSkin() {
      if (this.cpgs$selectedSkinTintable() && this.cpgs$endColorPicker != null && this.colorPickerWidget != null) {
         int var1 = this.colorPickerWidget.getTint().getRGBValue();
         int var2 = OscillatingTintState.getEndRgb(this.selectedSkin.getSkin().skin_id, var1);
         this.cpgs$setPickerColor(this.cpgs$endColorPicker, new Colour(var2));
      }
   }

   @Unique
   private void cpgs$setPickerColor(ColorPickerWidget var1, Colour var2) {
      try {
         Vec3 var3 = var2.getHSV();
         Method var4 = ColorPickerWidget.class.getDeclaredMethod("setHue", float.class);
         Method var5 = ColorPickerWidget.class.getDeclaredMethod("setSaturation", float.class);
         Method var6 = ColorPickerWidget.class.getDeclaredMethod("setValue", float.class);
         Method var7 = ColorPickerWidget.class.getDeclaredMethod("updateSVPickerCursor");
         Method var8 = ColorPickerWidget.class.getDeclaredMethod("updateHuePickerCursor");
         var4.setAccessible(true);
         var5.setAccessible(true);
         var6.setAccessible(true);
         var7.setAccessible(true);
         var8.setAccessible(true);
         var4.invoke(var1, (float)var3.x);
         var5.invoke(var1, (float)var3.y);
         var6.invoke(var1, (float)var3.z);
         var7.invoke(var1);
         var8.invoke(var1);
      } catch (Exception var9) {
      }
   }

   @Unique
   private static boolean cpgs$isCycleSpeedText(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         if (var0.length() > 8) {
            return false;
         } else {
            int var1 = 0;

            for (int var2 = 0; var2 < var0.length(); var2++) {
               char var3 = var0.charAt(var2);
               if (var3 == '.') {
                  if (++var1 > 1) {
                     return false;
                  }
               } else if (!Character.isDigit(var3)) {
                  return false;
               }
            }

            return true;
         }
      } else {
         return true;
      }
   }

   @Unique
   private static boolean cpgs$isHexText(String var0) {
      if (var0 != null && !var0.isEmpty()) {
         if (var0.length() > 7) {
            return false;
         } else {
            for (int var1 = 0; var1 < var0.length(); var1++) {
               char var2 = var0.charAt(var1);
               if ((var1 != 0 || var2 != '#') && (var2 < '0' || var2 > '9') && (var2 < 'a' || var2 > 'f') && (var2 < 'A' || var2 > 'F')) {
                  return false;
               }
            }

            return true;
         }
      } else {
         return true;
      }
   }

   @Unique
   private static Colour cpgs$parseHexColour(String var0) {
      if (var0 == null) {
         return null;
      } else {
         String var1 = var0.trim();
         if (var1.startsWith("#")) {
            var1 = var1.substring(1);
         }

         if (var1.length() != 6) {
            return null;
         } else {
            try {
               return new Colour(Integer.parseInt(var1, 16));
            } catch (NumberFormatException var3) {
               return null;
            }
         }
      }
   }

   @Unique
   private static String cpgs$toHexText(Colour var0) {
      int var1 = var0.getRGBValue() & 16777215;
      String var2 = Integer.toHexString(var1).toUpperCase();

      while (var2.length() < 6) {
         var2 = "0" + var2;
      }

      return "#" + var2;
   }
}
