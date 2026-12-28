package net.cpgs.mixin;

import net.cpgs.light.GunLights;
import net.minecraft.block.BlockState;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockDisplayReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particles, chests and signs ask here how bright it is. Chunks ask here too, but not with the world itself, and they are
 * left alone. Not required, in case another mod replaces it.
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererLightMixin {
   @Inject(
      method = "getLightColor(Lnet/minecraft/world/IBlockDisplayReader;Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/BlockPos;)I",
      at = @At("RETURN"),
      cancellable = true,
      require = 0
   )
   private static void cpgs$addGunLights(IBlockDisplayReader world, BlockState state, BlockPos pos, CallbackInfoReturnable<Integer> info) {
      if (!GunLights.isEmpty() && world instanceof ClientWorld && !state.isSolidRender(world, pos)) {
         int light = info.getReturnValue();
         int brighter = GunLights.brighten(pos, light);
         if (brighter != light) {
            info.setReturnValue(brighter);
         }
      }
   }
}
