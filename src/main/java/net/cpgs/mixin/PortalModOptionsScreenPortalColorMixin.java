package net.cpgs.mixin;

import java.lang.reflect.Method;
import net.cpgs.ui.PortalColorOverrideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.StringTextComponent;
import net.portalmod.client.screens.PortalModOptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalModOptionsScreen.class},
   remap = false
)
public abstract class PortalModOptionsScreenPortalColorMixin extends Screen {
   private PortalModOptionsScreenPortalColorMixin() {
      super(StringTextComponent.field_240750_d_);
   }

   @Inject(
      method = {"init"},
      at = {@At("RETURN")},
      remap = true
   )
   private void cpgs$addPortalColorButton(CallbackInfo var1) {
      short var2 = 200;
      byte var3 = 20;
      byte var4 = 50;
      int var5 = var3 + 5;
      int var6 = this.field_230708_k_ / 2 - var2 - 5;
      int var7 = var4 + var5 * 4;
      this.func_230480_a_(new Button(var6, var7, var2, var3, new StringTextComponent("Portal Colors"), var1x -> {
         this.cpgs$saveOptions();
         Minecraft.func_71410_x().func_147108_a(new PortalColorOverrideScreen(this));
      }));
   }

   @Unique
   private void cpgs$saveOptions() {
      try {
         Method var1 = PortalModOptionsScreen.class.getDeclaredMethod("save");
         var1.setAccessible(true);
         var1.invoke(this);
      } catch (Exception var2) {
      }
   }
}
