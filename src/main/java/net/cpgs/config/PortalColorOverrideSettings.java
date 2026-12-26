package net.cpgs.config;

import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.core.util.Colour;

public final class PortalColorOverrideSettings {
   public static final int DEFAULT_PRIMARY = 365559;
   public static final int DEFAULT_SECONDARY = 16553517;
   private static boolean loaded;
   private static boolean enabled;
   private static int primaryRgb = 365559;
   private static int secondaryRgb = 16553517;

   private PortalColorOverrideSettings() {
   }

   public static boolean isEnabled() {
      ensureLoaded();
      return enabled;
   }

   public static boolean isEnabledFor(PortalEnd var0) {
      return isEnabled() && (var0 == PortalEnd.PRIMARY || var0 == PortalEnd.SECONDARY);
   }

   public static int getPrimaryRgb() {
      ensureLoaded();
      return primaryRgb;
   }

   public static int getSecondaryRgb() {
      ensureLoaded();
      return secondaryRgb;
   }

   public static int getRgb(PortalEnd var0, int var1) {
      ensureLoaded();
      if (!enabled) {
         return var1;
      } else if (var0 == PortalEnd.PRIMARY) {
         return primaryRgb;
      } else {
         return var0 == PortalEnd.SECONDARY ? secondaryRgb : var1;
      }
   }

   public static Colour getColour(PortalEnd var0, Colour var1) {
      int var2 = var1 == null ? 16777215 : var1.getRGBValue();
      return new Colour(getRgb(var0, var2)).opaque();
   }

   public static Color getColor(PortalEntity var0) {
      return var0 != null && isEnabledFor(var0.getEnd()) ? new Color(getRgb(var0.getEnd(), 16777215)) : null;
   }

   public static void set(int var0, int var1) {
      ensureLoaded();
      primaryRgb = var0 & 16777215;
      secondaryRgb = var1 & 16777215;
      save();
   }

   public static boolean setEnabled(boolean var0) {
      ensureLoaded();
      enabled = var0;
      save();
      return enabled;
   }

   public static boolean toggleEnabled() {
      return setEnabled(!isEnabled());
   }

   public static void reset() {
      ensureLoaded();
      enabled = false;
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

               enabled = Boolean.parseBoolean(var1.getProperty("enabled", "false"));
               primaryRgb = parseRgb(var1.getProperty("primary"), 365559);
               secondaryRgb = parseRgb(var1.getProperty("secondary"), 16553517);
            } catch (Exception var7) {
            }
         }
      }
   }

   public static void save() {
      ensureLoaded();
      Properties var0 = new Properties();
      var0.setProperty("enabled", Boolean.toString(enabled));
      var0.setProperty("primary", toHex(primaryRgb));
      var0.setProperty("secondary", toHex(secondaryRgb));
      File var1 = file();
      File var2 = var1.getParentFile();
      if (var2 != null) {
         var2.mkdirs();
      }

      try {
         FileOutputStream var3 = new FileOutputStream(var1);

         try {
            var0.store(var3, "PortalMod client-side portal color override");
         } finally {
            var3.close();
         }
      } catch (IOException var8) {
      }
   }

   private static int parseRgb(String var0, int var1) {
      if (var0 == null) {
         return var1;
      } else {
         String var2 = var0.trim();
         if (var2.startsWith("#")) {
            var2 = var2.substring(1);
         }

         if (var2.length() != 6) {
            return var1;
         } else {
            try {
               return Integer.parseInt(var2, 16) & 16777215;
            } catch (NumberFormatException var4) {
               return var1;
            }
         }
      }
   }

   public static String toHex(int var0) {
      String var1 = Integer.toHexString(var0 & 16777215).toUpperCase();

      while (var1.length() < 6) {
         var1 = "0" + var1;
      }

      return "#" + var1;
   }

   private static File file() {
      return new File(new File(Minecraft.func_71410_x().field_71412_D, "portalmod"), "portal_color_override.properties");
   }
}
