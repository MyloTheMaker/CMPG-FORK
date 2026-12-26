package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.DyeColor;
import net.minecraft.util.math.vector.Matrix4f;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portalgun.PortalGunCrosshairRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {PortalGunCrosshairRenderer.class},
   remap = false
)
public abstract class PortalGunCrosshairPortalColorMixin {
   @Unique
   private static int cpgs$crosshairRgb = -1;

   @Inject(
      method = {"renderCrosshairPart"},
      at = {@At("HEAD")}
   )
   private static void cpgs$beginCrosshairPart(MatrixStack var0, PortalEnd var1, DyeColor var2, boolean var3, CallbackInfo var4) {
      cpgs$beginCrosshairTint(var1);
   }

   @Inject(
      method = {"renderCrosshairPart"},
      at = {@At("RETURN")}
   )
   private static void cpgs$endCrosshairPart(MatrixStack var0, PortalEnd var1, DyeColor var2, boolean var3, CallbackInfo var4) {
      cpgs$crosshairRgb = -1;
   }

   @Inject(
      method = {"renderCrosshairDot"},
      at = {@At("HEAD")}
   )
   private static void cpgs$beginCrosshairDot(MatrixStack var0, PortalEnd var1, DyeColor var2, CallbackInfo var3) {
      cpgs$beginCrosshairTint(var1);
   }

   @Inject(
      method = {"renderCrosshairDot"},
      at = {@At("RETURN")}
   )
   private static void cpgs$endCrosshairDot(MatrixStack var0, PortalEnd var1, DyeColor var2, CallbackInfo var3) {
      cpgs$crosshairRgb = -1;
   }

   @ModifyArg(
      method = {"renderCrosshairPart", "renderCrosshairDot"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/util/ResourceLocation;<init>(Ljava/lang/String;Ljava/lang/String;)V"
      ),
      index = 1
   )
   private static String cpgs$useWhiteCrosshairMask(String var0) {
      if (cpgs$crosshairRgb < 0) {
         return var0;
      } else if (var0.contains("portalgun_crosshair_dots_")) {
         return "textures/gui/crosshair/portalgun_crosshair_dots_white.png";
      } else {
         return var0.contains("portalgun_crosshair_") ? "textures/gui/crosshair/portalgun_crosshair_white.png" : var0;
      }
   }

   @Inject(
      method = {"innerBlit(Lnet/minecraft/util/math/vector/Matrix4f;IIIIIFFFF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void cpgs$tintCrosshairBlit(
      Matrix4f var0, int var1, int var2, int var3, int var4, int var5, float var6, float var7, float var8, float var9, CallbackInfo var10
   ) {
      int var11 = cpgs$crosshairRgb;
      if (var11 >= 0) {
         float var12 = (float)(var11 >> 16 & 0xFF) / 255.0F;
         float var13 = (float)(var11 >> 8 & 0xFF) / 255.0F;
         float var14 = (float)(var11 & 0xFF) / 255.0F;
         BufferBuilder var15 = Tessellator.func_178181_a().func_178180_c();
         var15.func_181668_a(7, DefaultVertexFormats.field_227851_o_);
         cpgs$vertex(var15, var0, var1, var4, var5, var12, var13, var14, var6, var9);
         cpgs$vertex(var15, var0, var2, var4, var5, var12, var13, var14, var7, var9);
         cpgs$vertex(var15, var0, var2, var3, var5, var12, var13, var14, var7, var8);
         cpgs$vertex(var15, var0, var1, var3, var5, var12, var13, var14, var6, var8);
         var15.func_178977_d();
         RenderSystem.enableAlphaTest();
         WorldVertexBufferUploader.func_181679_a(var15);
         var10.cancel();
      }
   }

   @Unique
   private static void cpgs$beginCrosshairTint(PortalEnd var0) {
      Integer var1 = RelaySkinSync.getLocalPortalRgb(var0);
      if (var1 != null) {
         cpgs$crosshairRgb = var1 & 16777215;
      } else {
         cpgs$crosshairRgb = -1;
      }
   }

   @Unique
   private static void cpgs$vertex(BufferBuilder var0, Matrix4f var1, int var2, int var3, int var4, float var5, float var6, float var7, float var8, float var9) {
      IVertexBuilder var10 = var0.func_227888_a_(var1, (float)var2, (float)var3, (float)var4);
      var10.func_227885_a_(var5, var6, var7, 1.0F).func_225583_a_(var8, var9).func_181675_d();
   }
}
