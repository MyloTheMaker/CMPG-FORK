package net.cpgs.mixin;

import net.cpgs.more.client.MoreClient;
import net.portalmod.common.sorted.portalgun.PortalGunClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets right clicks on gun stands and placed guns through instead of firing a portal at them. */
@Mixin(value = {PortalGunClient.class}, remap = false)
public abstract class PortalGunClickMixin {
   @Inject(method = {"handleMouseButtons"}, at = {@At("HEAD")}, cancellable = true)
   private void cpgs$useStand(int button, int action, CallbackInfoReturnable<Boolean> info) {
      if (button == 1 && action == 1 && MoreClient.onRightClickWithGun()) {
         info.setReturnValue(true);
      }
   }
}
