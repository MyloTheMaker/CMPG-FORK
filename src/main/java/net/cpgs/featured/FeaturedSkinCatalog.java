package net.cpgs.featured;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cpgs.RemoteSources;

public final class FeaturedSkinCatalog {
   private static final Pattern STRING_PATTERN = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"");
   private static final Set<String> FEATURED_IDS = new LinkedHashSet<>();
   private static volatile boolean loaded;
   private static volatile boolean refreshing;
   private static volatile long version;

   private FeaturedSkinCatalog() {
   }

   public static void ensureLoaded() {
      if (!loaded) {
         synchronized (FeaturedSkinCatalog.class) {
            if (!loaded) {
               loaded = true;
               loadCache();
               refreshInBackground();
            }
         }
      }
   }

   public static boolean isFeatured(String var0) {
      ensureLoaded();
      if (var0 == null) {
         return false;
      } else {
         synchronized (FeaturedSkinCatalog.class) {
            return FEATURED_IDS.contains(var0);
         }
      }
   }

   public static Set<String> ids() {
      ensureLoaded();
      synchronized (FeaturedSkinCatalog.class) {
         return Collections.unmodifiableSet(new LinkedHashSet<>(FEATURED_IDS));
      }
   }

   public static long version() {
      ensureLoaded();
      return version;
   }

   private static void refreshInBackground() {
      if (!refreshing) {
         refreshing = true;
         Thread var0 = new Thread(new Runnable() {
            @Override
            public void run() {
               try {
                  String var1 = FeaturedSkinCatalog.fetch(RemoteSources.FEATURED);
                  Set var2 = FeaturedSkinCatalog.parse(var1);
                  synchronized (FeaturedSkinCatalog.class) {
                     FeaturedSkinCatalog.FEATURED_IDS.clear();
                     FeaturedSkinCatalog.FEATURED_IDS.addAll(var2);
                     ++FeaturedSkinCatalog.version;
                  }

                  FeaturedSkinCatalog.write(FeaturedSkinCatalog.cacheFile(), var1);
               } catch (Throwable var10) {
               } finally {
                  FeaturedSkinCatalog.refreshing = false;
               }
            }
         }, "CPGS Featured Skins");
         var0.setDaemon(true);
         var0.start();
      }
   }

   private static Set<String> parse(String var0) throws Exception {
      if (var0 == null) {
         throw new Exception("Missing featured skin list");
      } else {
         String var1 = var0.trim();
         if (var1.startsWith("[") && var1.endsWith("]")) {
            LinkedHashSet var2 = new LinkedHashSet();
            Matcher var3 = STRING_PATTERN.matcher(var1);

            while (var3.find()) {
               String var4 = unescape(var3.group(1)).trim();
               if (!var4.isEmpty()) {
                  var2.add(var4);
               }
            }

            return var2;
         } else {
            throw new Exception("Featured skin list is not a JSON array");
         }
      }
   }

   private static String fetch(String var0) throws Exception {
      HttpURLConnection var1 = (HttpURLConnection)new URL(var0).openConnection();
      var1.setConnectTimeout(5000);
      var1.setReadTimeout(10000);
      var1.setUseCaches(false);
      var1.setRequestProperty("Accept", "application/json,text/plain,*/*");
      var1.setRequestProperty("User-Agent", "Customizable-PortalGun-Skins/1.5.0");

      String var7;
      try {
         int var2 = var1.getResponseCode();
         if (var2 < 200 || var2 >= 300) {
            throw new Exception("Featured skin request returned HTTP " + var2);
         }

         BufferedReader var3 = new BufferedReader(new InputStreamReader(var1.getInputStream(), StandardCharsets.UTF_8));

         try {
            StringBuilder var4 = new StringBuilder();
            char[] var5 = new char[2048];

            int var6;
            while ((var6 = var3.read(var5)) >= 0) {
               var4.append(var5, 0, var6);
            }

            var7 = var4.toString();
         } finally {
            var3.close();
         }
      } finally {
         var1.disconnect();
      }

      return var7;
   }

   private static void loadCache() {
      File var0 = cacheFile();
      if (var0.isFile()) {
         try {
            BufferedReader var1 = new BufferedReader(new InputStreamReader(new FileInputStream(var0), StandardCharsets.UTF_8));
            StringBuilder var2 = new StringBuilder();

            try {
               char[] var3 = new char[2048];

               int var4;
               while ((var4 = var1.read(var3)) >= 0) {
                  var2.append(var3, 0, var4);
               }
            } finally {
               var1.close();
            }

            Set var131 = parse(var2.toString());
            synchronized (FeaturedSkinCatalog.class) {
               FEATURED_IDS.clear();
               FEATURED_IDS.addAll(var131);
               version++;
            }
         } catch (Throwable var12) {
         }
      }
   }

   private static void write(File var0, String var1) throws Exception {
      File var2 = var0.getParentFile();
      if (var2 != null) {
         var2.mkdirs();
      }

      BufferedWriter var3 = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(var0), StandardCharsets.UTF_8));

      try {
         var3.write(var1);
      } finally {
         var3.close();
      }
   }

   private static File cacheFile() {
      return new File(new File(System.getProperty("user.dir", "."), "portalmod"), "featured_skins_cache.json");
   }

   private static String unescape(String var0) {
      return var0.replace("\\\"", "\"").replace("\\\\", "\\");
   }
}
