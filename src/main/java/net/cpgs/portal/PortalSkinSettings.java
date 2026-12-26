package net.cpgs.portal;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Properties;
import net.portalmod.common.sorted.portal.PortalEnd;

public final class PortalSkinSettings {
   private static boolean loaded;
   private static String primarySkin = "";
   private static String secondarySkin = "";

   private PortalSkinSettings() {
   }

   public static String getSkinId(PortalEnd var0) {
      ensureLoaded();
      if (var0 == PortalEnd.PRIMARY) {
         return clean(primarySkin);
      } else {
         return var0 == PortalEnd.SECONDARY ? clean(secondarySkin) : "";
      }
   }

   public static void setSkinId(PortalEnd var0, String var1) {
      ensureLoaded();
      String var2 = clean(var1);
      if (var0 == PortalEnd.PRIMARY) {
         primarySkin = var2;
      } else if (var0 == PortalEnd.SECONDARY) {
         secondarySkin = var2;
      }

      save();
   }

   public static void setBoth(String var0) {
      ensureLoaded();
      String var1 = clean(var0);
      primarySkin = var1;
      secondarySkin = var1;
      save();
   }

   public static void clear() {
      ensureLoaded();
      primarySkin = "";
      secondarySkin = "";
      save();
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
               } finally {
                  var2.close();
               }

               primarySkin = clean(var1.getProperty("primarySkin", ""));
               secondarySkin = clean(var1.getProperty("secondarySkin", ""));
            } catch (Exception var7) {
            }
         }
      }
   }

   public static void save() {
      ensureLoaded();
      Properties var0 = new Properties();
      var0.setProperty("primarySkin", clean(primarySkin));
      var0.setProperty("secondarySkin", clean(secondarySkin));
      File var1 = file();
      File var2 = var1.getParentFile();
      if (var2 != null) {
         var2.mkdirs();
      }

      try {
         FileOutputStream var3 = new FileOutputStream(var1);

         try {
            var0.store(var3, "PortalMod animated portal skin selection");
         } finally {
            var3.close();
         }
      } catch (IOException var8) {
      }
   }

   private static String clean(String var0) {
      return var0 == null ? "" : var0.trim();
   }

   private static File file() {
      return new File(new File(gameDirectory(), "portalmod"), "portal_skin_selection.properties");
   }

   static File gameDirectory() {
      try {
         Class var0 = Class.forName("net.minecraft.client.Minecraft");
         Object var1 = invokeNoArgs(var0, "func_71410_x", "getInstance");

         Field var2;
         try {
            var2 = var0.getField("field_71412_D");
         } catch (NoSuchFieldException var4) {
            var2 = var0.getField("gameDirectory");
         }

         Object var3 = var2.get(var1);
         if (var3 instanceof File) {
            return (File)var3;
         }
      } catch (Throwable var5) {
      }

      return new File(".");
   }

   private static Object invokeNoArgs(Object var0, String... var1) throws Exception {
      Class var2 = var0 instanceof Class ? (Class)var0 : var0.getClass();
      Object var3 = var0 instanceof Class ? null : var0;
      NoSuchMethodException var4 = null;

      for (String var8 : var1) {
         try {
            Method var9 = var2.getMethod(var8);
            var9.setAccessible(true);
            return var9.invoke(var3);
         } catch (NoSuchMethodException var101) {
            var4 = var101;
         }
      }

      throw var4 == null ? new NoSuchMethodException() : var4;
   }
}
