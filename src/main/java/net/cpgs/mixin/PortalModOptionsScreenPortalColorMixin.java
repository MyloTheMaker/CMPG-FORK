package net.cpgs.mixin;

import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.cpgs.more.MoreSettings;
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
      super(StringTextComponent.EMPTY);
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
      int var6 = this.width / 2 - var2 - 5;
      int var7 = var4 + var5 * 4;
      this.addButton(new Button(var6, var7, var2, var3, new StringTextComponent("Portal Colors"), var1x -> {
         this.cpgs$saveOptions();
         Minecraft.getInstance().setScreen(new PortalColorOverrideScreen(this));
      }));
      this.addButton(new Button(this.width / 2 - 200, var7 + var5, 400, var3, cpgs$modeText(), button -> {
         MoreSettings.save(!MoreSettings.isSaved());
         button.setMessage(cpgs$modeText());
      }, (button, matrices, mouseX, mouseY) -> this.renderTooltip(matrices, Minecraft.getInstance().font.split(new TranslationTextComponent("options.customizableportalgunskins.mode.about"), 260), mouseX, mouseY)));
   }

   @Unique
   private static ITextComponent cpgs$modeText() {
      String key = "options.customizableportalgunskins.mode." + (MoreSettings.isSaved() ? "more" : "client");
      return MoreSettings.isSaved() == MoreSettings.ADDS_MORE
         ? new TranslationTextComponent(key)
         : new TranslationTextComponent(key).append(new TranslationTextComponent("options.customizableportalgunskins.mode.restart"));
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
