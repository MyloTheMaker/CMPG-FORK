package net.cpgs.anim;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.portalmod.core.util.Colour;

public final class OscillatingTintState {
   private static final float DEFAULT_CYCLE_SECONDS = 2.5F;
   private static final Map<String, OscillatingTintState.Pair> TINTS = new HashMap<>();
   private static float cycleSeconds = 2.5F;
   private static boolean loaded;

   private OscillatingTintState() {
   }

   public static Colour animatedTint(String var0, Colour var1) {
      if (var0 != null && var1 != null) {
         OscillatingTintState.Pair var2 = getPair(var0, var1.getRGBValue());
         if (var2.start == var2.end) {
            return var1;
         } else {
            int var3 = Math.max(100, Math.round(getCycleSeconds() * 1000.0F));
            long var4 = System.currentTimeMillis();
            double var6 = (double)(var4 % (long)var3) / (double)var3;
            float var8 = (float)((Math.sin(var6 * Math.PI * 2.0) + 1.0) * 0.5);
            return lerp(var2.start, var2.end, var8);
         }
      } else {
         return var1;
      }
   }

   public static void set(String var0, Colour var1, Colour var2) {
      if (var0 != null && var1 != null && var2 != null) {
         ensureLoaded();
         TINTS.put(var0, new OscillatingTintState.Pair(var1.getRGBValue(), var2.getRGBValue()));
      }
   }

   public static int getEndRgb(String var0, int var1) {
      return getPair(var0, var1).end;
   }

   public static void save() {
      ensureLoaded();
      Properties var0 = new Properties();
      var0.setProperty("cycle_seconds", Float.toString(cycleSeconds));

      for (Entry var2 : TINTS.entrySet()) {
         var0.setProperty((String)var2.getKey() + ".start", Integer.toString(((OscillatingTintState.Pair)var2.getValue()).start));
         var0.setProperty((String)var2.getKey() + ".end", Integer.toString(((OscillatingTintState.Pair)var2.getValue()).end));
      }

      File var9 = file();
      File var10 = var9.getParentFile();
      if (var10 != null) {
         var10.mkdirs();
      }

      try {
         FileOutputStream var3 = new FileOutputStream(var9);

         try {
            var0.store(var3, "PortalMod animated skin tint settings");
         } catch (Throwable var7) {
            try {
               var3.close();
            } catch (Throwable var6) {
               var7.addSuppressed(var6);
            }

            throw var7;
         }

         var3.close();
      } catch (IOException var8) {
      }
   }

   public static float getCycleSeconds() {
      ensureLoaded();
      return cycleSeconds;
   }

   public static String getCycleSecondsText() {
      float var0 = getCycleSeconds();
      return Math.abs(var0 - (float)Math.round(var0)) < 0.001F ? Integer.toString(Math.round(var0)) : Float.toString(var0);
   }

   public static void setCycleSecondsFromText(String var0) {
      if (var0 != null && !var0.trim().isEmpty()) {
         try {
            float var1 = Float.parseFloat(var0.trim());
            if (Float.isNaN(var1) || Float.isInfinite(var1)) {
               return;
            }

            cycleSeconds = Math.max(0.1F, Math.min(600.0F, var1));
         } catch (NumberFormatException var2) {
         }
      }
   }

   private static OscillatingTintState.Pair getPair(String var0, int var1) {
      ensureLoaded();
      OscillatingTintState.Pair var2 = TINTS.get(var0);
      if (var2 == null) {
         var2 = new OscillatingTintState.Pair(var1, var1);
         TINTS.put(var0, var2);
      }

      return var2;
   }

   private static void ensureLoaded() {
      if (!loaded) {
         loaded = true;
         File var0 = file();
         if (var0.isFile()) {
            Properties var1 = new Properties();

            try {
               FileInputStream var2 = new FileInputStream(var0);

               try {
                  var1.load(var2);
                  setCycleSecondsFromText(var1.getProperty("cycle_seconds", Float.toString(2.5F)));

                  for (String var4 : var1.stringPropertyNames()) {
                     if (var4.endsWith(".start")) {
                        String var5 = var4.substring(0, var4.length() - ".start".length());
                        int var6 = Integer.parseInt(var1.getProperty(var4));
                        int var7 = Integer.parseInt(var1.getProperty(var5 + ".end", var1.getProperty(var4)));
                        TINTS.put(var5, new OscillatingTintState.Pair(var6, var7));
                     }
                  }
               } catch (Throwable var9) {
                  try {
                     var2.close();
                  } catch (Throwable var81) {
                     var9.addSuppressed(var81);
                  }

                  throw var9;
               }

               var2.close();
            } catch (Exception var10) {
            }
         }
      }
   }

   private static File file() {
      return new File(new File(Minecraft.func_71410_x().field_71412_D, "portalmod"), "animated_skin_tints.properties");
   }

   private static Colour lerp(int var0, int var1, float var2) {
      int var3 = var0 >> 16 & 0xFF;
      int var4 = var0 >> 8 & 0xFF;
      int var5 = var0 & 0xFF;
      int var6 = var1 >> 16 & 0xFF;
      int var7 = var1 >> 8 & 0xFF;
      int var8 = var1 & 0xFF;
      int var9 = var3 + Math.round((float)(var6 - var3) * var2);
      int var10 = var4 + Math.round((float)(var7 - var4) * var2);
      int var11 = var5 + Math.round((float)(var8 - var5) * var2);
      return new Colour(var9, var10, var11, 255);
   }

   private static final class Pair {
      final int start;
      final int end;

      Pair(int var1, int var2) {
         this.start = var1;
         this.end = var2;
      }
   }
}
