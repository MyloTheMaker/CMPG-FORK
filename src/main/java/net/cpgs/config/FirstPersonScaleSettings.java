package net.cpgs.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

public final class FirstPersonScaleSettings {
   public static final float MIN_SCALE = 0.25F;
   public static final float MAX_SCALE = 4.0F;
   public static final float DEFAULT_SCALE = 1.0F;
   public static final float MIN_TRANSLATION = -8.0F;
   public static final float MAX_TRANSLATION = 8.0F;
   public static final float DEFAULT_TRANSLATION = 0.0F;
   public static final int TRANSLATE_X = 0;
   public static final int TRANSLATE_Y = 1;
   public static final int TRANSLATE_Z = 2;
   private static final Map<String, FirstPersonScaleSettings.Values> VALUES = new HashMap<>();
   private static long loadedStamp = Long.MIN_VALUE;
   private static String loadedPath = "";
   /** Asking the disk is slow, and this is needed for every gun in every frame. */
   private static long nextLook;

   private FirstPersonScaleSettings() {
   }

   public static synchronized float getScale(String var0) {
      loadIfNeeded();
      FirstPersonScaleSettings.Values var1 = VALUES.get(normalizeSkinId(var0));
      return var1 == null ? 1.0F : clamp(var1.scale);
   }

   public static synchronized void setScale(String var0, float var1) {
      String var2 = normalizeSkinId(var0);
      if (var2.length() != 0) {
         loadIfNeeded();
         FirstPersonScaleSettings.Values var3 = copy(VALUES.get(var2));
         var3.scale = clamp(var1);
         putOrRemove(var2, var3);
         save();
      }
   }

   public static synchronized float getTranslation(String var0, int var1) {
      loadIfNeeded();
      FirstPersonScaleSettings.Values var2 = VALUES.get(normalizeSkinId(var0));
      return var2 == null ? 0.0F : var2.translation(var1);
   }

   public static synchronized float[] getTranslation(String var0) {
      loadIfNeeded();
      FirstPersonScaleSettings.Values var1 = VALUES.get(normalizeSkinId(var0));
      return var1 == null ? new float[]{0.0F, 0.0F, 0.0F} : new float[]{var1.translateX, var1.translateY, var1.translateZ};
   }

   public static synchronized void setTranslation(String var0, int var1, float var2) {
      String var3 = normalizeSkinId(var0);
      if (var3.length() != 0) {
         loadIfNeeded();
         FirstPersonScaleSettings.Values var4 = copy(VALUES.get(var3));
         var4.setTranslation(var1, clampTranslation(var2));
         putOrRemove(var3, var4);
         save();
      }
   }

   public static float clamp(float var0) {
      if (var0 < 0.25F) {
         return 0.25F;
      } else {
         return var0 > 4.0F ? 4.0F : var0;
      }
   }

   public static float clampTranslation(float var0) {
      if (var0 < -8.0F) {
         return -8.0F;
      } else {
         return var0 > 8.0F ? 8.0F : var0;
      }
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
         if (!var0.exists()) {
            loadLegacySettingsIfPresent();
         } else {
            try {
               FileReader var4 = new FileReader(var0);

               label77: {
                  try {
                     JsonElement var5 = new JsonParser().parse(var4);
                     if (var5 == null || !var5.isJsonObject()) {
                        break label77;
                     }

                     JsonObject var6 = var5.getAsJsonObject();

                     for (Entry var8 : var6.entrySet()) {
                        FirstPersonScaleSettings.Values var9 = readValues((JsonElement)var8.getValue());
                        if (var9 != null) {
                           putOrRemove(normalizeSkinId((String)var8.getKey()), var9);
                        }
                     }
                  } catch (Throwable var111) {
                     try {
                        var4.close();
                     } catch (Throwable var101) {
                        var111.addSuppressed(var101);
                     }

                     throw var111;
                  }

                  var4.close();
                  return;
               }

               var4.close();
               return;
            } catch (Throwable var121) {
               System.err.println("[CPGS] Could not read first-person custom model transforms");
               var121.printStackTrace();
            }
         }
      }
   }

   private static FirstPersonScaleSettings.Values readValues(JsonElement var0) {
      if (var0 != null && !var0.isJsonNull()) {
         FirstPersonScaleSettings.Values var1 = new FirstPersonScaleSettings.Values();
         if (var0.isJsonPrimitive()) {
            var1.scale = clamp(var0.getAsFloat());
            return var1;
         } else if (!var0.isJsonObject()) {
            return null;
         } else {
            JsonObject var2 = var0.getAsJsonObject();
            var1.scale = clamp(number(var2, "scale", 1.0F));
            JsonArray var3 = array(var2, "translation");
            if (var3 != null && var3.size() >= 3) {
               var1.translateX = clampTranslation(var3.get(0).getAsFloat());
               var1.translateY = clampTranslation(var3.get(1).getAsFloat());
               var1.translateZ = clampTranslation(var3.get(2).getAsFloat());
            } else {
               var1.translateX = clampTranslation(number(var2, "translateX", number(var2, "x", 0.0F)));
               var1.translateY = clampTranslation(number(var2, "translateY", number(var2, "y", 0.0F)));
               var1.translateZ = clampTranslation(number(var2, "translateZ", number(var2, "z", 0.0F)));
            }

            return var1;
         }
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
         FirstPersonScaleSettings.Values var5 = (FirstPersonScaleSettings.Values)var4.getValue();
         JsonObject var6 = new JsonObject();
         var6.addProperty("scale", round(var5.scale));
         var6.addProperty("x", round(var5.translateX));
         var6.addProperty("y", round(var5.translateY));
         var6.addProperty("z", round(var5.translateZ));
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
         System.err.println("[CPGS] Could not save first-person custom model transforms");
         var9.printStackTrace();
      }
   }

   private static File settingsFile() {
      return new File(ClientSkinManager.getInstance().getModFolder(), "custom_model_first_person_transforms.json");
   }

   private static File legacySettingsFile() {
      return new File(ClientSkinManager.getInstance().getSkinsFolder(), "first_person_model_scales.json");
   }

   private static void loadLegacySettingsIfPresent() {
      File var0 = legacySettingsFile();
      if (var0.exists()) {
         try {
            FileReader var1 = new FileReader(var0);

            label67: {
               try {
                  JsonElement var2 = new JsonParser().parse(var1);
                  if (var2 == null || !var2.isJsonObject()) {
                     break label67;
                  }

                  JsonObject var3 = var2.getAsJsonObject();

                  for (Entry var5 : var3.entrySet()) {
                     FirstPersonScaleSettings.Values var6 = readValues((JsonElement)var5.getValue());
                     if (var6 != null) {
                        putOrRemove(normalizeSkinId((String)var5.getKey()), var6);
                     }
                  }

                  if (!VALUES.isEmpty()) {
                     save();
                  }
               } catch (Throwable var81) {
                  try {
                     var1.close();
                  } catch (Throwable var71) {
                     var81.addSuppressed(var71);
                  }

                  throw var81;
               }

               var1.close();
               return;
            }

            var1.close();
            return;
         } catch (Throwable var91) {
            System.err.println("[CPGS] Could not migrate legacy first-person custom model transforms");
            var91.printStackTrace();
         }
      }
   }

   private static long stamp(File var0) {
      return var0.lastModified() * 31L + var0.length();
   }

   private static float round(float var0) {
      return (float)Math.round(var0 * 100.0F) / 100.0F;
   }

   private static void putOrRemove(String var0, FirstPersonScaleSettings.Values var1) {
      if (var0.length() != 0) {
         if (var1.isDefault()) {
            VALUES.remove(var0);
         } else {
            VALUES.put(var0, var1);
         }
      }
   }

   private static FirstPersonScaleSettings.Values copy(FirstPersonScaleSettings.Values var0) {
      FirstPersonScaleSettings.Values var1 = new FirstPersonScaleSettings.Values();
      if (var0 != null) {
         var1.scale = var0.scale;
         var1.translateX = var0.translateX;
         var1.translateY = var0.translateY;
         var1.translateZ = var0.translateZ;
      }

      return var1;
   }

   private static JsonArray array(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonArray() ? var2.getAsJsonArray() : null;
   }

   private static float number(JsonObject var0, String var1, float var2) {
      JsonElement var3 = var0.get(var1);
      return var3 != null && var3.isJsonPrimitive() ? var3.getAsFloat() : var2;
   }

   private static String normalizeSkinId(String var0) {
      return var0 == null ? "" : var0.trim();
   }

   private static final class Values {
      float scale = 1.0F;
      float translateX = 0.0F;
      float translateY = 0.0F;
      float translateZ = 0.0F;

      private Values() {
      }

      float translation(int var1) {
         if (var1 == 0) {
            return this.translateX;
         } else if (var1 == 1) {
            return this.translateY;
         } else {
            return var1 == 2 ? this.translateZ : 0.0F;
         }
      }

      void setTranslation(int var1, float var2) {
         if (var1 == 0) {
            this.translateX = var2;
         } else if (var1 == 1) {
            this.translateY = var2;
         } else if (var1 == 2) {
            this.translateZ = var2;
         }
      }

      boolean isDefault() {
         return Math.abs(this.scale - 1.0F) < 0.001F
            && Math.abs(this.translateX - 0.0F) < 0.001F
            && Math.abs(this.translateY - 0.0F) < 0.001F
            && Math.abs(this.translateZ - 0.0F) < 0.001F;
      }
   }
}
