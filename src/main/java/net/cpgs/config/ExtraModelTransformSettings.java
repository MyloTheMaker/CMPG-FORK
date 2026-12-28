package net.cpgs.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.matrix.MatrixStack;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.util.math.vector.Vector3f;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

public final class ExtraModelTransformSettings {
   public static final float MIN_TRANSLATION = -0.3F;
   public static final float MAX_TRANSLATION = 0.3F;
   public static final float MIN_ROTATION = -10.0F;
   public static final float MAX_ROTATION = 10.0F;
   private static final Map<String, ExtraModelTransformSettings.Values> VALUES = new HashMap<>();
   private static long loadedStamp = Long.MIN_VALUE;
   private static String loadedPath = "";
   /** Asking the disk is slow, and this is needed for every gun in every frame. */
   private static long nextLook;

   private ExtraModelTransformSettings() {
   }

   public static synchronized float getThirdPersonTranslation(String var0, int var1) {
      loadIfNeeded();
      ExtraModelTransformSettings.Values var2 = VALUES.get(normalizeSkinId(var0));
      return var2 == null ? 0.0F : var2.third(var1);
   }

   public static synchronized void setThirdPersonTranslation(String var0, int var1, float var2) {
      String var3 = normalizeSkinId(var0);
      if (var3.length() != 0) {
         loadIfNeeded();
         ExtraModelTransformSettings.Values var4 = copy(VALUES.get(var3));
         var4.setThird(var1, clampTranslation(var2));
         putOrRemove(var3, var4);
         save();
      }
   }

   public static synchronized float getFirstPersonRotation(String var0, int var1) {
      loadIfNeeded();
      ExtraModelTransformSettings.Values var2 = VALUES.get(normalizeSkinId(var0));
      return var2 == null ? 0.0F : var2.rotation(var1);
   }

   public static synchronized void setFirstPersonRotation(String var0, int var1, float var2) {
      String var3 = normalizeSkinId(var0);
      if (var3.length() != 0) {
         loadIfNeeded();
         ExtraModelTransformSettings.Values var4 = copy(VALUES.get(var3));
         var4.setRotation(var1, clampRotation(var2));
         putOrRemove(var3, var4);
         save();
      }
   }

   public static synchronized void reset(String var0) {
      String var1 = normalizeSkinId(var0);
      if (var1.length() != 0) {
         loadIfNeeded();
         VALUES.remove(var1);
         save();
      }
   }

   public static void apply(String var0, MatrixStack var1, boolean var2, boolean var3) {
      if (var1 != null) {
         if (var2) {
            float var4 = getFirstPersonRotation(var0, 0);
            float var5 = getFirstPersonRotation(var0, 1);
            float var6 = getFirstPersonRotation(var0, 2);
            if (var4 != 0.0F) {
               var1.mulPose(Vector3f.XP.rotationDegrees(var4));
            }

            if (var5 != 0.0F) {
               var1.mulPose(Vector3f.YP.rotationDegrees(var5));
            }

            if (var6 != 0.0F) {
               var1.mulPose(Vector3f.ZP.rotationDegrees(var6));
            }
         } else if (!var3 && !isGuiItemRender()) {
            float var7 = getThirdPersonTranslation(var0, 0);
            float var8 = getThirdPersonTranslation(var0, 1);
            float var9 = getThirdPersonTranslation(var0, 2);
            if (var7 != 0.0F || var8 != 0.0F || var9 != 0.0F) {
               var1.translate((double)var7, (double)var8, (double)var9);
            }
         }
      }
   }

   public static float clampTranslation(float var0) {
      if (var0 < -0.3F) {
         return -0.3F;
      } else {
         return var0 > 0.3F ? 0.3F : var0;
      }
   }

   public static float clampRotation(float var0) {
      if (var0 < -10.0F) {
         return -10.0F;
      } else {
         return var0 > 10.0F ? 10.0F : var0;
      }
   }

   private static boolean isGuiItemRender() {
      StackTraceElement[] var0 = Thread.currentThread().getStackTrace();

      for (int var1 = 0; var1 < var0.length; var1++) {
         String var2 = var0[var1].getClassName();
         if ("net.minecraft.client.gui.IngameGui".equals(var2)
            || var2.startsWith("net.minecraft.client.gui.screen.inventory.")
            || var2.startsWith("net.minecraft.client.gui.screen.inventory")) {
            return true;
         }
      }

      return false;
   }

   private static void loadIfNeeded() {
      long now = System.nanoTime() / 1000000L;
      if (loadedStamp != Long.MIN_VALUE && now < nextLook) {
         return;
      }

      nextLook = now + 1000L;
      File var0 = settingsFile();
      long var1 = var0.exists() ? stamp(var0) : -1L;
      String var3 = var0.getAbsolutePath();
      if (var1 != loadedStamp || !var3.equals(loadedPath)) {
         VALUES.clear();
         loadedStamp = var1;
         loadedPath = var3;
         if (var0.exists()) {
            try {
               FileReader var4 = new FileReader(var0);

               label76: {
                  try {
                     JsonElement var5 = new JsonParser().parse(var4);
                     if (var5 == null || !var5.isJsonObject()) {
                        break label76;
                     }

                     for (Entry var7 : var5.getAsJsonObject().entrySet()) {
                        ExtraModelTransformSettings.Values var8 = readValues((JsonElement)var7.getValue());
                        if (var8 != null) {
                           putOrRemove(normalizeSkinId((String)var7.getKey()), var8);
                        }
                     }
                  } catch (Throwable var101) {
                     try {
                        var4.close();
                     } catch (Throwable var9) {
                        var101.addSuppressed(var9);
                     }

                     throw var101;
                  }

                  var4.close();
                  return;
               }

               var4.close();
               return;
            } catch (Throwable var111) {
               System.err.println("[CPGS] Could not read extra custom model transforms");
               var111.printStackTrace();
            }
         }
      }
   }

   private static ExtraModelTransformSettings.Values readValues(JsonElement var0) {
      if (var0 != null && !var0.isJsonNull() && var0.isJsonObject()) {
         JsonObject var1 = var0.getAsJsonObject();
         ExtraModelTransformSettings.Values var2 = new ExtraModelTransformSettings.Values();
         var2.thirdX = clampTranslation(number(var1, "thirdX", 0.0F));
         var2.thirdY = clampTranslation(number(var1, "thirdY", 0.0F));
         var2.thirdZ = clampTranslation(number(var1, "thirdZ", 0.0F));
         var2.rotationX = clampRotation(number(var1, "rotationX", 0.0F));
         var2.rotationY = clampRotation(number(var1, "rotationY", 0.0F));
         var2.rotationZ = clampRotation(number(var1, "rotationZ", 0.0F));
         return var2;
      } else {
         return null;
      }
   }

   private static void save() {
      File var0 = settingsFile();
      File var1 = var0.getParentFile();
      if (var1 != null && !var1.exists()) {
         var1.mkdirs();
      }

      JsonObject var2 = new JsonObject();

      for (Entry var4 : VALUES.entrySet()) {
         ExtraModelTransformSettings.Values var5 = (ExtraModelTransformSettings.Values)var4.getValue();
         JsonObject var6 = new JsonObject();
         var6.addProperty("thirdX", round(var5.thirdX));
         var6.addProperty("thirdY", round(var5.thirdY));
         var6.addProperty("thirdZ", round(var5.thirdZ));
         var6.addProperty("rotationX", round(var5.rotationX));
         var6.addProperty("rotationY", round(var5.rotationY));
         var6.addProperty("rotationZ", round(var5.rotationZ));
         var2.add((String)var4.getKey(), var6);
      }

      try {
         FileWriter var10 = new FileWriter(var0);

         try {
            var10.write(var2.toString());
            loadedStamp = stamp(var0);
            loadedPath = var0.getAbsolutePath();
         } catch (Throwable var81) {
            try {
               var10.close();
            } catch (Throwable var71) {
               var81.addSuppressed(var71);
            }

            throw var81;
         }

         var10.close();
      } catch (IOException var9) {
         System.err.println("[CPGS] Could not save extra custom model transforms");
         var9.printStackTrace();
      }
   }

   private static File settingsFile() {
      return new File(ClientSkinManager.getInstance().getModFolder(), "custom_model_extra_transforms.json");
   }

   private static long stamp(File var0) {
      return var0.lastModified() * 31L + var0.length();
   }

   private static float number(JsonObject var0, String var1, float var2) {
      JsonElement var3 = var0.get(var1);
      return var3 != null && var3.isJsonPrimitive() ? var3.getAsFloat() : var2;
   }

   private static float round(float var0) {
      return (float)Math.round(var0 * 100.0F) / 100.0F;
   }

   private static void putOrRemove(String var0, ExtraModelTransformSettings.Values var1) {
      if (var0.length() != 0) {
         if (var1.isDefault()) {
            VALUES.remove(var0);
         } else {
            VALUES.put(var0, var1);
         }
      }
   }

   private static ExtraModelTransformSettings.Values copy(ExtraModelTransformSettings.Values var0) {
      ExtraModelTransformSettings.Values var1 = new ExtraModelTransformSettings.Values();
      if (var0 != null) {
         var1.thirdX = var0.thirdX;
         var1.thirdY = var0.thirdY;
         var1.thirdZ = var0.thirdZ;
         var1.rotationX = var0.rotationX;
         var1.rotationY = var0.rotationY;
         var1.rotationZ = var0.rotationZ;
      }

      return var1;
   }

   private static String normalizeSkinId(String var0) {
      return var0 == null ? "" : var0.trim();
   }

   private static final class Values {
      float thirdX;
      float thirdY;
      float thirdZ;
      float rotationX;
      float rotationY;
      float rotationZ;

      private Values() {
      }

      float third(int var1) {
         if (var1 == 1) {
            return this.thirdY;
         } else {
            return var1 == 2 ? this.thirdZ : this.thirdX;
         }
      }

      void setThird(int var1, float var2) {
         if (var1 == 1) {
            this.thirdY = var2;
         } else if (var1 == 2) {
            this.thirdZ = var2;
         } else {
            this.thirdX = var2;
         }
      }

      float rotation(int var1) {
         if (var1 == 1) {
            return this.rotationY;
         } else {
            return var1 == 2 ? this.rotationZ : this.rotationX;
         }
      }

      void setRotation(int var1, float var2) {
         if (var1 == 1) {
            this.rotationY = var2;
         } else if (var1 == 2) {
            this.rotationZ = var2;
         } else {
            this.rotationX = var2;
         }
      }

      boolean isDefault() {
         return Math.abs(this.thirdX) < 0.001F
            && Math.abs(this.thirdY) < 0.001F
            && Math.abs(this.thirdZ) < 0.001F
            && Math.abs(this.rotationX) < 0.001F
            && Math.abs(this.rotationY) < 0.001F
            && Math.abs(this.rotationZ) < 0.001F;
      }
   }
}
