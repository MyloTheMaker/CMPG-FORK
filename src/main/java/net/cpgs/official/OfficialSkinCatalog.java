package net.cpgs.official;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import net.cpgs.override.SkinOverrideLoader;

public final class OfficialSkinCatalog {
   private static final String API = "https://api.portalmod.net/v1/";
   private static final String CDN = "https://cdn.portalmod.net/skins/";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
   private static volatile Map<String, JsonObject> skins;
   private static final Map<UUID, Set<String>> owned = new ConcurrentHashMap<>();
   private static final Set<UUID> attempted = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final Set<String> textureAttempts = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final Map<Object, Map<String, Object>> installed = Collections.synchronizedMap(new WeakHashMap<>());
   private static final Set<Object> uploadPending = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final ExecutorService downloads = Executors.newFixedThreadPool(2, new ThreadFactory() {
      @Override
      public Thread newThread(Runnable var1) {
         Thread var2 = new Thread(var1, "CPGS official skin textures");
         var2.setDaemon(true);
         return var2;
      }
   });
   static OfficialSkinCatalog.Transport transport = new OfficialSkinCatalog.Transport() {
      @Override
      public byte[] read(String var1, int var2) throws IOException {
         HttpURLConnection var3 = (HttpURLConnection)new URL(var1).openConnection();
         var3.setConnectTimeout(5000);
         var3.setReadTimeout(7000);
         var3.setRequestProperty("Accept", "application/json,image/png,*/*");
         var3.setRequestProperty("User-Agent", "Customizable-PortalGun-Skins/1.5.0");

         byte[] var6;
         try {
            int var4 = var3.getResponseCode();
            if (var4 < 200 || var4 >= 300) {
               throw new IOException("HTTP " + var4);
            }

            InputStream var5 = var3.getInputStream();

            try {
               var6 = OfficialSkinCatalog.readLimited(var5, var2);
            } catch (Throwable var14) {
               if (var5 != null) {
                  try {
                     var5.close();
                  } catch (Throwable var13) {
                     var14.addSuppressed(var13);
                  }
               }

               throw var14;
            }

            if (var5 != null) {
               var5.close();
            }
         } finally {
            var3.disconnect();
         }

         return var6;
      }
   };

   private OfficialSkinCatalog() {
   }

   public static synchronized void initialize() {
      if (skins == null) {
         LinkedHashMap var0 = new LinkedHashMap();

         try {
            InputStream var1 = OfficialSkinCatalog.class.getResourceAsStream("/official_skins_seed.json");

            try {
               if (var1 != null) {
                  var0.putAll(parseCatalog(new String(readLimited(var1, 4194304), StandardCharsets.UTF_8)));
               }
            } catch (Throwable var8) {
               if (var1 != null) {
                  try {
                     var1.close();
                  } catch (Throwable var7) {
                     var8.addSuppressed(var7);
                  }
               }

               throw var8;
            }

            if (var1 != null) {
               var1.close();
            }
         } catch (Exception var9) {
            log("Could not load bundled metadata", var9);
         }

         Path var10 = gameDirectory().resolve("portalmod/official_skin_catalog_cache.json");

         try {
            if (Files.isRegularFile(var10)) {
               var0.putAll(parseCatalog(read(var10)));
            }
         } catch (Exception var6) {
            log("Ignoring invalid official metadata cache", var6);
         }

         try {
            Map var2 = parseCatalog(new String(transport.read("https://api.portalmod.net/v1/skins", 4194304), StandardCharsets.UTF_8));
            var0.putAll(var2);

            try {
               write(var10, GSON.toJson(var0.values()));
            } catch (IOException var4) {
               log("Could not save official metadata cache", var4);
            }
         } catch (Exception var51) {
            log("Official catalog unavailable; using cached metadata", var51);
         }

         skins = Collections.unmodifiableMap(var0);
      }
   }

   static Map<String, JsonObject> parseCatalog(String var0) throws IOException {
      try {
         JsonElement var1 = new JsonParser().parse(var0);
         if (!var1.isJsonArray()) {
            throw new IOException("Catalog must be an array");
         } else {
            LinkedHashMap var2 = new LinkedHashMap();

            for (JsonElement var4 : var1.getAsJsonArray()) {
               if (!var4.isJsonObject()) {
                  throw new IOException("Invalid skin entry");
               }

               JsonObject var5 = var4.getAsJsonObject();
               String var6 = var5.get("skin_id").getAsString();
               if (!var6.matches("[a-zA-Z0-9_-]{1,128}")) {
                  throw new IOException("Invalid skin ID");
               }

               if (var5.has("name") && var5.has("framerate") && var5.has("tintable")) {
                  int var7 = var5.get("framerate").getAsInt();
                  if (var7 >= 0 && var7 <= 1000) {
                     var5.get("name").getAsString();
                     var5.get("tintable").getAsBoolean();
                     if (var2.put(var6, var5) != null) {
                        throw new IOException("Duplicate official skin ID");
                     }
                     continue;
                  }

                  throw new IOException("Invalid animation rate");
               }

               throw new IOException("Incomplete skin metadata");
            }

            if (!var2.isEmpty() && var2.containsKey("default")) {
               return var2;
            } else {
               throw new IOException("Incomplete official catalog");
            }
         }
      } catch (RuntimeException var81) {
         throw new IOException("Invalid official catalog", var81);
      }
   }

   public static Map<String, String> catalogJsonEntries() {
      initialize();
      LinkedHashMap var0 = new LinkedHashMap();

      for (Entry var2 : skins.entrySet()) {
         var0.put((String)var2.getKey(), GSON.toJson((JsonElement)var2.getValue()));
      }

      return Collections.unmodifiableMap(var0);
   }

   public static Set<String> fetchOwnedSkins(String var0) throws IOException {
      initialize();
      UUID var1 = normalizeUuid(var0);
      synchronized (owned) {
         if (attempted.contains(var1)) {
            return ownership(var1);
         } else {
            attempted.add(var1);

            Set var10000;
            try {
               JsonObject var3 = new JsonParser()
                  .parse(new String(transport.read("https://api.portalmod.net/v1/player/" + var1, 1048576), StandardCharsets.UTF_8))
                  .getAsJsonObject();
               Set var10 = parseOwned(var3.get("skins"));
               owned.put(var1, var10);

               try {
                  write(ownershipFile(var1), GSON.toJson(var10));
               } catch (IOException var81) {
                  log("Could not save owned-skin cache", var81);
               }

               var10000 = var10;
            } catch (Exception var9) {
               Set var4 = ownership(var1);
               log("Ownership lookup unavailable for " + var1 + "; using that player's cached ownership", var9);
               return var4;
            }

            return var10000;
         }
      }
   }

   static Set<String> parseOwned(JsonElement var0) throws IOException {
      if (var0 != null && var0.isJsonArray()) {
         LinkedHashSet var1 = new LinkedHashSet();

         for (JsonElement var3 : var0.getAsJsonArray()) {
            if (!var3.isJsonPrimitive() || !var3.getAsJsonPrimitive().isString()) {
               throw new IOException("Invalid owned skin ID");
            }

            var1.add(var3.getAsString());
         }

         return Collections.unmodifiableSet(var1);
      } else {
         throw new IOException("Missing owned-skins array");
      }
   }

   private static Set<String> ownership(UUID var0) {
      if (var0 == null) {
         return Collections.emptySet();
      } else {
         Set var1 = owned.get(var0);
         if (var1 != null) {
            return var1;
         } else {
            synchronized (owned) {
               var1 = owned.get(var0);
               if (var1 != null) {
                  return var1;
               } else {
                  try {
                     var1 = parseOwned(new JsonParser().parse(read(ownershipFile(var0))));
                  } catch (Exception var5) {
                     var1 = Collections.emptySet();
                  }

                  owned.put(var0, var1);
                  return var1;
               }
            }
         }
      }
   }

   private static Path ownershipFile(UUID var0) {
      return gameDirectory().resolve("portalmod/official_skin_ownership/" + var0 + ".json");
   }

   public static boolean prepareCache(Path var0) {
      initialize();
      UUID var1 = localUuid();
      if (var1 == null) {
         return false;
      } else {
         try {
            Set<String> var2 = fetchOwnedSkins(var1.toString());
            Path var3 = var0.resolve("skin_catalog.json");
            if (!Files.isRegularFile(var3)) {
               return false;
            } else {
               JsonArray var4 = new JsonParser().parse(read(var3)).getAsJsonArray();
               JsonArray var5 = mergeCatalog(var4, var2);

               for (String var7 : var2) {
                  JsonObject var8 = skins.get(var7);
                  if (var8 != null) {
                     ensureTexture(var8, var0);
                  }
               }

               write(var3, GSON.toJson(var5));
               System.out.println("[CPGS Official Skins] Dynamic catalog ready; " + var2.size() + " available official skin IDs.");
               return true;
            }
         } catch (Exception var91) {
            log("Could not prepare official skin cache", var91);
            return true;
         }
      }
   }

   static JsonArray mergeCatalog(JsonArray var0, Set<String> var1) {
      initialize();
      JsonArray var2 = new JsonArray();
      HashSet var3 = new HashSet();

      for (JsonElement var5 : var0) {
         if (var5.isJsonObject() && var5.getAsJsonObject().has("skin_id")) {
            String var6 = var5.getAsJsonObject().get("skin_id").getAsString();
            if (var3.add(var6)) {
               JsonObject var7 = skins.get(var6);
               if (var7 == null) {
                  var2.add(var5);
               } else if ("default".equals(var6) || var1.contains(var6)) {
                  var2.add(var7);
               }
            }
         }
      }

      for (Entry var9 : skins.entrySet()) {
         if (!var3.contains(var9.getKey()) && ("default".equals(var9.getKey()) || var1.contains(var9.getKey()))) {
            var2.add((JsonElement)var9.getValue());
         }
      }

      return var2;
   }

   public static Set<String> selectableIds(Object var0, UUID var1) {
      initialize();
      if (var1 == null) {
         var1 = ownUuid(var0);
      }

      Set var2 = ownership(var1);
      LinkedHashSet var3 = new LinkedHashSet();
      var3.add("default");

      try {
         Map var4 = (Map)var0.getClass().getMethod("getSkinCatalog").invoke(var0);

         for (Object var6 : var4.keySet()) {
            String var7 = String.valueOf(var6);
            if (!skins.containsKey(var7) || var2.contains(var7)) {
               var3.add(var7);
            }
         }
      } catch (Exception var81) {
         log("Could not read selectable skins", var81);
      }

      return var3;
   }

   public static void ensureOwnedCatalog(Object var0) {
      initialize();
      if (var0 != null) {
         UUID var1 = ownUuid(var0);
         if (var1 != null) {
            try {
               Field var2 = findField(var0.getClass(), "skinCatalog");
               var2.setAccessible(true);
               Map var3 = (Map)var2.get(var0);
               Class var4 = Class.forName("net.portalmod.common.sorted.portalgun.skins.PortalGunSkin");
               synchronized (installed) {
                  Map<String, Object> var6 = installed.get(var0);
                  if (var6 == null) {
                     var6 = new HashMap<>();
                     installed.put(var0, var6);
                  }

                  for (String var8 : ownership(var1)) {
                     JsonObject var9 = skins.get(var8);
                     if (var9 != null && !"default".equals(var8)) {
                        Object var10 = var3.get(var8);
                        if (var10 == null || var10 != var6.get(var8)) {
                           Object var11 = GSON.fromJson(var9, var4);
                           var3.put(var8, var11);
                           var6.put(var8, var11);
                           uploadPending.add(var0);
                        }
                     }
                  }
               }
            } catch (Exception var141) {
               log("Could not install owned official skin metadata", var141);
            }
         }
      }
   }

   public static void clientTick(Object var0) {
      try {
         if (!"END".equals(String.valueOf(var0.getClass().getField("phase").get(var0)))) {
            return;
         }

         for (Object var2 : new ArrayList<>(uploadPending)) {
            Method var3 = findMethod(var2.getClass(), "uploadAllSkins", boolean.class);
            var3.setAccessible(true);
            var3.invoke(var2, true);
            uploadPending.remove(var2);
         }
      } catch (Exception var4) {
      }
   }

   public static Map<String, Object> renderOnlySkins(Class<?> var0) {
      initialize();
      HashMap var1 = new HashMap();

      try {
         Constructor var2 = var0.getDeclaredConstructor(String.class, String.class, String.class, int.class, boolean.class);
         var2.setAccessible(true);

         for (Entry var4 : skins.entrySet()) {
            if (!"default".equals(var4.getKey())) {
               JsonObject var5 = (JsonObject)var4.getValue();
               var1.put(
                  (String)var4.getKey(),
                  var2.newInstance(
                     var4.getKey(), text(var5, "name"), text(var5, "description"), var5.get("framerate").getAsInt(), var5.get("tintable").getAsBoolean()
                  )
               );
            }
         }
      } catch (Exception var61) {
         log("Could not create relay metadata", var61);
      }

      return Collections.unmodifiableMap(var1);
   }

   public static void requestTexture(final String var0, final File var1) {
      initialize();
      final JsonObject var2 = skins.get(var0);
      if (var2 != null && var1 != null && textureAttempts.add(var1.getAbsolutePath() + "/" + var0)) {
         downloads.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  OfficialSkinCatalog.ensureTexture(var2, var1.toPath());
               } catch (Exception var2x) {
                  OfficialSkinCatalog.log("Could not download skin texture " + var0, var2x);
               }
            }
         });
      }
   }

   private static void ensureTexture(JsonObject var0, Path var1) throws Exception {
      String var2 = var0.get("skin_id").getAsString();
      if (!"default".equals(var2)) {
         boolean var3 = var0.get("framerate").getAsInt() > 0;
         String var4 = var2 + (var3 ? "_anim" : "") + ".png";
         String var5 = text(var0, var3 ? "checksum_anim" : "checksum");
         Path var6 = var1.resolve("textures").resolve(var4);
         if (!Files.isRegularFile(var6) || !var5.isEmpty() && !checksumMatches(Files.readAllBytes(var6), var5)) {
            try {
               byte[] var7 = transport.read("https://cdn.portalmod.net/skins/" + var4, 16777216);
               if (var7.length < 8 || var7[0] != -119 || var7[1] != 80 || var7[2] != 78 || var7[3] != 71) {
                  throw new IOException("Invalid PNG");
               }

               if (!var5.isEmpty() && !checksumMatches(var7, var5)) {
                  throw new IOException("Texture checksum mismatch");
               }

               writeBytes(var6, var7);
            } catch (Exception var81) {
               log("Official texture unavailable: " + var4, var81);
            }
         }
      }
   }

   private static boolean checksumMatches(byte[] var0, String var1) throws Exception {
      StringBuilder var2 = new StringBuilder();

      for (byte var6 : MessageDigest.getInstance("MD5").digest(var0)) {
         var2.append(String.format(Locale.ROOT, "%02x", var6 & 255));
      }

      return var2.toString().equalsIgnoreCase(var1);
   }

   private static UUID ownUuid(Object var0) {
      try {
         Object var1 = var0.getClass().getMethod("getOwnUUID").invoke(var0);
         if (var1 instanceof Optional && ((Optional)var1).isPresent()) {
            return (UUID)((Optional)var1).get();
         }
      } catch (Exception var2) {
      }

      return null;
   }

   private static UUID localUuid() {
      try {
         String var2 = SkinOverrideLoader.getPlayerUuid();
         return var2 == null ? null : normalizeUuid(var2);
      } catch (Exception var1) {
         return null;
      }
   }

   private static UUID normalizeUuid(String var0) {
      String var1 = var0.trim();
      if (var1.matches("[0-9a-fA-F]{32}")) {
         var1 = var1.substring(0, 8) + "-" + var1.substring(8, 12) + "-" + var1.substring(12, 16) + "-" + var1.substring(16, 20) + "-" + var1.substring(20);
      }

      return UUID.fromString(var1);
   }

   private static Path gameDirectory() {
      try {
         Class var0 = Class.forName("net.minecraftforge.fml.loading.FMLPaths");
         Object var1 = var0.getField("GAMEDIR").get(null);
         return ((Path)var0.getMethod("get").invoke(var1)).toAbsolutePath().normalize();
      } catch (Exception var21) {
         return Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
      }
   }

   private static Field findField(Class<?> var0, String var1) throws NoSuchFieldException {
      while (var0 != null) {
         try {
            return var0.getDeclaredField(var1);
         } catch (NoSuchFieldException var3) {
            var0 = var0.getSuperclass();
         }
      }

      throw new NoSuchFieldException(var1);
   }

   private static Method findMethod(Class<?> var0, String var1, Class<?>... var2) throws NoSuchMethodException {
      while (var0 != null) {
         try {
            return var0.getDeclaredMethod(var1, var2);
         } catch (NoSuchMethodException var4) {
            var0 = var0.getSuperclass();
         }
      }

      throw new NoSuchMethodException(var1);
   }

   private static String text(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && !var2.isJsonNull() ? var2.getAsString() : "";
   }

   private static String read(Path var0) throws IOException {
      return new String(Files.readAllBytes(var0), StandardCharsets.UTF_8);
   }

   private static void write(Path var0, String var1) throws IOException {
      writeBytes(var0, var1.getBytes(StandardCharsets.UTF_8));
   }

   private static void writeBytes(Path var0, byte[] var1) throws IOException {
      Files.createDirectories(var0.getParent());
      Path var2 = Files.createTempFile(var0.getParent(), ".official-skin-", ".tmp");

      try {
         Files.write(var2, var1);

         try {
            Files.move(var2, var0, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException var7) {
            Files.move(var2, var0, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(var2);
      }
   }

   private static byte[] readLimited(InputStream var0, int var1) throws IOException {
      ByteArrayOutputStream var2 = new ByteArrayOutputStream();
      byte[] var3 = new byte[8192];

      int var4;
      while ((var4 = var0.read(var3)) != -1) {
         if (var2.size() + var4 > var1) {
            throw new IOException("Response too large");
         }

         var2.write(var3, 0, var4);
      }

      return var2.toByteArray();
   }

   private static void log(String var0, Exception var1) {
      System.err.println("[CPGS Official Skins] " + var0 + ": " + var1.getMessage());
   }

   interface Transport {
      byte[] read(String var1, int var2) throws IOException;
   }
}
