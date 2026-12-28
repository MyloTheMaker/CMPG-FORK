package net.cpgs.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class ThirdPersonModelFit {
   private static final float TARGET_MAX_RENDER_SIZE = 1.0F;
   private static final float TARGET_CENTER_X = -0.0821F;
   private static final float TARGET_CENTER_Y = 1.3266F;
   private static final float TARGET_CENTER_Z = -0.03125F;
   private static final float TRANSLATE_EPSILON = 0.001F;
   private static final Map<CustomPortalGunModel, ThirdPersonModelFit.Fit> CACHE = Collections.synchronizedMap(new IdentityHashMap<>());

   private ThirdPersonModelFit() {
   }

   static void apply(CustomPortalGunModel var0, MatrixStack var1, boolean var2, boolean var3) {
      if (var0 != null && var1 != null && !var2 && !var3) {
         ThirdPersonModelFit.Fit var4 = getFit(var0);
         float var5 = -0.0821F - var4.centerX;
         float var6 = 1.3266F - var4.centerY;
         float var7 = -0.03125F - var4.centerZ;
         boolean var8 = Math.abs(var5) > 0.001F || Math.abs(var6) > 0.001F || Math.abs(var7) > 0.001F;
         boolean var9 = var4.scale < 0.999F;
         if (var8 || var9) {
            if (var8) {
               var1.translate((double)var5, (double)var6, (double)var7);
            }

            if (var9) {
               var1.translate((double)var4.centerX, (double)var4.centerY, (double)var4.centerZ);
               var1.scale(var4.scale, var4.scale, var4.scale);
               var1.translate((double)(-var4.centerX), (double)(-var4.centerY), (double)(-var4.centerZ));
            }
         }
      }
   }

   static float[] getHalfSize(CustomPortalGunModel model) {
      Fit fit = getFit(model);
      return new float[]{fit.halfWidth, fit.halfHeight, fit.halfLength};
   }

   /** Where {@link #apply} puts a point, which is given as if the model was built around 8, 8, 8. */
   static double[] place(CustomPortalGunModel model, float[] point) {
      Fit fit = getFit(model);
      float[] vertex = CustomPortalGunModel.toRenderVertex(new float[]{model.getCenter() + (model.isSameAsBlockbench() ? 8.0F - point[0] : point[0] - 8.0F), point[1], point[2]}, true, model.getYAnchor(), 8.0F, 4.0F);
      double x = -0.0821 + (double)((vertex[0] - fit.centerX) * fit.scale);
      double y = 1.3266 + (double)((vertex[1] - fit.centerY) * fit.scale);
      double z = -0.03125 + (double)((vertex[2] - fit.centerZ) * fit.scale);
      // PortalMod draws its guns upside down.
      return new double[]{-x, 1.5 - y, z};
   }

   private static ThirdPersonModelFit.Fit getFit(CustomPortalGunModel var0) {
      ThirdPersonModelFit.Fit var1 = CACHE.get(var0);
      if (var1 != null) {
         return var1;
      } else {
         ThirdPersonModelFit.Fit var2 = calculateFit(var0);
         CACHE.put(var0, var2);
         return var2;
      }
   }

   private static ThirdPersonModelFit.Fit calculateFit(CustomPortalGunModel var0) {
      try {
         if (!getBoolean(var0, "blockbenchModel")) {
            return ThirdPersonModelFit.Fit.IDENTITY;
         } else {
            List var1 = (List)getField(var0, "elements");
            if (var1 != null && !var1.isEmpty()) {
               Class<CustomPortalGunModel> var2 = CustomPortalGunModel.class;
               Class var3 = Class.forName("net.cpgs.model.CustomPortalGunModel$Element");
               Method var4 = var2.getDeclaredMethod("rotateElementVertex", float[].class, var3);
               Method var5 = var2.getDeclaredMethod("applyGroupTransforms", float[].class, List.class);
               Method var6 = var2.getDeclaredMethod("toRenderVertex", float[].class, boolean.class, float.class, float.class, float.class);
               var4.setAccessible(true);
               var5.setAccessible(true);
               var6.setAccessible(true);
               float var7 = getFloat(var0, "blockbenchYAnchor");
               float var8 = Float.POSITIVE_INFINITY;
               float var9 = Float.POSITIVE_INFINITY;
               float var10 = Float.POSITIVE_INFINITY;
               float var11 = Float.NEGATIVE_INFINITY;
               float var12 = Float.NEGATIVE_INFINITY;
               float var13 = Float.NEGATIVE_INFINITY;

               for (Object var15 : var1) {
                  float[] var16 = (float[])getField(var15, "from");
                  float[] var17 = (float[])getField(var15, "to");
                  List var18 = (List)getField(var15, "groupTransforms");
                  if (var16 != null && var17 != null) {
                     for (int var19 = 0; var19 < 2; var19++) {
                        for (int var20 = 0; var20 < 2; var20++) {
                           for (int var21 = 0; var21 < 2; var21++) {
                              float[] var22 = new float[]{var19 == 0 ? var16[0] : var17[0], var20 == 0 ? var16[1] : var17[1], var21 == 0 ? var16[2] : var17[2]};
                              var22 = (float[])var4.invoke(null, var22, var15);
                              var22 = (float[])var5.invoke(null, var22, var18);
                              float[] var23 = (float[])var6.invoke(null, var22, Boolean.TRUE, var7, 8.0F, 4.0F);
                              var8 = Math.min(var8, var23[0]);
                              var9 = Math.min(var9, var23[1]);
                              var10 = Math.min(var10, var23[2]);
                              var11 = Math.max(var11, var23[0]);
                              var12 = Math.max(var12, var23[1]);
                              var13 = Math.max(var13, var23[2]);
                           }
                        }
                     }
                  }
               }

               if (var8 != Float.POSITIVE_INFINITY && var9 != Float.POSITIVE_INFINITY && var10 != Float.POSITIVE_INFINITY) {
                  float var25 = Math.max(var11 - var8, Math.max(var12 - var9, var13 - var10));
                  if (var25 <= 0.0F) {
                     return ThirdPersonModelFit.Fit.IDENTITY;
                  } else {
                     float var26 = var25 > 1.0F ? 1.0F / var25 : 1.0F;
                     ThirdPersonModelFit.Fit fit = new ThirdPersonModelFit.Fit(var26, (var8 + var11) * 0.5F, (var9 + var12) * 0.5F, (var10 + var13) * 0.5F);
                     fit.halfWidth = (var11 - var8) * 0.5F * var26;
                     fit.halfHeight = (var12 - var9) * 0.5F * var26;
                     fit.halfLength = (var13 - var10) * 0.5F * var26;
                     return fit;
                  }
               } else {
                  return ThirdPersonModelFit.Fit.IDENTITY;
               }
            } else {
               return ThirdPersonModelFit.Fit.IDENTITY;
            }
         }
      } catch (Throwable var241) {
         return ThirdPersonModelFit.Fit.IDENTITY;
      }
   }

   private static Object getField(Object var0, String var1) throws Exception {
      Field var2 = var0.getClass().getDeclaredField(var1);
      var2.setAccessible(true);
      return var2.get(var0);
   }

   private static boolean getBoolean(Object var0, String var1) throws Exception {
      Field var2 = var0.getClass().getDeclaredField(var1);
      var2.setAccessible(true);
      return var2.getBoolean(var0);
   }

   private static float getFloat(Object var0, String var1) throws Exception {
      Field var2 = var0.getClass().getDeclaredField(var1);
      var2.setAccessible(true);
      return var2.getFloat(var0);
   }

   static final class Fit {
      static final ThirdPersonModelFit.Fit IDENTITY = new ThirdPersonModelFit.Fit(1.0F, -0.0821F, 1.3266F, -0.03125F);
      final float scale;
      /** Of the drawn gun, in blocks. About that of PortalMod's own gun if it is not known. */
      float halfWidth = 0.2F;
      float halfHeight = 0.2F;
      float halfLength = 0.4F;
      final float centerX;
      final float centerY;
      final float centerZ;

      Fit(float var1, float var2, float var3, float var4) {
         this.scale = var1;
         this.centerX = var2;
         this.centerY = var3;
         this.centerZ = var4;
      }
   }
}
