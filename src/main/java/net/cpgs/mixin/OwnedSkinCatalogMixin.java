package net.cpgs.mixin;

import java.util.Map;
import net.cpgs.official.OfficialSkinCatalog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"net.portalmod.common.sorted.portalgun.skins.SkinManager"},
   remap = false
)
public abstract class OwnedSkinCatalogMixin {
   @Inject(
      method = {"getSkinCatalog()Ljava/util/Map;"},
      at = {@At("HEAD")},
      remap = false
   )
   private void cpgs$installOwnedSkins(CallbackInfoReturnable<Map<String, Object>> var1) {
      OfficialSkinCatalog.ensureOwnedCatalog(this);
   }
}
