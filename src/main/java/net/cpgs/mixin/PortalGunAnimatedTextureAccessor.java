package net.cpgs.mixin;

import net.portalmod.client.animation.PortalGunAnimatedTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   value = {PortalGunAnimatedTexture.class},
   remap = false
)
public interface PortalGunAnimatedTextureAccessor {
   @Accessor("skinId")
   String cpgs$getSkinId();
}
