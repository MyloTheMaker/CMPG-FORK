package net.cpgs.override;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.cpgs.RemoteSources;
import net.cpgs.official.OfficialSkinCatalog;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class SkinOverrideLoader {
   private static final String OVERRIDE_FOLDER = "portalmod_skin_override";
   private static final String PLAYER_API = "https://api.portalmod.net/v1/player/";
   private static final Pattern JSON_OBJECT = Pattern.compile("\\{[^{}]*\\}", 32);
   private static final Pattern SKIN_ID = Pattern.compile("\"skin_id\"\\s*:\\s*\"([^\"]+)\"");
   private static final Pattern FRAMERATE = Pattern.compile("\"framerate\"\\s*:\\s*(-?\\d+)");
   private static final Pattern OWNED_SKINS = Pattern.compile("\"skins\"\\s*:\\s*\\[(.*?)\\]", 32);
   private static final Pattern JSON_STRING = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"");
   private static final Map<String, String> OWNED_CATALOG_ENTRIES = createOwnedCatalogEntries();
   private static boolean clientTickRegistered;
   private static boolean ownedInjectionDone;
   private static boolean ownedInjectionAttemptedWithUuid;

   private SkinOverrideLoader() {
   }

   public static void init() {
      refreshOverrideFolderFromGithub();
      overrideSkinCache();
      Path cache = getGameDirectory().resolve("portalmod").resolve("cache").resolve("skins");
      CustomGunFolder.addBuiltInAnimations(cache);
      SiteSkins.applySaved(getGameDirectory(), cache);
      CustomGunFolder.sync(getGameDirectory(), cache);
      registerClientTickRetry();
   }

   public static void overrideSkinCache() {
      Path var0 = getGameDirectory();
      Path var1 = var0.resolve("portalmod_skin_override").normalize();
      Path var2 = var0.resolve("portalmod").resolve("cache").resolve("skins").normalize();
      Path var3 = null;

      try {
         try {
            if (!Files.exists(var1)) {
               Files.createDirectories(var1);
               log("Override folder created: " + var1 + ". Trying to populate it before PortalMod loads skins.");
               refreshOverrideFolderFromGithub();
            }

            if (!Files.isDirectory(var1)) {
               log("Override path is not a folder: " + var1 + ". Nothing was changed.");
               return;
            }

            if (isDirectoryEmpty(var1)) {
               log("Override folder is empty: " + var1 + ". Trying to populate it before PortalMod loads skins.");
               refreshOverrideFolderFromGithub();
               if (isDirectoryEmpty(var1)) {
                  log("Override folder is still empty: " + var1 + ". Nothing was changed.");
                  return;
               }
            }

            if (samePath(var1, var2)) {
               log("Override folder and skin cache folder point to the same location. Nothing was changed.");
               return;
            }

            Files.createDirectories(var2.getParent());
            var3 = Files.createTempDirectory(var2.getParent(), "skins-staging-");
            copyDirectoryContents(var1, var3);
            validateSkinFolder(var3);
            replaceDirectory(var2, var3);
            var3 = null;
            log("Skin cache replaced from validated staging folder. Source: " + var1 + " Target: " + var2);
            injectOwnedSkinsIntoCache(var2);
         } catch (Exception var8) {
            log("Failed to replace skin cache: " + var8.getClass().getSimpleName() + ": " + var8.getMessage());
            var8.printStackTrace(System.err);
         }
      } finally {
         deleteQuietly(var3);
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent var0) {
      OfficialSkinCatalog.clientTick(var0);
      if (var0.phase == Phase.END && !ownedInjectionDone && !ownedInjectionAttemptedWithUuid) {
         Path var1 = getGameDirectory().resolve("portalmod").resolve("cache").resolve("skins").normalize();
         if (Files.isDirectory(var1)) {
            injectOwnedSkinsIntoCache(var1);
         }
      }
   }

   private static void injectOwnedSkinsIntoCache(Path var0) {
      ownedInjectionDone = OfficialSkinCatalog.prepareCache(var0);
   }

   private static int injectCatalogEntries(Path var0, Set<String> var1) throws IOException {
      if (!Files.isRegularFile(var0)) {
         log("Skin catalog not found: " + var0);
         return 0;
      } else {
         String var2 = new String(Files.readAllBytes(var0), StandardCharsets.UTF_8);
         HashSet var3 = new HashSet();
         Matcher var4 = SKIN_ID.matcher(var2);

         while (var4.find()) {
            var3.add(var4.group(1));
         }

         ArrayList var5 = new ArrayList();

         for (Entry var7 : OWNED_CATALOG_ENTRIES.entrySet()) {
            if (var1.contains(var7.getKey()) && !var3.contains(var7.getKey())) {
               var5.add((String)var7.getValue());
            }
         }

         if (var5.isEmpty()) {
            return 0;
         } else {
            int var15 = var2.lastIndexOf(93);
            if (var15 < 0) {
               throw new IOException("skin_catalog.json is not a JSON array");
            } else {
               String var16 = var2.substring(0, var15).trim();
               String var8 = var2.substring(var15);
               StringBuilder var9 = new StringBuilder();
               var9.append(var16);
               if (!var16.endsWith("[")) {
                  var9.append(",");
               }

               for (int var10 = 0; var10 < var5.size(); var10++) {
                  var9.append(System.lineSeparator()).append((String)var5.get(var10));
                  if (var10 + 1 < var5.size()) {
                     var9.append(",");
                  }
               }

               var9.append(System.lineSeparator()).append(var8.trim()).append(System.lineSeparator());
               BufferedWriter var17 = Files.newBufferedWriter(var0, StandardCharsets.UTF_8);

               try {
                  var17.write(var9.toString());
               } catch (Throwable var14) {
                  if (var17 != null) {
                     try {
                        var17.close();
                     } catch (Throwable var13) {
                        var14.addSuppressed(var13);
                     }
                  }

                  throw var14;
               }

               if (var17 != null) {
                  var17.close();
               }

               return var5.size();
            }
         }
      }
   }

   private static Set<String> fetchOwnedSkins(String var0) throws IOException {
      return OfficialSkinCatalog.fetchOwnedSkins(var0);
   }

   private static Set<String> parseOwnedSkins(String var0) {
      HashSet var1 = new HashSet();
      Matcher var2 = OWNED_SKINS.matcher(var0);
      if (!var2.find()) {
         return var1;
      } else {
         Matcher var3 = JSON_STRING.matcher(var2.group(1));

         while (var3.find()) {
            var1.add(unescapeJsonString(var3.group(1)));
         }

         return var1;
      }
   }

   public static String getPlayerUuid() {
      String var0 = getMinecraftSessionUuid();
      if (var0 != null && !var0.trim().isEmpty()) {
         return normalizeUuid(var0);
      } else {
         for (String var2 : Arrays.asList("minecraft.uuid", "user.uuid", "uuid")) {
            String var3 = System.getProperty(var2);
            if (var3 != null && !var3.trim().isEmpty()) {
               return normalizeUuid(var3);
            }
         }

         return null;
      }
   }

   private static String getMinecraftSessionUuid() {
      try {
         Class var0 = Class.forName("net.minecraft.client.Minecraft");
         Object var1 = var0.getMethod("func_71410_x").invoke(null);
         if (var1 == null) {
            return null;
         }

         Object var2 = var0.getMethod("func_110432_I").invoke(var1);
         if (var2 == null) {
            return null;
         }

         try {
            Object var3 = var2.getClass().getMethod("func_148256_e").invoke(var2);
            if (var3 != null) {
               Method var4 = var3.getClass().getMethod("getId");
               Object var5 = var4.invoke(var3);
               if (var5 != null) {
                  return var5.toString();
               }
            }
         } catch (Throwable var7) {
         }

         try {
            Object var9 = var2.getClass().getMethod("func_148255_b").invoke(var2);
            if (var9 != null) {
               return var9.toString();
            }
         } catch (Throwable var6) {
         }
      } catch (Throwable var8) {
      }

      return null;
   }

   private static String normalizeUuid(String var0) {
      String var1 = var0.trim();

      try {
         return UUID.fromString(var1).toString();
      } catch (IllegalArgumentException var4) {
         String var2 = var1.replace("-", "");
         return var2.matches("[0-9a-fA-F]{32}")
            ? var2.substring(0, 8) + "-" + var2.substring(8, 12) + "-" + var2.substring(12, 16) + "-" + var2.substring(16, 20) + "-" + var2.substring(20)
            : var1;
      }
   }

   private static String unescapeJsonString(String var0) {
      StringBuilder var1 = new StringBuilder();

      for (int var2 = 0; var2 < var0.length(); var2++) {
         char var3 = var0.charAt(var2);
         if (var3 == '\\' && var2 + 1 < var0.length()) {
            char var4 = var0.charAt(++var2);
            if (var4 == '"' || var4 == '\\' || var4 == '/') {
               var1.append(var4);
            } else if (var4 == 'b') {
               var1.append('\b');
            } else if (var4 == 'f') {
               var1.append('\f');
            } else if (var4 == 'n') {
               var1.append('\n');
            } else if (var4 == 'r') {
               var1.append('\r');
            } else if (var4 == 't') {
               var1.append('\t');
            } else {
               var1.append(var4);
            }
         } else {
            var1.append(var3);
         }
      }

      return var1.toString();
   }

   private static void registerClientTickRetry() {
      if (!clientTickRegistered) {
         try {
            MinecraftForge.EVENT_BUS.register(SkinOverrideLoader.class);
            clientTickRegistered = true;
         } catch (Throwable var1) {
         }
      }
   }

   private static boolean refreshOverrideFolderFromGithub() {
      Path var0 = getGameDirectory();
      Path var1 = var0.resolve("portalmod_skin_override").normalize();
      Path var2 = null;

      boolean var8;
      try {
         var2 = Files.createTempDirectory("portalmod-skin-override-");
         Path var3 = var2.resolve("portalmod_skin_override.zip");
         Path var13 = var2.resolve("extracted");
         log("Downloading latest skin override ZIP from GitHub...");
         downloadFile(RemoteSources.SKIN_PACK_ZIP, var3);
         unzip(var3, var13);
         Path var5 = var13.resolve("portalmod_skin_override").normalize();
         if (!Files.isDirectory(var5)) {
            var5 = findSingleDirectory(var13).orElse(var13);
         }

         if (!Files.isDirectory(var5) || isDirectoryEmpty(var5)) {
            log("Downloaded ZIP did not contain a usable override folder. Keeping existing folder.");
            return false;
         }

         Path var14 = var2.resolve("validated_override");
         copyDirectoryContents(var5, var14);
         validateSkinFolder(var14);
         replaceDirectory(var1, var14);
         log("Downloaded skin override folder replaced: " + var1);
         var8 = true;
      } catch (Exception var12) {
         log("Failed to download skin override ZIP: " + var12.getClass().getSimpleName() + ": " + var12.getMessage());
         var12.printStackTrace(System.err);
         return false;
      } finally {
         deleteQuietly(var2);
      }

      return var8;
   }

   private static void validateSkinFolder(Path var0) throws IOException {
      Path var1 = var0.resolve("skin_catalog.json");
      if (!Files.isRegularFile(var1)) {
         throw new IOException("Missing skin_catalog.json");
      } else {
         String var2 = new String(Files.readAllBytes(var1), StandardCharsets.UTF_8);
         Matcher var3 = JSON_OBJECT.matcher(var2);
         HashSet var4 = new HashSet();
         int var5 = 0;

         while (var3.find()) {
            String var6 = var3.group();
            Matcher var7 = SKIN_ID.matcher(var6);
            if (var7.find()) {
               var4.add(var7.group(1));
               var5++;
            }

            Matcher var8 = FRAMERATE.matcher(var6);
            if (var8.find()) {
               try {
                  Integer.parseInt(var8.group(1));
               } catch (NumberFormatException var10) {
                  throw new IOException("Invalid framerate in skin_catalog.json", var10);
               }
            }
         }

         if (var5 == 0 || var4.isEmpty()) {
            throw new IOException("skin_catalog.json did not contain skin entries");
         }
      }
   }

   private static void replaceDirectory(Path var0, Path var1) throws IOException {
      Files.createDirectories(var0.getParent());
      Path var2 = Files.createTempDirectory(var0.getParent(), var0.getFileName().toString() + "-backup-");
      deleteDirectory(var2);
      boolean var3 = false;

      try {
         if (Files.exists(var0)) {
            moveDirectory(var0, var2);
            var3 = true;
         }

         moveDirectory(var1, var0);
         if (var3) {
            deleteDirectory(var2);
         }
      } catch (IOException var11) {
         if (var3 && !Files.exists(var0) && Files.exists(var2)) {
            try {
               moveDirectory(var2, var0);
            } catch (IOException var10) {
               var11.addSuppressed(var10);
            }
         }

         throw var11;
      } finally {
         deleteQuietly(var2);
      }
   }

   private static void moveDirectory(Path var0, Path var1) throws IOException {
      try {
         Files.move(var0, var1, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException var3) {
         if (!Files.isDirectory(var0)) {
            Files.move(var0, var1, StandardCopyOption.REPLACE_EXISTING);
            return;
         }

         // The temporary folder is on another drive, and Java cannot move folders with something in them there. Copied
         // next to the target first, so that a copy that fails does not leave half a folder behind.
         Path copy = Files.createTempDirectory(var1.toAbsolutePath().getParent(), var1.getFileName() + "-new-");

         try {
            copyDirectoryContents(var0, copy);
            Files.move(copy, var1, StandardCopyOption.ATOMIC_MOVE);
         } finally {
            deleteQuietly(copy);
         }

         deleteDirectory(var0);
      }
   }

   private static void downloadFile(String var0, Path var1) throws IOException {
      HttpURLConnection var2 = (HttpURLConnection)new URL(var0).openConnection();
      var2.setRequestProperty("User-Agent", "PortalModSkinOverrideLoader/1.0");
      var2.setConnectTimeout(10000);
      var2.setReadTimeout(20000);
      Files.createDirectories(var1.getParent());

      try (InputStream var3 = var2.getInputStream()) {
         Files.copy(var3, var1, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private static void unzip(Path var0, Path var1) throws IOException {
      Files.createDirectories(var1);
      Path var2 = var1.toAbsolutePath().normalize();
      ZipInputStream var3 = new ZipInputStream(Files.newInputStream(var0));

      ZipEntry var4;
      try {
         for (; (var4 = var3.getNextEntry()) != null; var3.closeEntry()) {
            Path var5 = var2.resolve(var4.getName()).normalize();
            if (!var5.startsWith(var2)) {
               throw new IOException("Unsafe ZIP entry: " + var4.getName());
            }

            if (var4.isDirectory()) {
               Files.createDirectories(var5);
            } else {
               Path var6 = var5.getParent();
               if (var6 != null) {
                  Files.createDirectories(var6);
               }

               Files.copy(var3, var5, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      } catch (Throwable var81) {
         try {
            var3.close();
         } catch (Throwable var71) {
            var81.addSuppressed(var71);
         }

         throw var81;
      }

      var3.close();
   }

   private static Optional<Path> findSingleDirectory(Path var0) throws IOException {
      Optional var3;
      try (Stream<Path> var1 = Files.list(var0)) {
         var3 = var1.filter(var0x -> Files.isDirectory(var0x)).findFirst();
      }

      return var3;
   }

   private static Path getGameDirectory() {
      try {
         Class var0 = Class.forName("net.minecraftforge.fml.loading.FMLPaths");
         Enum var1 = Enum.valueOf(var0.asSubclass(Enum.class), "GAMEDIR");
         Object var2 = var0.getMethod("get").invoke(var1);
         if (var2 instanceof Path) {
            return ((Path)var2).toAbsolutePath().normalize();
         }
      } catch (Throwable var3) {
      }

      return Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
   }

   private static boolean isDirectoryEmpty(Path var0) throws IOException {
      Stream var1 = Files.list(var0);

      boolean var2;
      try {
         var2 = !var1.findFirst().isPresent();
      } catch (Throwable var6) {
         if (var1 != null) {
            try {
               var1.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }
         }

         throw var6;
      }

      if (var1 != null) {
         var1.close();
      }

      return var2;
   }

   private static boolean samePath(Path var0, Path var1) {
      try {
         if (Files.exists(var0) && Files.exists(var1) && Files.isSameFile(var0, var1)) {
            return true;
         }
      } catch (IOException var3) {
      }

      return var0.toAbsolutePath().normalize().equals(var1.toAbsolutePath().normalize());
   }

   private static void deleteDirectory(Path var0) throws IOException {
      if (var0 != null && Files.exists(var0)) {
         ArrayList<Path> var1 = new ArrayList<>();
         Stream<Path> var2 = Files.walk(var0);

         try {
            var2.forEach(var1::add);
         } catch (Throwable var6) {
            if (var2 != null) {
               try {
                  var2.close();
               } catch (Throwable var5) {
                  var6.addSuppressed(var5);
               }
            }

            throw var6;
         }

         if (var2 != null) {
            var2.close();
         }

         var1.sort(Comparator.reverseOrder());

         for (Path var3 : var1) {
            Files.deleteIfExists(var3);
         }
      }
   }

   private static void deleteQuietly(Path var0) {
      try {
         deleteDirectory(var0);
      } catch (IOException var2) {
      }
   }

   private static void copyDirectoryContents(final Path var0, final Path var1) throws IOException {
      Files.createDirectories(var1);
      Files.walkFileTree(var0, new SimpleFileVisitor<Path>() {
         public FileVisitResult preVisitDirectory(Path var1x, BasicFileAttributes var2) throws IOException {
            Files.createDirectories(var1.resolve(var0.relativize(var1x)));
            return FileVisitResult.CONTINUE;
         }

         public FileVisitResult visitFile(Path var1x, BasicFileAttributes var2) throws IOException {
            Files.copy(var1x, var1.resolve(var0.relativize(var1x)), StandardCopyOption.REPLACE_EXISTING);
            return FileVisitResult.CONTINUE;
         }
      });
   }

   private static void log(String var0) {
      System.out.println("[PortalMod Skin Override Loader] " + var0);
   }

   private static Map<String, String> createOwnedCatalogEntries() {
      return OfficialSkinCatalog.catalogJsonEntries();
   }
}
