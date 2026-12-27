package net.cpgs.particles;

import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.util.math.BlockRayTraceResult;
import net.portalmod.common.sorted.portal.PortalColors;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.core.math.Vec3;

public final class PortalFailParticleColor {
   private static final int MAX_RECENT_SHOTS = 16;
   private static final long RECENT_SHOT_TTL_MS = 15000L;
   private static final double MATCH_DISTANCE_SQUARED = 4.0;
   private static final Object LOCK = new Object();
   private static final PortalFailParticleColor.Shot[] RECENT_SHOTS = new PortalFailParticleColor.Shot[16];
   private static final ThreadLocal<Vec3> CURRENT_FAIL_POSITION = new ThreadLocal<>();
   private static int nextShotIndex;

   private PortalFailParticleColor() {
   }

   public static void recordShot(PortalEnd var0, BlockRayTraceResult var1) {
      if (var0 != null && var1 != null && (var0 == PortalEnd.PRIMARY || var0 == PortalEnd.SECONDARY)) {
         Object var2 = getLocation(var1);
         if (var2 != null) {
            long var3 = System.currentTimeMillis();
            PortalFailParticleColor.Shot var5 = new PortalFailParticleColor.Shot(
               var0,
               readCoordinate(var2, "x", "field_72450_a", "x", "func_82615_a"),
               readCoordinate(var2, "y", "field_72448_b", "y", "func_82617_b"),
               readCoordinate(var2, "z", "field_72449_c", "z", "func_82616_c"),
               var3
            );
            synchronized (LOCK) {
               RECENT_SHOTS[nextShotIndex] = var5;
               nextShotIndex = (nextShotIndex + 1) % RECENT_SHOTS.length;
            }
         }
      }
   }

   public static void beginFailParticles(Vec3 var0) {
      CURRENT_FAIL_POSITION.set(var0);
   }

   public static void endFailParticles() {
      CURRENT_FAIL_POSITION.remove();
   }

   public static Color getFailParticleColor(String var0) {
      Vec3 var1 = CURRENT_FAIL_POSITION.get();
      PortalEnd var2 = findMatchingEnd(var1);
      Integer var3 = RelaySkinSync.getLocalPortalRgb(var2);
      if (var3 != null) {
         return new Color(var3);
      } else {
         Color var4 = RelaySkinSync.getRemoteFailParticleColor(var0, var1);
         return var4 != null ? var4 : PortalColors.getColor(var0);
      }
   }

   private static PortalEnd findMatchingEnd(Vec3 var0) {
      if (var0 == null) {
         return null;
      } else {
         long var1 = System.currentTimeMillis();
         PortalFailParticleColor.Shot var3 = null;
         double var4 = 4.0;
         synchronized (LOCK) {
            for (PortalFailParticleColor.Shot var10 : RECENT_SHOTS) {
               if (var10 != null && var1 - var10.createdAtMs <= 15000L) {
                  double var11 = var10.distanceSquared(var0);
                  if (var11 <= var4 && (var3 == null || var11 < var4 || var10.createdAtMs > var3.createdAtMs)) {
                     var3 = var10;
                     var4 = var11;
                  }
               }
            }
         }

         return var3 == null ? null : var3.end;
      }
   }

   private static Object getLocation(BlockRayTraceResult var0) {
      try {
         return invokeNoArg(var0, "getLocation", "func_216347_e");
      } catch (Throwable var2) {
         return null;
      }
   }

   private static double readCoordinate(Object var0, String var1, String var2, String var3, String var4) {
      try {
         Field var5 = findField(var0.getClass(), var1, var2);
         if (var5 != null) {
            var5.setAccessible(true);
            return var5.getDouble(var0);
         } else {
            Object var6 = invokeNoArg(var0, var3, var4);
            return var6 instanceof Number ? ((Number)var6).doubleValue() : 0.0;
         }
      } catch (Throwable var71) {
         return 0.0;
      }
   }

   private static Object invokeNoArg(Object var0, String var1, String var2) throws Exception {
      Method var3 = findMethod(var0.getClass(), var1, var2);
      if (var3 == null) {
         return null;
      } else {
         var3.setAccessible(true);
         return var3.invoke(var0);
      }
   }

   private static Method findMethod(Class<?> var0, String var1, String var2) {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         try {
            return var3.getDeclaredMethod(var1);
         } catch (NoSuchMethodException var7) {
            try {
               return var3.getDeclaredMethod(var2);
            } catch (NoSuchMethodException var6) {
            }
         }
      }

      return null;
   }

   private static Field findField(Class<?> var0, String var1, String var2) {
      for (Class var3 = var0; var3 != null; var3 = var3.getSuperclass()) {
         try {
            return var3.getDeclaredField(var1);
         } catch (NoSuchFieldException var7) {
            try {
               return var3.getDeclaredField(var2);
            } catch (NoSuchFieldException var6) {
            }
         }
      }

      return null;
   }

   private static final class Shot {
      private final PortalEnd end;
      private final double x;
      private final double y;
      private final double z;
      private final long createdAtMs;

      private Shot(PortalEnd var1, double var2, double var4, double var6, long var8) {
         this.end = var1;
         this.x = var2;
         this.y = var4;
         this.z = var6;
         this.createdAtMs = var8;
      }

      private double distanceSquared(Vec3 var1) {
         double var2 = this.x - var1.x;
         double var4 = this.y - var1.y;
         double var6 = this.z - var1.z;
         return var2 * var2 + var4 * var4 + var6 * var6;
      }
   }
}
