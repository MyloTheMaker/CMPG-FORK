package net.cpgs.mixin;

import net.cpgs.override.SiteSkins;
import net.cpgs.relay.RelaySkinSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net.portalmod.common.sorted.portalgun.skins.ClientSkinManager"},
   remap = false
)
public abstract class ClientSkinManagerRelayMixin {
   /** The refresh button of the skin selector. */
   @Inject(
      method = {"onSkinCatalogRefresh()V"},
      at = {@At("TAIL")},
      remap = false
   )
   private void cpgs$refreshFromSite(CallbackInfo info) {
      SiteSkins.refresh();
   }

   @Inject(
      method = {"onClientLogin()V"},
      at = {@At("TAIL")},
      remap = false
   )
   private void cpgs$relayLogin(CallbackInfo var1) {
      RelaySkinSync.onClientLogin();
   }

   @Inject(
      method = {"onSkinSelected(Ljava/lang/String;I)V"},
      at = {@At("TAIL")},
      remap = false
   )
   private void cpgs$relaySelectedSkin(String var1, int var2, CallbackInfo var3) {
      RelaySkinSync.onLocalSkinSelected(var1, var2);
   }
}
