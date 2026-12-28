package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.ItemStack;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalGunISTER.class},
   remap = false, priority = 900
)
public abstract class PortalGunISTERPortalOverlayMixin {
   @Inject(
      method = {"func_239207_a_"},
      at = {@At("HEAD")}
   )
   private void cpgs$beginPortalGunRender(ItemStack var1, TransformType var2, MatrixStack var3, IRenderTypeBuffer var4, int var5, int var6, CallbackInfo var7) {
      RelaySkinSync.beginPortalGunItemRender(var1);
   }

   @Inject(
      method = {"func_239207_a_"},
      at = {@At("RETURN")}
   )
   private void cpgs$endPortalGunRender(ItemStack var1, TransformType var2, MatrixStack var3, IRenderTypeBuffer var4, int var5, int var6, CallbackInfo var7) {
      RelaySkinSync.endPortalGunItemRender();
   }

   @Redirect(
      require = 0,
      method = {"func_239207_a_"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/core/util/Colour;darken(F)V"
      )
   )
   private void cpgs$keepOverlayColorDirect(Colour var1, float var2) {
      if (!RelaySkinSync.hasRenderedPortalGunOverlay()) {
         var1.darken(var2);
      }
   }
}
