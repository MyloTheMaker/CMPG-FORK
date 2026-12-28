package net.cpgs.mixin;

import java.awt.Color;
import java.util.Random;
import net.cpgs.portal.PortalSkinDefinition;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.particle.Particle;
import net.portalmod.common.sorted.portal.PortalColors;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalPhotonParticle;
import net.portalmod.core.math.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   value = {PortalPhotonParticle.class},
   remap = false, priority = 900
)
public abstract class PortalPhotonGradientSpinParticleColorMixin {
   @Shadow
   @Final
   private PortalEntity portal;

   @Redirect(
      require = 0,
      method = {"calculatePos"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/common/sorted/portal/PortalPhotonParticle;setPos(DDD)V",
         remap = true
      )
   )
   private void cpgs$setPosAndSyncGradientSpinParticleColor(PortalPhotonParticle var1, double var2, double var4, double var6) {
      var1.setPos(var2, var4, var6);
      Color var8 = cpgs$animatedParticleColorAtWorldPosition(this.portal, var2, var4, var6);
      if (var8 != null) {
         ((Particle)(Object)this).setColor((float)var8.getRed() / 255.0F, (float)var8.getGreen() / 255.0F, (float)var8.getBlue() / 255.0F);
      }
   }

   @Redirect(
      require = 0,
      method = {"createRadialParticle"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/common/sorted/portal/PortalColors;getColor(Lnet/portalmod/common/sorted/portal/PortalEntity;)Ljava/awt/Color;"
      )
   )
   private static Color cpgs$getRadialParticleColor(
      PortalEntity var0, PortalEntity var1, Random var2, float var3, float var4, float var5, float var6, float var7, float var8, boolean var9, boolean var10
   ) {
      Color var11 = cpgs$animatedParticleColorForRadialParticle(var0, var3, var4, var5, var6);
      return var11 == null ? PortalColors.getColor(var0) : var11;
   }

   @Unique
   private static Color cpgs$animatedParticleColorForRadialParticle(PortalEntity var0, float var1, float var2, float var3, float var4) {
      boolean var5 = var2 > var1;
      double var6 = var5 ? (double)var4 : (double)var3;
      double var8 = var5 ? (double)var2 : (double)var1;
      return cpgs$animatedParticleColorAtLocalPosition(var0, -Math.cos(var6) * var8, -Math.sin(var6) * var8 * 2.0);
   }

   @Unique
   private static Color cpgs$animatedParticleColorAtWorldPosition(PortalEntity var0, double var1, double var3, double var5) {
      if (var0 == null) {
         return null;
      } else {
         Vec3 var7 = new Vec3(var1, var3, var5).sub(var0.position()).transform(var0.getSourceBasis().getChangeOfBasisToCanonicalMatrix());
         return cpgs$animatedParticleColorAtLocalPosition(var0, -var7.x, -var7.y);
      }
   }

   @Unique
   private static Color cpgs$animatedParticleColorAtLocalPosition(PortalEntity var0, double var1, double var3) {
      PortalSkinDefinition var5 = RelaySkinSync.getPortalSkinDefinition(var0);
      if (var5 != null && (var5.isGradientSpin() || var5.isWave())) {
         int[] var6 = var5.colors();
         int var7 = Math.min(var6.length, 8);
         if (var7 <= 1) {
            return null;
         } else {
            long var8 = System.currentTimeMillis();
            double var10 = (double)(var8 % (long)var5.cycleMs) / (double)var5.cycleMs;
            double var12;
            if (var5.isWave()) {
               double var14 = Math.toRadians(var5.waveAngleDegrees);
               double var16 = Math.sin(var14);
               double var18 = Math.cos(var14);
               double var20 = var1 * 16.0 * var16 + var3 * 16.0 * var18;
               var12 = var20 / (Math.max(1.0, var5.waveWidthPixels) * (double)var7) + var10;
            } else {
               double var22 = Math.atan2(var3 * 0.5, var1);
               double var24 = var22 / (Math.PI * 2) + 0.5;
               var12 = var24 + var10;
            }

            double var23 = cpgs$fract(var12) * (double)var7;
            int var25 = (int)Math.floor(var23);
            double var17 = cpgs$smoothStep(cpgs$fract(var23));
            int var19 = cpgs$lerpRgb(var6[var25 % var7], var6[(var25 + 1) % var7], var17);
            return new Color(var19 & 16777215);
         }
      } else {
         return null;
      }
   }

   @Unique
   private static double cpgs$fract(double var0) {
      return var0 - Math.floor(var0);
   }

   @Unique
   private static double cpgs$smoothStep(double var0) {
      double var2 = Math.max(0.0, Math.min(1.0, var0));
      return var2 * var2 * (3.0 - 2.0 * var2);
   }

   @Unique
   private static int cpgs$lerpRgb(int var0, int var1, double var2) {
      int var4 = var0 >> 16 & 0xFF;
      int var5 = var0 >> 8 & 0xFF;
      int var6 = var0 & 0xFF;
      int var7 = var1 >> 16 & 0xFF;
      int var8 = var1 >> 8 & 0xFF;
      int var9 = var1 & 0xFF;
      int var10 = (int)Math.round((double)var4 + (double)(var7 - var4) * var2);
      int var11 = (int)Math.round((double)var5 + (double)(var8 - var5) * var2);
      int var12 = (int)Math.round((double)var6 + (double)(var9 - var6) * var2);
      return var10 << 16 | var11 << 8 | var12;
   }
}
