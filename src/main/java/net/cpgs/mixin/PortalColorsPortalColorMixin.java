package net.cpgs.mixin;

import java.awt.Color;
import net.cpgs.relay.RelaySkinSync;
import net.portalmod.common.sorted.portal.PortalColors;
import net.portalmod.common.sorted.portal.PortalEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {PortalColors.class},
   remap = false
)
public abstract class PortalColorsPortalColorMixin {
   @Inject(
      method = {"getColor(Lnet/portalmod/common/sorted/portal/PortalEntity;)Ljava/awt/Color;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cpgs$getPortalColor(PortalEntity var0, CallbackInfoReturnable<Color> var1) {
      Color var2 = RelaySkinSync.getPortalColor(var0);
      if (var2 != null) {
         var1.setReturnValue(var2);
      }
   }
}
