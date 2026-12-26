package net.cpgs.ui;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.lang.reflect.Method;
import net.cpgs.config.PortalColorOverrideSettings;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.common.sorted.portalgun.skins.ColorPickerWidget;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.Colour;

public class PortalColorOverrideScreen extends Screen {
   private static final int PICKER_WIDTH = 75;
   private static final int PICKER_HEIGHT = 57;
   private final Screen lastScreen;
   private ColorPickerWidget primaryPicker;
   private ColorPickerWidget secondaryPicker;
   private TextFieldWidget primaryHexField;
   private TextFieldWidget secondaryHexField;
   private boolean syncingHexFields;

   public PortalColorOverrideScreen(Screen var1) {
      super(new StringTextComponent("Portal Colors"));
      this.lastScreen = var1;
   }

   protected void func_231160_c_() {
      int var1 = this.field_230708_k_ / 2;
      int var2 = Math.max(48, this.field_230709_l_ / 2 - 58);
      int var3 = var1 - 120;
      int var4 = var1 + 45;
      this.primaryPicker = new ColorPickerWidget(var3, var2, 75, 57);
      this.secondaryPicker = new ColorPickerWidget(var4, var2, 75, 57);
      setPickerColor(this.primaryPicker, new Colour(PortalColorOverrideSettings.getPrimaryRgb()));
      setPickerColor(this.secondaryPicker, new Colour(PortalColorOverrideSettings.getSecondaryRgb()));
      this.func_230481_d_(this.primaryPicker);
      this.func_230481_d_(this.secondaryPicker);
      this.primaryHexField = new TextFieldWidget(this.field_230712_o_, var3, var2 + 69, 75, 14, new StringTextComponent("Primary Hex Code"));
      this.primaryHexField.func_146203_f(7);
      this.primaryHexField.func_200675_a(PortalColorOverrideScreen::isHexText);
      this.primaryHexField.func_146180_a(PortalColorOverrideSettings.toHex(PortalColorOverrideSettings.getPrimaryRgb()));
      this.primaryHexField.func_212954_a(var1x -> {
         if (!this.syncingHexFields) {
            Colour var2x = parseHexColour(var1x);
            if (var2x != null && this.primaryPicker != null) {
               setPickerColor(this.primaryPicker, var2x);
               this.saveOverrideFromPickers();
            }
         }
      });
      this.func_230480_a_(this.primaryHexField);
      this.secondaryHexField = new TextFieldWidget(this.field_230712_o_, var4, var2 + 69, 75, 14, new StringTextComponent("Secondary Hex Code"));
      this.secondaryHexField.func_146203_f(7);
      this.secondaryHexField.func_200675_a(PortalColorOverrideScreen::isHexText);
      this.secondaryHexField.func_146180_a(PortalColorOverrideSettings.toHex(PortalColorOverrideSettings.getSecondaryRgb()));
      this.secondaryHexField.func_212954_a(var1x -> {
         if (!this.syncingHexFields) {
            Colour var2x = parseHexColour(var1x);
            if (var2x != null && this.secondaryPicker != null) {
               setPickerColor(this.secondaryPicker, var2x);
               this.saveOverrideFromPickers();
            }
         }
      });
      this.func_230480_a_(this.secondaryHexField);
      int var5 = Math.min(this.field_230709_l_ - 58, var2 + 108);
      this.func_230480_a_(new Button(var1 - 155, var5, 150, 20, new StringTextComponent(overlayLabel(PortalColorOverrideSettings.isEnabled())), var1x -> {
         boolean var2x = PortalColorOverrideSettings.toggleEnabled();
         var1x.func_238482_a_(new StringTextComponent(overlayLabel(var2x)));
      }));
      this.func_230480_a_(new Button(var1 + 5, var5, 150, 20, new StringTextComponent("Done"), var1x -> this.field_230706_i_.func_147108_a(this.lastScreen)));
      this.func_230480_a_(
         new Button(
            var1 - 155,
            var5 + 26,
            310,
            20,
            new StringTextComponent("Portal Skins"),
            var1x -> this.field_230706_i_.func_147108_a(new PortalSkinSelectionScreen(this))
         )
      );
   }

   private static String overlayLabel(boolean var0) {
      return "Portal Overlay: " + (var0 ? "On" : "Off");
   }

   public void func_230430_a_(MatrixStack var1, int var2, int var3, float var4) {
      this.func_231165_f_(0);
      func_238472_a_(var1, this.field_230712_o_, this.field_230704_d_, this.field_230708_k_ / 2, 20, 16777215);
      int var5 = this.field_230708_k_ / 2 - 120;
      int var6 = this.field_230708_k_ / 2 + 45;
      int var7 = Math.max(36, this.field_230709_l_ / 2 - 73);
      this.field_230712_o_.func_243246_a(var1, new StringTextComponent("Primary"), (float)var5, (float)var7, 16777215);
      this.field_230712_o_.func_243246_a(var1, new StringTextComponent("Secondary"), (float)var6, (float)var7, 16777215);
      if (this.primaryPicker != null) {
         this.primaryPicker.func_230430_a_(var1, var2, var3, var4);
      }

      if (this.secondaryPicker != null) {
         this.secondaryPicker.func_230430_a_(var1, var2, var3, var4);
      }

      this.syncHexFieldsFromPickers();
      super.func_230430_a_(var1, var2, var3, var4);
   }

   public boolean func_231044_a_(double var1, double var3, int var5) {
      this.clearTextFocus();
      if (this.primaryHexField != null && this.primaryHexField.func_231044_a_(var1, var3, var5)) {
         this.primaryHexField.func_146195_b(true);
         this.func_231035_a_(this.primaryHexField);
         return true;
      } else if (this.secondaryHexField != null && this.secondaryHexField.func_231044_a_(var1, var3, var5)) {
         this.secondaryHexField.func_146195_b(true);
         this.func_231035_a_(this.secondaryHexField);
         return true;
      } else if (this.primaryPicker != null && this.primaryPicker.func_231044_a_(var1, var3, var5)) {
         this.saveOverrideFromPickers();
         this.syncHexFieldsFromPickers();
         return true;
      } else if (this.secondaryPicker != null && this.secondaryPicker.func_231044_a_(var1, var3, var5)) {
         this.saveOverrideFromPickers();
         this.syncHexFieldsFromPickers();
         return true;
      } else {
         return super.func_231044_a_(var1, var3, var5);
      }
   }

   public boolean func_231046_a_(int var1, int var2, int var3) {
      if (this.primaryHexField != null && this.primaryHexField.func_212955_f()) {
         return this.primaryHexField.func_231046_a_(var1, var2, var3);
      } else {
         return this.secondaryHexField != null && this.secondaryHexField.func_212955_f()
            ? this.secondaryHexField.func_231046_a_(var1, var2, var3)
            : super.func_231046_a_(var1, var2, var3);
      }
   }

   public boolean func_231042_a_(char var1, int var2) {
      if (this.primaryHexField != null && this.primaryHexField.func_212955_f()) {
         return this.primaryHexField.func_231042_a_(var1, var2);
      } else {
         return this.secondaryHexField != null && this.secondaryHexField.func_212955_f()
            ? this.secondaryHexField.func_231042_a_(var1, var2)
            : super.func_231042_a_(var1, var2);
      }
   }

   public boolean func_231048_c_(double var1, double var3, int var5) {
      if (this.primaryPicker != null) {
         this.primaryPicker.mouseReleasedAnywhere(var5);
      }

      if (this.secondaryPicker != null) {
         this.secondaryPicker.mouseReleasedAnywhere(var5);
      }

      this.syncHexFieldsFromPickers();
      return super.func_231048_c_(var1, var3, var5);
   }

   public void func_212927_b(double var1, double var3) {
      if (this.primaryPicker != null) {
         this.primaryPicker.func_212927_b(var1, var3);
      }

      if (this.secondaryPicker != null) {
         this.secondaryPicker.func_212927_b(var1, var3);
      }

      this.saveOverrideFromPickers();
      this.syncHexFieldsFromPickers();
   }

   public boolean func_231045_a_(double var1, double var3, int var5, double var6, double var8) {
      this.func_212927_b(var1, var3);
      return super.func_231045_a_(var1, var3, var5, var6, var8);
   }

   public void func_231175_as__() {
      this.field_230706_i_.func_147108_a(this.lastScreen);
   }

   private void clearTextFocus() {
      if (this.primaryHexField != null) {
         this.primaryHexField.func_146195_b(false);
      }

      if (this.secondaryHexField != null) {
         this.secondaryHexField.func_146195_b(false);
      }
   }

   private void saveOverrideFromPickers() {
      if (this.primaryPicker != null && this.secondaryPicker != null) {
         PortalColorOverrideSettings.set(this.primaryPicker.getTint().getRGBValue(), this.secondaryPicker.getTint().getRGBValue());
      }
   }

   private void syncHexFieldsFromPickers() {
      this.syncingHexFields = true;

      try {
         if (this.primaryPicker != null && this.primaryHexField != null && !this.primaryHexField.func_212955_f()) {
            String var1 = PortalColorOverrideSettings.toHex(this.primaryPicker.getTint().getRGBValue());
            if (!var1.equals(this.primaryHexField.func_146179_b())) {
               this.primaryHexField.func_146180_a(var1);
            }
         }

         if (this.secondaryPicker != null && this.secondaryHexField != null && !this.secondaryHexField.func_212955_f()) {
            String var5 = PortalColorOverrideSettings.toHex(this.secondaryPicker.getTint().getRGBValue());
            if (!var5.equals(this.secondaryHexField.func_146179_b())) {
               this.secondaryHexField.func_146180_a(var5);
            }
         }
      } finally {
         this.syncingHexFields = false;
      }
   }

   private static void setPickerColor(ColorPickerWidget var0, Colour var1) {
      if (var0 != null && var1 != null) {
         try {
            Vec3 var2 = var1.getHSV();
            Method var3 = ColorPickerWidget.class.getDeclaredMethod("setHue", float.class);
            Method var4 = ColorPickerWidget.class.getDeclaredMethod("setSaturation", float.class);
            Method var5 = ColorPickerWidget.class.getDeclaredMethod("setValue", float.class);
            Method var6 = ColorPickerWidget.class.getDeclaredMethod("updateSVPickerCursor");
            Method var7 = ColorPickerWidget.class.getDeclaredMethod("updateHuePickerCursor");
            var3.setAccessible(true);
            var4.setAccessible(true);
            var5.setAccessible(true);
            var6.setAccessible(true);
            var7.setAccessible(true);
            var3.invoke(var0, (float)var2.x);
            var4.invoke(var0, (float)var2.y);
            var5.invoke(var0, (float)var2.z);
            var6.invoke(var0);
            var7.invoke(var0);
         } catch (Exception var8) {
         }
      }
   }

   private static boolean isHexText(String var0) {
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

   private static Colour parseHexColour(String var0) {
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
}
