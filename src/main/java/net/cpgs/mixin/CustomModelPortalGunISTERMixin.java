package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.UUID;
import net.cpgs.model.CustomModelManager;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.portalmod.client.animation.PortalGunAnimatedTexture;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.PortalGunModel;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalGunISTER.class},
   remap = false
)
public abstract class CustomModelPortalGunISTERMixin {
   @Inject(
      method = {"renderGun"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cpgs$renderCustomModel(
      MatrixStack var0,
      UUID var1,
      PortalGunModel var2,
      IRenderTypeBuffer var3,
      PortalGunAnimatedTexture var4,
      Colour var5,
      Colour var6,
      Colour var7,
      boolean var8,
      boolean var9,
      int var10,
      int var11,
      CallbackInfo var12
   ) {
      if (var4 != null) {
         String var13 = ((PortalGunAnimatedTextureAccessor)var4).cpgs$getSkinId();
         boolean var14 = var1 == null && !var9;
         if (CustomModelManager.render(var13, var1, var0, var3, var6, var5, var8, var9, var14, var10, var11)) {
            var12.cancel();
         }
      }
   }
}
