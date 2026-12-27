package net.cpgs.mixin;

import java.util.UUID;
import net.cpgs.relay.RelaySkinSync;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.portalmod.common.sorted.portalgun.skins.SkinManager"},
   remap = false
)
public abstract class SkinManagerRelayMixin {
   @Shadow
   public abstract PortalGunSkin getSkinDefinition(String var1);

   @Inject(
      method = {"getSelectedSkinForPlayer(Ljava/util/UUID;)Ljava/lang/String;"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void cpgs$relayRemoteSkin(UUID var1, CallbackInfoReturnable<String> var2) {
      String var3 = RelaySkinSync.getSkinForPlayer(var1);
      if (var3 != null) {
         var2.setReturnValue(var3);
      }
   }

   @Inject(
      method = {"getTintForPlayerOnSkin(Ljava/util/UUID;Ljava/lang/String;)I"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void cpgs$relayRemoteTint(UUID var1, String var2, CallbackInfoReturnable<Integer> var3) {
      Integer var4 = RelaySkinSync.getTintForPlayer(var1, var2);
      if (var4 != null) {
         var3.setReturnValue(var4);
      }
   }

   @Inject(
      method = {"isSkinTintable(Ljava/lang/String;)Z"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private void cpgs$relayRenderOnlyTintable(String var1, CallbackInfoReturnable<Boolean> var2) {
      if (var1 != null && !var1.trim().isEmpty()) {
         Boolean var3 = RelaySkinSync.getRenderOnlyTintable(var1);
         if (var3 != null) {
            var2.setReturnValue(var3);
         } else {
            try {
               if (this.getSkinDefinition(var1) == null) {
                  var2.setReturnValue(Boolean.FALSE);
               }
            } catch (Throwable var5) {
               var2.setReturnValue(Boolean.FALSE);
            }
         }
      } else {
         var2.setReturnValue(Boolean.FALSE);
      }
   }
}
