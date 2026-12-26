package net.cpgs.mixin;

import net.cpgs.relay.RelaySkinSync;
import net.minecraft.nbt.CompoundNBT;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {PortalGun.class},
   remap = false
)
public abstract class PortalGunPortalColorMixin {
   @Inject(
      method = {"getLeftColour"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cpgs$getLeftColour(CompoundNBT var0, CallbackInfoReturnable<Colour> var1) {
      Integer var2 = RelaySkinSync.getRenderedPortalGunLeftRgb(var0);
      if (var2 != null) {
         var1.setReturnValue(new Colour(var2).opaque());
      }
   }

   @Inject(
      method = {"getRightColour"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cpgs$getRightColour(CompoundNBT var0, CallbackInfoReturnable<Colour> var1) {
      Integer var2 = RelaySkinSync.getRenderedPortalGunRightRgb(var0);
      if (var2 != null) {
         var1.setReturnValue(new Colour(var2).opaque());
      }
   }
}
