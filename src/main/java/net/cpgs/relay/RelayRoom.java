package net.cpgs.relay;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class RelayRoom {
   private RelayRoom() {
   }

   static Set<String> currentRooms() {
      Set<String> var0 = currentServerAddresses();
      if (var0.isEmpty()) {
         return Collections.emptySet();
      } else {
         LinkedHashSet var1 = new LinkedHashSet();

         for (String var3 : var0) {
            if (var3 != null && !var3.trim().isEmpty()) {
               var1.add("server-" + sha256(var3.trim().toLowerCase(Locale.ROOT)).substring(0, 24));
            }
         }

         return var1;
      }
   }

   static URI endpointForRoom(String var0) throws Exception {
      String var1 = RelaySettings.relayUrl();
      String var2 = var1.indexOf(63) >= 0 ? "&" : "?";
      return new URI(var1 + var2 + "room=" + var0);
   }

   private static Set<String> currentServerAddresses() {
      LinkedHashSet var0 = new LinkedHashSet();

      try {
         Class var1 = Class.forName("net.minecraft.client.Minecraft");
         Method var2 = var1.getDeclaredMethod("func_71410_x");
         Object var3 = var2.invoke(null);
         if (var3 == null) {
            return var0;
         }

         String var4 = currentRemoteSocketAddress(var3);
         if (var4 != null && !var4.trim().isEmpty()) {
            var0.add(var4);
         }

         Object var5 = getField(var3, "field_71422_O", "currentServerData", "serverData");
         if (var5 == null) {
            var5 = invoke(var3, "func_147104_D", "getCurrentServerData");
         }

         String var6 = getStringField(var5, "field_78845_b", "serverIP", "ip");
         if (var6 != null && !var6.trim().isEmpty()) {
            var0.add(normalizeServerEntry(var6));
         }
      } catch (Throwable var7) {
      }

      return var0;
   }

   private static String currentRemoteSocketAddress(Object var0) {
      Object var1 = invoke(var0, "func_147114_u", "getConnection");
      Object var2 = invoke(var1, "func_147298_b", "getConnection", "getNetworkManager");
      if (var2 == null) {
         var2 = getField(var0, "field_71453_ak", "connection", "networkManager");
      }

      Object var3 = invoke(var2, "func_74430_c", "getRemoteAddress");
      if (var3 instanceof InetSocketAddress) {
         InetSocketAddress var4 = (InetSocketAddress)var3;
         String var5 = null;
         InetAddress var6 = var4.getAddress();
         if (var6 != null) {
            var5 = var6.getHostAddress();
         }

         if (var5 == null || var5.trim().isEmpty()) {
            var5 = var4.getHostString();
         }

         if (var5 != null && !var5.trim().isEmpty()) {
            return normalizeHostPort(var5, var4.getPort());
         }
      } else if (var3 != null) {
         return normalizeSocketAddressString(String.valueOf(var3));
      }

      return null;
   }

   private static String normalizeServerEntry(String var0) {
      String var1 = var0.trim().toLowerCase(Locale.ROOT);
      if (var1.startsWith("minecraft://")) {
         var1 = var1.substring("minecraft://".length());
      }

      if (var1.startsWith("mc://")) {
         var1 = var1.substring("mc://".length());
      }

      int var2 = var1.indexOf(47);
      if (var2 >= 0) {
         var1 = var1.substring(0, var2);
      }

      if (var1.startsWith("[")) {
         int var3 = var1.indexOf(93);
         if (var3 > 0) {
            String var4 = var1.substring(1, var3);
            int var5 = parsePort(var1.substring(var3 + 1), 25565);
            return normalizeHostPort(var4, var5);
         }
      }

      int var6 = var1.lastIndexOf(58);
      return var6 > 0 && var1.indexOf(58) == var6
         ? normalizeHostPort(var1.substring(0, var6), parsePort(var1.substring(var6 + 1), 25565))
         : normalizeHostPort(var1, 25565);
   }

   private static String normalizeSocketAddressString(String var0) {
      String var1 = var0.trim().toLowerCase(Locale.ROOT);
      if (var1.startsWith("/")) {
         var1 = var1.substring(1);
      }

      int var2 = var1.lastIndexOf(47);
      if (var2 >= 0 && var2 + 1 < var1.length()) {
         var1 = var1.substring(var2 + 1);
      }

      return normalizeServerEntry(var1);
   }

   private static String normalizeHostPort(String var0, int var1) {
      String var2 = var0.trim().toLowerCase(Locale.ROOT);
      if (var2.startsWith("/")) {
         var2 = var2.substring(1);
      }

      if (var2.startsWith("[") && var2.endsWith("]")) {
         var2 = var2.substring(1, var2.length() - 1);
      }

      return var2 + ":" + var1;
   }

   private static int parsePort(String var0, int var1) {
      String var2 = var0.trim();
      if (var2.startsWith(":")) {
         var2 = var2.substring(1);
      }

      try {
         int var3 = Integer.parseInt(var2);
         if (var3 > 0 && var3 <= 65535) {
            return var3;
         }
      } catch (NumberFormatException var4) {
      }

      return var1;
   }

   private static Object invoke(Object var0, String... var1) {
      if (var0 == null) {
         return null;
      } else {
         Class var2 = var0.getClass();

         for (String var6 : var1) {
            try {
               Method var7 = var2.getMethod(var6);
               var7.setAccessible(true);
               return var7.invoke(var0);
            } catch (Throwable var8) {
            }
         }

         return null;
      }
   }

   private static Object getField(Object var0, String... var1) {
      if (var0 == null) {
         return null;
      } else {
         Class var2 = var0.getClass();

         for (String var6 : var1) {
            try {
               Field var7 = findField(var2, var6);
               if (var7 != null) {
                  var7.setAccessible(true);
                  return var7.get(var0);
               }
            } catch (Throwable var8) {
            }
         }

         return null;
      }
   }

   private static String getStringField(Object var0, String... var1) {
      Object var2 = getField(var0, var1);
      return var2 instanceof String ? (String)var2 : null;
   }

   private static Field findField(Class<?> var0, String var1) {
      for (Class var2 = var0; var2 != null; var2 = var2.getSuperclass()) {
         try {
            return var2.getDeclaredField(var1);
         } catch (NoSuchFieldException var4) {
         }
      }

      return null;
   }

   private static String sha256(String var0) {
      try {
         MessageDigest var1 = MessageDigest.getInstance("SHA-256");
         byte[] var2 = var1.digest(var0.getBytes("UTF-8"));
         StringBuilder var3 = new StringBuilder(var2.length * 2);

         for (byte var7 : var2) {
            String var8 = Integer.toHexString(var7 & 255);
            if (var8.length() == 1) {
               var3.append('0');
            }

            var3.append(var8);
         }

         return var3.toString();
      } catch (Exception var91) {
         return Integer.toHexString(var0.hashCode());
      }
   }
}
