package net.cpgs.ui;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.List;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.portalmod.common.sorted.portalgun.skins.SkinEntryWidget;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;

public final class SelectorSelectionHelper {
   private static final int ENTRY_HEIGHT = 30;

   private SelectorSelectionHelper() {
   }

   public static void syncCurrentSelection(Object var0) {
      if (var0 instanceof SkinSelectorScreen) {
         String var1 = ClientSkinManager.getInstance().getSelectedSkinForPlayer(null);
         if (var1 != null && !var1.trim().isEmpty()) {
            try {
               if (!field(var0, "cpgs$modelsOnly").getBoolean(var0)) {
                  return;
               }

               List var2 = (List)field(var0, "skinEntryList").get(var0);
               if (var2 == null || var2.isEmpty()) {
                  return;
               }

               for (int var3 = 0; var3 < var2.size(); var3++) {
                  Object var4 = var2.get(var3);
                  if (var4 instanceof SkinEntryWidget) {
                     PortalGunSkin var5 = ((SkinEntryWidget)var4).getSkin();
                     if (var5 != null && var1.equals(var5.skin_id)) {
                        ((SkinSelectorScreen)var0).selectEntry((SkinEntryWidget)var4, false);
                        scrollTo(var0, var3, var2.size());
                        return;
                     }
                  }
               }
            } catch (Throwable var61) {
               System.err.println("[CPGS] Could not sync selected skin in selector");
               var61.printStackTrace();
            }
         }
      }
   }

   private static void scrollTo(Object var0, int var1, int var2) throws Exception {
      Rectangle var3 = (Rectangle)field(var0, "listRegion").get(var0);
      int var4 = var3 == null ? 142 : var3.height;
      int var5 = Math.max(0, var2 * 30 - var4);
      float var6 = 0.0F;
      if (var5 > 0) {
         int var7 = var1 * 30 - (var4 - 30) / 2;
         var7 = Math.max(0, Math.min(var5, var7));
         var6 = (float)var7 / (float)var5;
      }

      field(var0, "scrollOffset").setFloat(var0, var6);
   }

   private static Field field(Object var0, String var1) throws NoSuchFieldException {
      for (Class var2 = var0.getClass(); var2 != null; var2 = var2.getSuperclass()) {
         try {
            Field var3 = var2.getDeclaredField(var1);
            var3.setAccessible(true);
            return var3;
         } catch (NoSuchFieldException var4) {
         }
      }

      throw new NoSuchFieldException(var1);
   }
}
