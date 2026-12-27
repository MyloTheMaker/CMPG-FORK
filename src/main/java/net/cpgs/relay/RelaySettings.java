package net.cpgs.relay;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Properties;

final class RelaySettings {
   static final String DEFAULT_RELAY_URL = "wss://cpgs-skin-relay.sellingbakedpotatoes.workers.dev/ws";
   private static boolean loaded;
   private static boolean enabled = true;
   private static String relayUrl = "wss://cpgs-skin-relay.sellingbakedpotatoes.workers.dev/ws";
   private static String roomOverride = "";

   private RelaySettings() {
   }

   static synchronized boolean isEnabled() {
      ensureLoaded();
      return enabled;
   }

   static synchronized String relayUrl() {
      ensureLoaded();
      return relayUrl;
   }

   static synchronized String roomOverride() {
      ensureLoaded();
      return roomOverride;
   }

   private static void ensureLoaded() {
      if (!loaded) {
         loaded = true;
         File var0 = file();
         Properties var1 = new Properties();
         if (var0.isFile()) {
            try {
               FileInputStream var2 = new FileInputStream(var0);

               try {
                  var1.load(var2);
               } catch (Throwable var6) {
                  try {
                     var2.close();
                  } catch (Throwable var5) {
                     var6.addSuppressed(var5);
                  }

                  throw var6;
               }

               var2.close();
            } catch (IOException var7) {
            }
         }

         enabled = Boolean.parseBoolean(var1.getProperty("enabled", "true").trim());
         relayUrl = nonBlank(var1.getProperty("relay_url"), "wss://cpgs-skin-relay.sellingbakedpotatoes.workers.dev/ws");
         roomOverride = cleanRoom(var1.getProperty("room_override", ""));
         if (!var0.isFile()) {
            saveDefaults(var0);
         }
      }
   }

   private static String nonBlank(String var0, String var1) {
      if (var0 == null) {
         return var1;
      } else {
         String var2 = var0.trim();
         return var2.isEmpty() ? var1 : var2;
      }
   }

   private static String cleanRoom(String var0) {
      if (var0 == null) {
         return "";
      } else {
         String var1 = var0.trim();
         if (var1.length() > 96) {
            var1 = var1.substring(0, 96);
         }

         return var1.replaceAll("[^a-zA-Z0-9._:-]", "_");
      }
   }

   private static void saveDefaults(File var0) {
      File var1 = var0.getParentFile();
      if (var1 != null) {
         var1.mkdirs();
      }

      Properties var2 = new Properties();
      var2.setProperty("enabled", Boolean.toString(enabled));
      var2.setProperty("relay_url", relayUrl);

      try {
         FileOutputStream var3 = new FileOutputStream(var0);

         try {
            var2.store(var3, "CPGS external skin relay. Rooms are automatic from the connected server.");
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

   private static File file() {
      File var0 = gameDirectory();
      return new File(new File(var0, "portalmod"), "skin_relay.properties");
   }

   private static File gameDirectory() {
      try {
         Class var0 = Class.forName("net.minecraft.client.Minecraft");
         Method var1 = var0.getDeclaredMethod("func_71410_x");
         Object var2 = var1.invoke(null);
         if (var2 != null) {
            Field var3 = var0.getDeclaredField("field_71412_D");
            var3.setAccessible(true);
            Object var4 = var3.get(var2);
            if (var4 instanceof File) {
               return (File)var4;
            }
         }
      } catch (Throwable var5) {
      }

      return new File(".");
   }
}
