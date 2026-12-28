package net.cpgs.mixin;

import java.awt.Color;
import net.cpgs.particles.PortalFailParticleColor;
import net.minecraft.world.World;
import net.portalmod.common.sorted.portal.PortalPhotonParticle;
import net.portalmod.core.math.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalPhotonParticle.class},
   remap = false, priority = 900
)
public abstract class PortalPhotonFailParticleColorMixin {
   @Inject(
      method = {"createFailParticles"},
      at = {@At("HEAD")}
   )
   private static void cpgs$beginFailParticleColorLookup(World var0, Vec3 var1, Vec3 var2, Vec3 var3, String var4, CallbackInfo var5) {
      PortalFailParticleColor.beginFailParticles(var1);
   }

   @Inject(
      method = {"createFailParticles"},
      at = {@At("RETURN")}
   )
   private static void cpgs$endFailParticleColorLookup(World var0, Vec3 var1, Vec3 var2, Vec3 var3, String var4, CallbackInfo var5) {
      PortalFailParticleColor.endFailParticles();
   }

   @Redirect(
      require = 0,
      method = {"createFailParticles"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/common/sorted/portal/PortalColors;getColor(Ljava/lang/String;)Ljava/awt/Color;"
      )
   )
   private static Color cpgs$getFailParticleColor(String var0) {
      return PortalFailParticleColor.getFailParticleColor(var0);
   }
}
