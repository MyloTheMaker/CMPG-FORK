package net.cpgs.mixin;

import net.cpgs.light.GunLights;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same for players, mobs, dropped items and the player's own hand. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererLightMixin {
   @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true, require = 0)
   private void cpgs$addGunLights(Entity entity, float partialTick, CallbackInfoReturnable<Integer> info) {
      if (!GunLights.isEmpty()) {
         int light = info.getReturnValue();
         int brighter = GunLights.brighten(entity.getX(), entity.getY() + (double)entity.getBbHeight() * 0.6, entity.getZ(), light);
         if (brighter != light) {
            info.setReturnValue(brighter);
         }
      }
   }
}
