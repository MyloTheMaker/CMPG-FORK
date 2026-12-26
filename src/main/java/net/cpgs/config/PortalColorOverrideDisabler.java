package net.cpgs.config;

import java.lang.reflect.Field;

public final class PortalColorOverrideDisabler {
   private PortalColorOverrideDisabler() {
   }

   public static void disableOnly() {
      try {
         PortalColorOverrideSettings.isEnabled();
         Field var0 = PortalColorOverrideSettings.class.getDeclaredField("enabled");
         var0.setAccessible(true);
         var0.setBoolean(null, false);
         PortalColorOverrideSettings.save();
      } catch (Exception var1) {
      }
   }
}
