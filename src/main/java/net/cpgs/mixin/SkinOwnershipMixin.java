package net.cpgs.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.cpgs.CustomizablePortalGunSkins;
import net.cpgs.official.OfficialSkinCatalog;
import net.portalmod.common.sorted.portalgun.skins.PortalGunPlayer;
import net.portalmod.common.sorted.portalgun.skins.SkinManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {SkinManager.class},
   remap = false
)
public abstract class SkinOwnershipMixin {
   @Inject(
      method = {"playerHasSkin"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void cpgsowned$playerHasSkin(UUID var1, String var2, CallbackInfoReturnable<Boolean> var3) {
      var3.setReturnValue(OfficialSkinCatalog.selectableIds(this, var1).contains(var2));
   }

   @Inject(
      method = {"getPlayerSkins"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void cpgsowned$getPlayerSkins(UUID var1, CallbackInfoReturnable<Set<String>> var2) {
      var2.setReturnValue(OfficialSkinCatalog.selectableIds(this, var1));
   }

   @Inject(
      method = {"fetchPlayer"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void cpgsowned$fetchPlayer(UUID var1, CallbackInfo var2) {
      try {
         if (var1 != null) {
            OfficialSkinCatalog.fetchOwnedSkins(var1.toString());
            Field var3 = SkinManager.class.getDeclaredField("players");
            var3.setAccessible(true);
            Map var4 = (Map)var3.get(this);
            var4.put(var1, new PortalGunPlayer(new ArrayList<>(OfficialSkinCatalog.selectableIds(this, var1))));
         }
      } catch (Exception var51) {
         CustomizablePortalGunSkins.LOGGER.error("Error reading owned skins", var51);
      }

      var2.cancel();
   }

   @Inject(
      method = {"fetchNewSkins"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 1
   )
   private void cpgsowned$fetchNewSkins(CallbackInfo var1) {
      var1.cancel();
   }
}
