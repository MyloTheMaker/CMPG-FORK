package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.UUID;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.portalmod.client.animation.PortalGunAnimatedTexture;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.PortalGunModel;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(
   value = {PortalGunISTER.class},
   remap = false
)
public abstract class PortalGunISTERMixin {
   @ModifyVariable(
      method = {"renderGun"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 2
   )
   private static Colour cpgs$animateTint(Colour var0, MatrixStack var1, UUID var2, PortalGunModel var3, IRenderTypeBuffer var4, PortalGunAnimatedTexture var5) {
      if (var5 != null && var0 != null) {
         String var6 = ((PortalGunAnimatedTextureAccessor)var5).cpgs$getSkinId();
         return !ClientSkinManager.getInstance().isSkinTintable(var6)
            ? var0
            : RelaySkinSync.getAnimatedTintForRenderingOwner(PortalGunISTER.renderingPortalGunOwner, var6, var0);
      } else {
         return var0;
      }
   }
}
