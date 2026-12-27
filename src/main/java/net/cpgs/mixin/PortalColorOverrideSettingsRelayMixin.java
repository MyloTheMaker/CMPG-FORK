package net.cpgs.mixin;

import net.cpgs.config.PortalColorOverrideSettings;
import net.cpgs.relay.RelaySkinSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {PortalColorOverrideSettings.class},
   remap = false
)
public abstract class PortalColorOverrideSettingsRelayMixin {
   @Inject(
      method = {"set"},
      at = {@At("TAIL")}
   )
   private static void cpgs$relayPortalColors(int var0, int var1, CallbackInfo var2) {
      RelaySkinSync.onLocalPortalColorsChanged();
   }

   @Inject(
      method = {"setEnabled"},
      at = {@At("TAIL")}
   )
   private static void cpgs$relayPortalOverlay(boolean var0, CallbackInfoReturnable<Boolean> var1) {
      RelaySkinSync.onLocalPortalColorsChanged();
   }

   @Inject(
      method = {"reset"},
      at = {@At("TAIL")}
   )
   private static void cpgs$relayPortalOverlayReset(CallbackInfo var0) {
      RelaySkinSync.onLocalPortalColorsChanged();
   }
}
