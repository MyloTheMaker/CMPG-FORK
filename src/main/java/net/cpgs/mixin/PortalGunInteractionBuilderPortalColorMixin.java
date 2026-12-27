package net.cpgs.mixin;

import net.cpgs.anim.GunStateTracker;
import net.cpgs.particles.PortalFailParticleColor;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.util.math.BlockRayTraceResult;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portalgun.CPortalGunInteractionPacket;
import net.portalmod.common.sorted.portalgun.PortalGunInteraction;
import net.portalmod.common.sorted.portalgun.CPortalGunInteractionPacket.Builder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {Builder.class},
   remap = false
)
public abstract class PortalGunInteractionBuilderPortalColorMixin {
   @Shadow
   @Final
   private PortalGunInteraction type;
   @Shadow
   private PortalEnd end;
   @Shadow
   private BlockRayTraceResult blockHit;

   @Inject(
      method = {"build"},
      at = {@At("HEAD")}
   )
   private void cpgs$recordPortalShotForFailParticles(CallbackInfoReturnable<CPortalGunInteractionPacket> var1) {
      if (this.type == PortalGunInteraction.THROW_ENTITY) {
         GunStateTracker.onLocalThrow();
      }

      if (this.type == PortalGunInteraction.SHOOT_PORTAL) {
         PortalFailParticleColor.recordShot(this.end, this.blockHit);
         RelaySkinSync.onLocalPortalShot(this.end, this.blockHit);
      }
   }
}
