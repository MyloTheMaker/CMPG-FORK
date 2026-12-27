package net.cpgs.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.cpgs.model.CustomModelManager;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;

public final class SkinCycleController {
   private static final long CYCLE_INTERVAL_MILLIS = 333L;
   private static final Random RANDOM = new Random();
   private static boolean cycling;
   private static long nextCycleMillis;
   private static int cycleIndex = -1;
   private static String currentSkinId;

   private SkinCycleController() {
   }

   public static boolean isCycling() {
      return cycling;
   }

   public static String getCurrentSkinId() {
      return currentSkinId;
   }

   public static String getCycleLabel() {
      return cycling ? "Cycle Through: ON" : "Cycle Through: OFF";
   }

   public static void toggleCycle() {
      cycling = !cycling;
      nextCycleMillis = 0L;
   }

   public static PortalGunSkin selectRandom() {
      List<PortalGunSkin> var0 = getAllAvailableSkins();
      if (var0.isEmpty()) {
         return null;
      } else {
         cycleIndex = RANDOM.nextInt(var0.size());
         return selectAndEquip(var0.get(cycleIndex));
      }
   }

   public static PortalGunSkin tick() {
      if (!cycling) {
         return null;
      } else {
         long var0 = System.currentTimeMillis();
         if (nextCycleMillis != 0L && var0 < nextCycleMillis) {
            return null;
         } else {
            List var2 = getCycleAvailableSkins();
            if (var2.isEmpty()) {
               nextCycleMillis = var0 + 333L;
               return null;
            } else {
               cycleIndex = (cycleIndex + 1) % var2.size();
               PortalGunSkin var3 = selectAndEquip((PortalGunSkin)var2.get(cycleIndex));
               nextCycleMillis = var0 + 333L;
               return var3;
            }
         }
      }
   }

   public static List<PortalGunSkin> getAllAvailableSkins() {
      ArrayList var0 = new ArrayList();

      try {
         ClientSkinManager var1 = ClientSkinManager.getInstance();
         Map<String, PortalGunSkin> var2 = var1.getSkinCatalog();
         if (var2 == null || var2.isEmpty()) {
            return var0;
         }

         for (PortalGunSkin var4 : var2.values()) {
            if (var4 != null
               && var4.skin_id != null
               && !var4.skin_id.isEmpty()
               && var1.playerHasSkin(null, var4.skin_id)
               && var1.getSkinTexture(var4.skin_id) != null) {
               var0.add(var4);
            }
         }
      } catch (Throwable var51) {
         var0.clear();
      }

      return var0;
   }

   private static PortalGunSkin selectAndEquip(PortalGunSkin var0) {
      if (var0 != null && var0.skin_id != null && !var0.skin_id.isEmpty()) {
         try {
            ClientSkinManager.getInstance().onSkinSelected(var0.skin_id, 0);
            currentSkinId = var0.skin_id;
            return var0;
         } catch (Throwable var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static List<PortalGunSkin> getCycleAvailableSkins() {
      List<PortalGunSkin> var0 = getAllAvailableSkins();
      ArrayList var1 = new ArrayList();

      for (PortalGunSkin var3 : var0) {
         if (var3 != null && var3.skin_id != null && !CustomModelManager.hasCustomModel(var3.skin_id)) {
            var1.add(var3);
         }
      }

      return var1;
   }
}
