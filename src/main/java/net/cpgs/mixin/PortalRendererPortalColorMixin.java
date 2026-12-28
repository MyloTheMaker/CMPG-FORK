package net.cpgs.mixin;

import net.cpgs.portal.PortalSkinDefinition;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.util.math.vector.Matrix4f;
import net.portalmod.client.render.Shader;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalRenderer;
import net.portalmod.core.init.ShaderInit;
import net.portalmod.core.util.RenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalRenderer.class},
   remap = false, priority = 900
)
public abstract class PortalRendererPortalColorMixin {
   @Unique
   private static final int cpgs$MAX_GRADIENT_COLORS = 8;

   @Inject(
      method = {"renderBorder"},
      at = {@At("HEAD")}
   )
   private void cpgs$setPortalFrameTint(PortalEntity var1, Matrix4f var2, Matrix4f var3, Matrix4f var4, CallbackInfo var5) {
      cpgs$setTintUniforms((Shader)ShaderInit.PORTAL_FRAME.get(), var1);
   }

   @Redirect(
      require = 0,
      method = {"renderBorder"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/core/util/RenderUtil;bindTexture(Lnet/portalmod/client/render/Shader;Ljava/lang/String;Ljava/lang/String;I)V"
      )
   )
   private void cpgs$bindNeutralPortalFrameTexture(
      Shader var1, String var2, String var3, int var4, PortalEntity var5, Matrix4f var6, Matrix4f var7, Matrix4f var8
   ) {
      RenderUtil.bindTexture(var1, var2, cpgs$neutralPortalFramePath(var5, var3), var4);
   }

   @Redirect(
      require = 0,
      method = {"renderHighlights"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/portalmod/common/sorted/portal/PortalEntity;getColor()Ljava/lang/String;"
      )
   )
   private String cpgs$getNeutralPortalHighlightColor(PortalEntity var1, ActiveRenderInfo var2, Matrix4f var3) {
      cpgs$setTintUniforms((Shader)ShaderInit.PORTAL_HIGHLIGHT.get(), var1);
      return RelaySkinSync.hasPortalOverlay(var1) ? "white" : var1.getColor();
   }

   @Unique
   private static String cpgs$neutralPortalFramePath(PortalEntity var0, String var1) {
      if (var0 != null && var1 != null && RelaySkinSync.hasPortalOverlay(var0)) {
         String var2 = var0.getColor();
         String var3 = "textures/portal/open_" + var2;
         if (var1.startsWith(var3)) {
            return "textures/portal/open_white" + var1.substring(var3.length());
         } else {
            String var4 = "textures/portal/closed_" + var2;
            return var1.startsWith(var4) ? "textures/portal/closed_white" + var1.substring(var4.length()) : var1;
         }
      } else {
         return var1;
      }
   }

   @Unique
   private static void cpgs$setTintUniforms(Shader var0, PortalEntity var1) {
      if (var0 != null) {
         PortalSkinDefinition var2 = RelaySkinSync.getPortalSkinDefinition(var1);
         if (var2 != null && (var2.isGradientSpin() || var2.isWave())) {
            int[] var3 = var2.colors();
            if (var3.length >= 2) {
               cpgs$setGradientUniforms(var0, var2, var3);
               return;
            }
         }

         if (RelaySkinSync.hasPortalOverlay(var1)) {
            int var7 = RelaySkinSync.getPortalRgb(var1, 16777215);
            float var4 = (float)(var7 >> 16 & 0xFF) / 255.0F;
            float var5 = (float)(var7 >> 8 & 0xFF) / 255.0F;
            float var6 = (float)(var7 & 0xFF) / 255.0F;
            var0.bind()
               .setInt("gradientSpinOverride", 0)
               .setInt("tintOverride", 1)
               .setFloat("waveAngle", 0.0F)
               .setFloat("waveWidth", 8.0F)
               .setFloat("tintColor", var4, var5, var6);
         } else {
            var0.bind()
               .setInt("gradientSpinOverride", 0)
               .setInt("tintOverride", 0)
               .setFloat("waveAngle", 0.0F)
               .setFloat("waveWidth", 8.0F)
               .setFloat("tintColor", 1.0F, 1.0F, 1.0F);
         }
      }
   }

   @Unique
   private static void cpgs$setGradientUniforms(Shader var0, PortalSkinDefinition var1, int[] var2) {
      int var3 = Math.min(var2.length, 8);
      long var4 = System.currentTimeMillis();
      float var6 = (float)((double)(var4 % (long)var1.cycleMs) / (double)var1.cycleMs);
      Shader var7 = var0.bind()
         .setInt("tintOverride", 1)
         .setInt("gradientSpinOverride", var1.isWave() ? 2 : 1)
         .setInt("gradientColorCount", var3)
         .setFloat("gradientTime", var6)
         .setFloat("gradientRepeats", 1.0F)
         .setFloat("waveAngle", (float)var1.waveAngleDegrees)
         .setFloat("waveWidth", (float)var1.waveWidthPixels)
         .setFloat("tintColor", 1.0F, 1.0F, 1.0F);

      for (int var8 = 0; var8 < 8; var8++) {
         int var9 = var2[var8 % var2.length] & 16777215;
         cpgs$setGradientColor(var7, var8, var9);
      }
   }

   @Unique
   private static void cpgs$setGradientColor(Shader var0, int var1, int var2) {
      float var3 = (float)(var2 >> 16 & 0xFF) / 255.0F;
      float var4 = (float)(var2 >> 8 & 0xFF) / 255.0F;
      float var5 = (float)(var2 & 0xFF) / 255.0F;
      var0.setFloat("gradientColor" + var1, var3, var4, var5);
   }
}
