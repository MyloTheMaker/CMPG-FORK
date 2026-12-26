package net.cpgs.portal;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cpgs.RemoteSources;
import net.portalmod.common.sorted.portal.PortalEnd;

public final class PortalSkinCatalog {
   private static final long REFRESH_INTERVAL_MS = 300000L;
   private static final Pattern OBJECT_PATTERN = Pattern.compile("\\{[^{}]*\\}");
   private static final Pattern SKIN_ENTRY_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"\\s*:\\s*\\{([^{}]*)\\}", 32);
   private static final Pattern GRANT_PATTERN = Pattern.compile("\"([0-9a-fA-F-]{32,36})\"\\s*:\\s*\\[(.*?)\\]", 32);
   private static final Pattern STRING_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"");
   private static final Map<String, PortalSkinDefinition> SKINS = new LinkedHashMap<>();
   private static final Map<String, Set<String>> GRANTS = new LinkedHashMap<>();
   private static final Set<String> GLOBAL_GRANTS = new LinkedHashSet<>();
   private static volatile boolean loaded;
   private static volatile boolean refreshing;
   private static volatile long lastRefreshAttempt;
   private static volatile long catalogVersion;
   private static volatile String status = "Loading";

   private PortalSkinCatalog() {
   }

   public static void ensureLoaded() {
      if (!loaded) {
         synchronized (PortalSkinCatalog.class) {
            if (!loaded) {
               loaded = true;
               loadCache();
            }
         }
      }

      refreshInBackground(false);
   }

   public static void refreshNow() {
      refreshInBackground(true);
   }

   public static long version() {
      return catalogVersion;
   }

   public static String status() {
      ensureLoaded();
      return status;
   }

   public static PortalSkinDefinition get(String var0) {
      ensureLoaded();
      if (var0 != null && !var0.trim().isEmpty()) {
         synchronized (PortalSkinCatalog.class) {
            return SKINS.get(var0.trim());
         }
      } else {
         return null;
      }
   }

   public static List<PortalSkinDefinition> visibleSkinsForOwnPlayer() {
      ensureLoaded();
      UUID var0 = ownUuid();
      synchronized (PortalSkinCatalog.class) {
         if (var0 == null && GLOBAL_GRANTS.isEmpty()) {
            return Collections.emptyList();
         } else {
            Set var2 = var0 == null ? null : GRANTS.get(var0.toString().toLowerCase(Locale.ROOT));
            if (var2 == null || !var2.contains("all") && !var2.contains("*")) {
               LinkedHashSet var3 = new LinkedHashSet();
               var3.addAll(GLOBAL_GRANTS);
               if (var2 != null) {
                  var3.addAll(var2);
               }

               if (var3.isEmpty()) {
                  return Collections.emptyList();
               } else {
                  ArrayList var4 = new ArrayList();

                  for (PortalSkinDefinition var6 : SKINS.values()) {
                     if (var3.contains(var6.id)) {
                        var4.add(var6);
                     }
                  }

                  return var4;
               }
            } else {
               return new ArrayList<>(SKINS.values());
            }
         }
      }
   }

   public static int localAnimatedRgb(PortalEnd var0) {
      String var1 = PortalSkinSettings.getSkinId(var0);
      PortalSkinDefinition var2 = get(var1);
      return var2 == null ? -1 : var2.colorAt(System.currentTimeMillis());
   }

   private static void refreshInBackground(boolean var0) {
      long var1 = System.currentTimeMillis();
      if ((var0 || var1 - lastRefreshAttempt >= 300000L) && !refreshing) {
         refreshing = true;
         lastRefreshAttempt = var1;
         Thread var3 = new Thread(new Runnable() {
            @Override
            public void run() {
               try {
                  PortalSkinCatalog.refresh();
               } finally {
                  PortalSkinCatalog.refreshing = false;
               }
            }
         }, "CPGS Portal Skin Catalog");
         var3.setDaemon(true);
         var3.start();
      }
   }

   private static void refresh() {
      try {
         String var0 = fetch(RemoteSources.PORTAL_SKINS);
         String var11 = fetch(RemoteSources.PORTAL_ENTITLEMENTS);
         Map var2 = parseSkins(var0);
         Map var3 = parseGrants(var11);
         Set var4 = parseGlobalGrants(var0);
         if (!var2.isEmpty()) {
            synchronized (PortalSkinCatalog.class) {
               SKINS.clear();
               SKINS.putAll(var2);
               GRANTS.clear();
               GRANTS.putAll(var3);
               GLOBAL_GRANTS.clear();
               GLOBAL_GRANTS.addAll(var4);
               catalogVersion++;
            }

            write(cacheFile("portal_skins_cache.json"), var0);
            write(cacheFile("portal_entitlements_cache.json"), var11);
            status = "Online";
         }
      } catch (Throwable var101) {
         synchronized (PortalSkinCatalog.class) {
            status = SKINS.isEmpty() ? "Offline - no cache" : "Offline - cached";
         }
      }
   }

   private static void loadCache() {
      try {
         String var0 = read(cacheFile("portal_skins_cache.json"));
         String var1 = read(cacheFile("portal_entitlements_cache.json"));
         Map var2 = parseSkins(var0);
         Map var3 = parseGrants(var1);
         Set var4 = parseGlobalGrants(var0);
         synchronized (PortalSkinCatalog.class) {
            SKINS.clear();
            SKINS.putAll(var2);
            GRANTS.clear();
            GRANTS.putAll(var3);
            GLOBAL_GRANTS.clear();
            GLOBAL_GRANTS.addAll(var4);
            status = SKINS.isEmpty() ? "Loading" : "Cached";
            catalogVersion++;
         }
      } catch (Throwable var81) {
         status = "Loading";
      }
   }

   private static Map<String, PortalSkinDefinition> parseSkins(String var0) {
      LinkedHashMap var1 = new LinkedHashMap();
      if (var0 == null) {
         return var1;
      } else {
         Matcher var2 = SKIN_ENTRY_PATTERN.matcher(var0);

         while (var2.find()) {
            String var3 = unescape(var2.group(1)).trim();
            putSkinFromObject(var1, var3, "{" + var2.group(2) + "}");
         }

         Matcher var4 = OBJECT_PATTERN.matcher(var0);

         while (var4.find()) {
            putSkinFromObject(var1, "", var4.group());
         }

         return var1;
      }
   }

   private static Set<String> parseGlobalGrants(String var0) {
      LinkedHashSet var1 = new LinkedHashSet();
      if (var0 == null) {
         return var1;
      } else {
         Matcher var2 = SKIN_ENTRY_PATTERN.matcher(var0);

         while (var2.find()) {
            String var3 = unescape(var2.group(1)).trim();
            addGlobalGrantFromObject(var1, var3, "{" + var2.group(2) + "}");
         }

         Matcher var4 = OBJECT_PATTERN.matcher(var0);

         while (var4.find()) {
            addGlobalGrantFromObject(var1, "", var4.group());
         }

         return var1;
      }
   }

   private static void addGlobalGrantFromObject(Set<String> var0, String var1, String var2) {
      if (booleanValue(var2, "everyone")) {
         String var3 = firstString(var2, "id", "skinId", "key");
         if (var3 == null || var3.trim().isEmpty()) {
            var3 = var1;
         }

         if (var3 != null && !var3.trim().isEmpty()) {
            var0.add(var3.trim());
         }
      }
   }

   private static void putSkinFromObject(Map<String, PortalSkinDefinition> var0, String var1, String var2) {
      String var3 = firstString(var2, "id", "skinId", "key");
      if (var3 == null || var3.trim().isEmpty()) {
         var3 = var1;
      }

      if (var3 != null && !var3.trim().isEmpty()) {
         String var4 = firstString(var2, "name", "displayName", "title");
         String var5 = firstString(var2, "mode", "type", "animationMode", "animation");
         int[] var6 = firstColorArray(var2, "colors", "colorList", "palette");
         Integer var7 = firstColor(var2, "startColor", "start", "fromColor", "from", "colorA");
         Integer var8 = firstColor(var2, "endColor", "end", "toColor", "to", "colorB");
         Integer var9 = firstInt(var2, "cycleMs", "durationMs", "cycleTimeMs", "timeMs", "periodMs", "cycle", "duration", "time", "period");
         Integer var10 = firstInt(var2, "cycleSeconds", "durationSeconds", "timeSeconds", "periodSeconds");
         Double var11 = firstDouble(var2, "angle", "waveAngle", "directionDegrees", "degrees");
         Double var12 = firstDouble(var2, "width", "waveWidth", "bandWidth", "bandWidthPixels", "waveWidthPixels");
         if (var9 == null && var10 != null) {
            var9 = var10 * 1000;
         } else if (var9 != null && var9 > 0 && var9 < 100) {
            var9 = var9 * 1000;
         }

         String var13 = var3.trim();
         if (isRainbowMode(var5)) {
            var0.put(var13, new PortalSkinDefinition(var13, var4, 16711680, 16711680, var9 == null ? 8000 : var9, "rainbow"));
         } else if (var6 != null && var6.length > 0) {
            var0.put(
               var13, new PortalSkinDefinition(var13, var4, var6, var9 == null ? 3000 : var9, var5, var11 == null ? 0.0 : var11, var12 == null ? 8.0 : var12)
            );
         } else if (var7 != null && var8 != null) {
            var0.put(
               var13,
               new PortalSkinDefinition(
                  var13, var4, new int[]{var7, var8}, var9 == null ? 3000 : var9, var5, var11 == null ? 0.0 : var11, var12 == null ? 8.0 : var12
               )
            );
         }
      }
   }

   private static boolean isRainbowMode(String var0) {
      return var0 != null && "rainbow".equals(var0.trim().toLowerCase(Locale.ROOT));
   }

   private static Map<String, Set<String>> parseGrants(String var0) {
      LinkedHashMap var1 = new LinkedHashMap();
      if (var0 == null) {
         return var1;
      } else {
         Matcher var2 = GRANT_PATTERN.matcher(var0);

         while (var2.find()) {
            String var3 = normalizeUuid(var2.group(1));
            if (var3 != null) {
               LinkedHashSet var4 = new LinkedHashSet();
               Matcher var5 = STRING_PATTERN.matcher(var2.group(2));

               while (var5.find()) {
                  String var6 = unescape(var5.group(1)).trim();
                  if (!var6.isEmpty()) {
                     var4.add(var6);
                  }
               }

               var1.put(var3, var4);
            }
         }

         return var1;
      }
   }

   private static String firstString(String var0, String... var1) {
      for (String var5 : var1) {
         String var6 = stringValue(var0, var5);
         if (var6 != null) {
            return var6;
         }
      }

      return null;
   }

   private static boolean booleanValue(String var0, String var1) {
      Pattern var2 = Pattern.compile("\"" + Pattern.quote(var1) + "\"\\s*:\\s*(?:\"((?:\\\\.|[^\"\\\\])*)\"|(true|false))", 2);
      Matcher var3 = var2.matcher(var0);
      if (!var3.find()) {
         return false;
      } else {
         String var4 = var3.group(1) != null ? unescape(var3.group(1)) : var3.group(2);
         return var4 != null && "true".equals(var4.trim().toLowerCase(Locale.ROOT));
      }
   }

   private static Integer firstColor(String var0, String... var1) {
      String var2 = firstString(var0, var1);
      return var2 == null ? null : parseRgb(var2);
   }

   private static int[] firstColorArray(String var0, String... var1) {
      for (String var5 : var1) {
         int[] var6 = colorArrayValue(var0, var5);
         if (var6 != null && var6.length > 0) {
            return var6;
         }
      }

      return null;
   }

   private static Integer firstInt(String var0, String... var1) {
      for (String var5 : var1) {
         Integer var6 = intValue(var0, var5);
         if (var6 != null) {
            return var6;
         }
      }

      return null;
   }

   private static Double firstDouble(String var0, String... var1) {
      for (String var5 : var1) {
         Double var6 = doubleValue(var0, var5);
         if (var6 != null) {
            return var6;
         }
      }

      return null;
   }

   private static String stringValue(String var0, String var1) {
      Pattern var2 = Pattern.compile("\"" + Pattern.quote(var1) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
      Matcher var3 = var2.matcher(var0);
      return var3.find() ? unescape(var3.group(1)) : null;
   }

   private static Integer intValue(String var0, String var1) {
      Pattern var2 = Pattern.compile("\"" + Pattern.quote(var1) + "\"\\s*:\\s*(-?\\d+)");
      Matcher var3 = var2.matcher(var0);
      if (!var3.find()) {
         return null;
      } else {
         try {
            return Integer.parseInt(var3.group(1));
         } catch (NumberFormatException var5) {
            return null;
         }
      }
   }

   private static Double doubleValue(String var0, String var1) {
      Pattern var2 = Pattern.compile("\"" + Pattern.quote(var1) + "\"\\s*:\\s*(?:\"(-?\\d+(?:\\.\\d+)?)\"|(-?\\d+(?:\\.\\d+)?))");
      Matcher var3 = var2.matcher(var0);
      if (!var3.find()) {
         return null;
      } else {
         String var4 = var3.group(1) != null ? var3.group(1) : var3.group(2);

         try {
            return Double.parseDouble(var4);
         } catch (NumberFormatException var6) {
            return null;
         }
      }
   }

   private static int[] colorArrayValue(String var0, String var1) {
      Pattern var2 = Pattern.compile("\"" + Pattern.quote(var1) + "\"\\s*:\\s*\\[(.*?)\\]", 32);
      Matcher var3 = var2.matcher(var0);
      if (!var3.find()) {
         return null;
      } else {
         ArrayList var4 = new ArrayList();
         Matcher var5 = STRING_PATTERN.matcher(var3.group(1));

         while (var5.find()) {
            Integer var6 = parseRgb(unescape(var5.group(1)));
            if (var6 != null) {
               var4.add(var6);
            }
         }

         if (var4.isEmpty()) {
            return null;
         } else {
            int[] var8 = new int[var4.size()];

            for (int var7 = 0; var7 < var4.size(); var7++) {
               var8[var7] = (Integer)var4.get(var7);
            }

            return var8;
         }
      }
   }

   private static Integer parseRgb(String var0) {
      String var1 = var0.trim();
      if (var1.startsWith("#")) {
         var1 = var1.substring(1);
      }

      if (var1.length() != 6) {
         return null;
      } else {
         try {
            return Integer.parseInt(var1, 16) & 16777215;
         } catch (NumberFormatException var3) {
            return null;
         }
      }
   }

   private static String normalizeUuid(String var0) {
      try {
         return UUID.fromString(var0).toString().toLowerCase(Locale.ROOT);
      } catch (IllegalArgumentException var4) {
         try {
            return UUID.fromString(
                  var0.substring(0, 8) + "-" + var0.substring(8, 12) + "-" + var0.substring(12, 16) + "-" + var0.substring(16, 20) + "-" + var0.substring(20)
               )
               .toString()
               .toLowerCase(Locale.ROOT);
         } catch (Throwable var3) {
            return null;
         }
      }
   }

   private static String unescape(String var0) {
      return var0.replace("\\\"", "\"").replace("\\\\", "\\");
   }

   private static String fetch(String var0) throws Exception {
      HttpURLConnection var1 = (HttpURLConnection)new URL(var0).openConnection();
      var1.setConnectTimeout(5000);
      var1.setReadTimeout(7000);
      var1.setRequestProperty("User-Agent", "CPGS-Portal-Skins");

      String var3;
      try {
         InputStreamReader var2 = new InputStreamReader(var1.getInputStream(), StandardCharsets.UTF_8);

         try {
            var3 = readAll(var2);
         } finally {
            var2.close();
         }
      } finally {
         var1.disconnect();
      }

      return var3;
   }

   private static String read(File var0) throws Exception {
      if (!var0.isFile()) {
         return "";
      } else {
         FileInputStream var1 = new FileInputStream(var0);

         String var2;
         try {
            var2 = readAll(new InputStreamReader(var1, StandardCharsets.UTF_8));
         } finally {
            var1.close();
         }

         return var2;
      }
   }

   private static void write(File var0, String var1) throws Exception {
      File var2 = var0.getParentFile();
      if (var2 != null) {
         var2.mkdirs();
      }

      FileOutputStream var3 = new FileOutputStream(var0);

      try {
         OutputStreamWriter var4 = new OutputStreamWriter(var3, StandardCharsets.UTF_8);

         try {
            var4.write(var1);
         } finally {
            var4.close();
         }
      } finally {
         var3.close();
      }
   }

   private static String readAll(Reader var0) throws Exception {
      BufferedReader var1 = new BufferedReader(var0);
      StringBuilder var2 = new StringBuilder();
      char[] var3 = new char[4096];

      int var4;
      while ((var4 = var1.read(var3)) != -1) {
         var2.append(var3, 0, var4);
      }

      return var2.toString();
   }

   private static File cacheFile(String var0) {
      return new File(new File(PortalSkinSettings.gameDirectory(), "portalmod"), var0);
   }

   private static UUID ownUuid() {
      try {
         Class var0 = Class.forName("net.portalmod.common.sorted.portalgun.skins.ClientSkinManager");
         Object var1 = var0.getDeclaredMethod("getInstance").invoke(null);
         Method var2 = var0.getDeclaredMethod("getOwnUUID");
         Object var3 = var2.invoke(var1);
         if (var3 instanceof Optional) {
            Optional var4 = (Optional)var3;
            if (var4.isPresent() && var4.get() instanceof UUID) {
               return (UUID)var4.get();
            }
         }
      } catch (Throwable var5) {
      }

      return null;
   }
}
