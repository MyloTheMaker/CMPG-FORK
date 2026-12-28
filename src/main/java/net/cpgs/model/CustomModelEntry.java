package net.cpgs.model;

import java.io.File;
import java.io.IOException;
import net.minecraft.util.ResourceLocation;

final class CustomModelEntry {
   final String skinId;
   final File rootFolder;
   final File modelFile;
   final File animationsFile;
   final String texturePath;
   final float translateX;
   final float translateY;
   final float translateZ;
   final float scaleX;
   final float scaleY;
   final float scaleZ;
   final float rotateX;
   final float rotateY;
   final float rotateZ;
   final float firstPersonScale;
   /** What was found the last time, so that the disk is only asked now and then. */
   CustomPortalGunModel model;
   ResourceLocation texture;
   long nextModelLook;
   long nextTextureLook;

   CustomModelEntry(
      String var1,
      File var2,
      File var3,
      File animationsFile,
      String var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      float var13,
      float firstPersonScale
   ) {
      this.skinId = var1;
      this.rootFolder = var2;
      this.modelFile = var3;
      this.animationsFile = animationsFile;
      this.texturePath = var4;
      this.translateX = var5;
      this.translateY = var6;
      this.translateZ = var7;
      this.scaleX = var8;
      this.scaleY = var9;
      this.scaleZ = var10;
      this.rotateX = var11;
      this.rotateY = var12;
      this.rotateZ = var13;
      this.firstPersonScale = firstPersonScale;
   }

   File resolveTextureFile(String var1) throws IOException {
      String var2 = this.texturePath;
      if (isBlank(var2)) {
         var2 = var1;
      }

      if (isBlank(var2)) {
         var2 = "textures/" + this.skinId + ".png";
      }

      return CustomModelManager.resolveFile(this.rootFolder, var2);
   }

   private static boolean isBlank(String var0) {
      return var0 == null || var0.trim().isEmpty();
   }
}
