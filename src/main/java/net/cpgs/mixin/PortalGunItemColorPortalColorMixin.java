package net.cpgs.mixin;

import net.cpgs.relay.RelaySkinSync;
import net.minecraft.item.ItemStack;
import net.portalmod.common.sorted.portalgun.PortalGunItemColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {PortalGunItemColor.class},
   remap = false
)
public abstract class PortalGunItemColorPortalColorMixin {
   @Inject(
      method = {"getColor"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cpgs$getOverlayColor(ItemStack var1, int var2, CallbackInfoReturnable<Integer> var3) {
      Integer var4 = RelaySkinSync.getPortalGunItemLayerRgb(var1, var2);
      if (var4 != null) {
         var3.setReturnValue(var4);
      }
   }
}
