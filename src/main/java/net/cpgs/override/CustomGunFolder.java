package net.cpgs.override;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.SkinManager;

/**
 * Guns the player adds on their own. Every folder or zip inside {@code portalmod_custom_guns} uses the same layout as
 * the downloaded skin pack: a skin_catalog.json next to a models and a textures folder.
 * Unlike the skin pack folder it is never overwritten by a download.
 */
public final class CustomGunFolder {
   private static final String FOLDER = "portalmod_custom_guns";
   private static final String CATALOG = "skin_catalog.json";
   public static final String TEMPLATE_SKIN = "animated_gun_template";
   private static final String TEMPLATE_ZIP = "/animated_gun_template.zip";
   private static final String OLD_TEMPLATE_HASH = "bc028e441eccb7c3bb5c8e5c492b8a695457dbdad7cda3a383303bbd34d82b0d";
   private static final long MAX_FILE_SIZE = 32L * 1024L * 1024L;

   private CustomGunFolder() {
   }

   /** Copies the player's guns into PortalMod's skin cache. Returns true if the list of skins changed. */
   static boolean sync(Path gameDirectory, Path cache) {
      Path folder = gameDirectory.resolve(FOLDER);
      if (!Files.isDirectory(folder)) {
         return false;
      }

      JsonArray guns = new JsonArray();

      for (Path pack : list(folder)) {
         try {
            if (Files.isDirectory(pack)) {
               syncFolder(pack, cache, guns);
            } else if (pack.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
               Path extracted = Files.createTempDirectory("cpgs-custom-gun-");

               try {
                  extract(Files.newInputStream(pack), extracted);
                  syncFolder(extracted, cache, guns);
               } finally {
                  delete(extracted);
               }
            }
         } catch (IOException | RuntimeException exception) {
            log("Could not load " + pack.getFileName() + ": " + exception);
         }
      }

      try {
         return mergeCatalog(cache.resolve(CATALOG), guns);
      } catch (IOException | RuntimeException exception) {
         log("Could not add custom guns to the skin catalog: " + exception);
         return false;
      }
   }

   /** Same as {@link #sync} while the game is running. Changed models, animations and textures reload by themselves. */
   public static void syncInGame() {
      ClientSkinManager manager = ClientSkinManager.getInstance();
      if (sync(Minecraft.getInstance().gameDirectory.toPath(), manager.getSkinsFolder().toPath())) {
         try {
            Method load = SkinManager.class.getDeclaredMethod("loadSkinCatalog");
            Method upload = ClientSkinManager.class.getDeclaredMethod("uploadAllSkins", boolean.class);
            load.setAccessible(true);
            upload.setAccessible(true);
            load.invoke(manager);
            upload.invoke(manager, true);
         } catch (ReflectiveOperationException exception) {
            log("Could not reload the skin catalog: " + exception);
         }
      }
   }

   /** Saves the template that comes with the mod. An existing copy is kept, because the player may have edited it. */
   public static boolean saveTemplate() {
      Path target = Minecraft.getInstance().gameDirectory.toPath().resolve(FOLDER).resolve(TEMPLATE_SKIN);
      if (Files.isRegularFile(target.resolve(CATALOG)) && !isUneditedOldTemplate(target)) {
         return true;
      }

      InputStream template = CustomGunFolder.class.getResourceAsStream(TEMPLATE_ZIP);
      if (template == null) {
         return false;
      }

      try {
         extract(template, target);
         return true;
      } catch (IOException exception) {
         log("Could not save the template: " + exception);
         return false;
      }
   }

   /** The template of version 1.6.0 had fewer animations. Replace it if nobody changed it. */
   private static boolean isUneditedOldTemplate(Path folder) {
      try {
         byte[] model = Files.readAllBytes(folder.resolve("models").resolve(TEMPLATE_SKIN + ".bbmodel"));
         byte[] hash = MessageDigest.getInstance("SHA-256").digest(model);
         return String.format("%064x", new BigInteger(1, hash)).equals(OLD_TEMPLATE_HASH);
      } catch (IOException | NoSuchAlgorithmException exception) {
         return false;
      }
   }

   /** On Linux, Minecraft waits until the file manager is closed, so this must not run on the game's own thread. */
   public static void open() {
      java.io.File folder = Minecraft.getInstance().gameDirectory.toPath().resolve(FOLDER).toFile();
      Thread thread = new Thread(() -> Util.getPlatform().openFile(folder), "CPGS open folder");
      thread.setDaemon(true);
      thread.start();
   }

   private static void syncFolder(Path pack, Path cache, JsonArray guns) throws IOException {
      Path root = findRoot(pack);
      if (root == null) {
         log(pack.getFileName() + " has no " + CATALOG + ", skipping it");
         return;
      }

      JsonArray catalog = new JsonParser().parse(read(root.resolve(CATALOG))).getAsJsonArray();

      for (String name : Arrays.asList("models", "textures")) {
         Path source = root.resolve(name);
         if (Files.isDirectory(source)) {
            Files.createDirectories(cache.resolve(name));

            for (Path file : list(source)) {
               if (Files.isRegularFile(file)) {
                  copyIfChanged(file, cache.resolve(name).resolve(file.getFileName().toString()));
               }
            }
         }
      }

      for (JsonElement element : catalog) {
         if (element.isJsonObject() && element.getAsJsonObject().has("skin_id")) {
            guns.add(element);
         }
      }
   }

   /** The skin pack zip keeps everything inside a portalmod_skin_override folder, so look one level down as well. */
   private static Path findRoot(Path pack) {
      if (Files.isRegularFile(pack.resolve(CATALOG))) {
         return pack;
      }

      for (Path child : list(pack)) {
         if (Files.isRegularFile(child.resolve(CATALOG))) {
            return child;
         }
      }

      return null;
   }

   private static boolean mergeCatalog(Path file, JsonArray guns) throws IOException {
      if (guns.size() == 0) {
         return false;
      }

      JsonArray before = Files.isRegularFile(file) ? new JsonParser().parse(read(file)).getAsJsonArray() : new JsonArray();
      java.util.Map<String, JsonElement> merged = new java.util.LinkedHashMap<>();

      for (JsonArray source : Arrays.asList(before, guns)) {
         for (JsonElement element : source) {
            if (element.isJsonObject() && element.getAsJsonObject().has("skin_id")) {
               JsonObject skin = element.getAsJsonObject();
               merged.put(skin.get("skin_id").getAsString(), skin);
            }
         }
      }

      JsonArray after = new JsonArray();
      merged.values().forEach(after::add);
      if (after.equals(before)) {
         return false;
      }

      Files.createDirectories(file.getParent());
      Files.write(file, new GsonBuilder().setPrettyPrinting().create().toJson(after).getBytes(StandardCharsets.UTF_8));
      return true;
   }

   private static void copyIfChanged(Path source, Path target) throws IOException {
      if (!Files.isRegularFile(target)
         || Files.size(source) != Files.size(target)
         || !Arrays.equals(Files.readAllBytes(source), Files.readAllBytes(target))) {
         Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private static void extract(InputStream input, Path target) throws IOException {
      Path root = target.toAbsolutePath().normalize();

      try (ZipInputStream zip = new ZipInputStream(input)) {
         ZipEntry entry;

         while ((entry = zip.getNextEntry()) != null) {
            Path file = root.resolve(entry.getName()).normalize();
            if (!file.startsWith(root)) {
               throw new IOException("Unsafe zip entry: " + entry.getName());
            }

            if (entry.isDirectory()) {
               Files.createDirectories(file);
            } else {
               Files.createDirectories(file.getParent());
               copyLimited(zip, file);
            }
         }
      }
   }

   private static void copyLimited(InputStream input, Path file) throws IOException {
      byte[] buffer = new byte[8192];
      long total = 0L;

      try (java.io.OutputStream output = Files.newOutputStream(file)) {
         int count;

         while ((count = input.read(buffer)) != -1) {
            total += (long)count;
            if (total > MAX_FILE_SIZE) {
               throw new IOException("File is too large: " + file.getFileName());
            }

            output.write(buffer, 0, count);
         }
      }
   }

   private static List<Path> list(Path folder) {
      try (Stream<Path> files = Files.list(folder)) {
         return files.sorted().collect(Collectors.toList());
      } catch (IOException exception) {
         return new ArrayList<>();
      }
   }

   private static void delete(Path folder) throws IOException {
      List<Path> files;
      try (Stream<Path> walk = Files.walk(folder)) {
         files = walk.sorted(java.util.Comparator.reverseOrder()).collect(Collectors.toList());
      }

      for (Path file : files) {
         Files.deleteIfExists(file);
      }
   }

   private static String read(Path file) throws IOException {
      return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
   }

   private static void log(String message) {
      System.out.println("[CPGS Custom Guns] " + message);
   }
}
