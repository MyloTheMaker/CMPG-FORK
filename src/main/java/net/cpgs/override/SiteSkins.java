package net.cpgs.override;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.cpgs.RemoteSources;
import net.minecraft.client.Minecraft;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/**
 * The refresh button of the skin selector. It asks the site for its approved guns and downloads what the skin pack
 * does not have yet, while the game is running. The result is kept, so those guns are still there after a restart even
 * if the skin pack on GitHub has not caught up. It follows the same rules as tools/sync_skins.py.
 */
public final class SiteSkins {
   private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_\\-]{1,128}");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int PAGE = 500;
   private static final int MAX_FILE = 16 * 1024 * 1024;
   private static final String CATALOG = "skin_catalog.json";
   private static final String STATE = "state.json";
   private static volatile boolean running;
   private static volatile String status = "";
   private static volatile long statusUntil;
   private static volatile int version;

   private SiteSkins() {
   }

   /** Goes up every time the list of guns was refreshed. */
   public static int version() {
      return version;
   }

   public static boolean isRunning() {
      return running;
   }

   /** What to show in the skin selector, or an empty text. */
   public static String status() {
      return running || System.currentTimeMillis() < statusUntil ? status : "";
   }

   public static void refresh() {
      if (running) {
         return;
      }

      running = true;
      status = "Looking for new guns...";
      Path cache = ClientSkinManager.getInstance().getSkinsFolder().toPath();
      Path game = Minecraft.getInstance().gameDirectory.toPath();
      Thread thread = new Thread(() -> {
         String result;

         try {
            int changed = download(game, cache);
            result = changed == 0 ? "All guns are up to date" : changed == 1 ? "1 new or changed gun" : changed + " new or changed guns";
         } catch (IOException | RuntimeException exception) {
            log("Could not refresh the guns: " + exception);
            result = "Could not reach the gun site, try again later";
         }

         String message = result;
         Minecraft.getInstance().execute(() -> {
            try {
               applySaved(game, cache);
               CustomGunFolder.sync(game, cache);
               CustomGunFolder.reloadCatalog();
            } catch (RuntimeException exception) {
               log("Could not reload the guns: " + exception);
            }

            status = message;
            statusUntil = System.currentTimeMillis() + 6000L;
            running = false;
            version++;
         });
      }, "CPGS refresh");
      thread.setDaemon(true);
      thread.start();
   }

   private static Path folder(Path game) {
      return game.resolve("portalmod").resolve("cache").resolve("cpgs_site");
   }

   private static JsonObject pack(Path game) {
      return readObject(game.resolve("portalmod_skin_override").resolve("site_sync.json"));
   }

   /** Downloads everything that is new. Returns the number of guns that were added, changed or removed. */
   private static int download(Path game, Path cache) throws IOException {
      Path folder = folder(game);
      JsonObject pack = pack(game);
      JsonObject packFiles = object(pack, "files");
      JsonObject saved = object(readObject(folder.resolve(STATE)), "files");
      Map<String, JsonObject> skins = new LinkedHashMap<>();
      Set<String> seen = new HashSet<>();

      for (int skip = 0; ; skip += PAGE) {
         JsonArray page = new JsonParser()
            .parse(new String(get(RemoteSources.SITE_SKINS + "?sort=-created_date&limit=" + PAGE + "&skip=" + skip), StandardCharsets.UTF_8))
            .getAsJsonArray();
         boolean fresh = false;

         for (JsonElement element : page) {
            JsonObject skin = element.getAsJsonObject();
            fresh |= seen.add(text(skin, "id"));
            String id = text(skin, "skin_id");
            if ("approved".equals(text(skin, "status")) && SAFE_ID.matcher(id).matches() && !text(skin, "texture_url").isEmpty()) {
               skins.putIfAbsent(id, skin);
            }
         }

         if (page.size() < PAGE || !fresh) {
            break;
         }
      }

      if (skins.isEmpty()) {
         throw new IOException("the site returned no guns");
      }

      Map<String, JsonElement> shown = byId(readArray(cache.resolve(CATALOG)));
      Map<String, JsonElement> packed = byId(readArray(game.resolve("portalmod_skin_override").resolve(CATALOG)));
      JsonArray catalog = new JsonArray();
      JsonObject files = new JsonObject();
      int changed = 0;
      int done = 0;

      for (Map.Entry<String, JsonObject> entry : skins.entrySet()) {
         String id = entry.getKey();
         JsonObject skin = entry.getValue();
         status = "Checking guns " + ++done + " of " + skins.size();
         int framerate = skin.has("framerate") && skin.get("framerate").isJsonPrimitive() ? (int)Double.parseDouble(skin.get("framerate").getAsString()) : 0;
         Map<String, String> wanted = new LinkedHashMap<>();
         JsonObject gun = new JsonObject();
         gun.addProperty("skin_id", id);
         gun.addProperty("name", text(skin, "name").isEmpty() ? id : text(skin, "name"));
         gun.addProperty("description", text(skin, "description"));
         gun.addProperty("framerate", framerate);
         gun.addProperty("tintable", skin.has("tintable") && skin.get("tintable").isJsonPrimitive() && skin.get("tintable").getAsBoolean());
         gun.addProperty("texture", "textures/" + id + (framerate > 0 ? "_anim" : "") + ".png");
         wanted.put(gun.get("texture").getAsString(), text(skin, "texture_url"));
         if (!text(skin, "model_url").isEmpty()) {
            String model = text(skin, "model_skin_id").isEmpty() ? id : text(skin, "model_skin_id");
            if (!SAFE_ID.matcher(model).matches()) {
               continue;
            }

            gun.addProperty("model", "models/" + model + ".bbmodel");
            gun.addProperty("animations", "models/" + model + "_animations.json");
            wanted.put("models/" + model + ".bbmodel", text(skin, "model_url"));
         }

         boolean newFiles = false;
         boolean own = false;

         try {
            for (Map.Entry<String, String> file : wanted.entrySet()) {
               String path = file.getKey();
               String url = file.getValue();
               Path target = folder.resolve(path);
               if (files.has(path)) {
                  own = true;
               } else if (url.equals(text(object(saved, path), "url")) && Files.isRegularFile(target)) {
                  if (!url.equals(text(packFiles, path))) {
                     files.add(path, saved.get(path));
                     own = true;
                  }
               } else if (!url.equals(text(packFiles, path)) && (packFiles.has(path) || packFiles.size() > 0 || !Files.isRegularFile(cache.resolve(path)))) {
                  byte[] data = get(url);
                  check(path, data);
                  Files.createDirectories(target.getParent());
                  Path temporary = target.resolveSibling(target.getFileName() + ".part");
                  Files.write(temporary, data);
                  Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                  JsonObject state = new JsonObject();
                  state.addProperty("url", url);
                  state.addProperty("pack", text(packFiles, path));
                  files.add(path, state);
                  own = newFiles = true;
               }
            }
         } catch (IOException | RuntimeException exception) {
            log("Could not download " + id + ": " + exception);
            continue;
         }

         if (own || !gun.equals(packed.get(id)) && packed.size() > 0 && !sameGun(gun, packed.get(id))) {
            catalog.add(gun);
         }

         if (newFiles || !shown.containsKey(id)) {
            changed++;
         }
      }

      JsonArray removed = new JsonArray();

      for (JsonElement id : array(pack, "skins")) {
         if (!skins.containsKey(id.getAsString())) {
            removed.add(id);
            if (shown.containsKey(id.getAsString())) {
               changed++;
            }
         }
      }

      JsonObject state = new JsonObject();
      state.add("files", files);
      state.add("removed", removed);
      Files.createDirectories(folder);
      write(folder.resolve(CATALOG), catalog);
      write(folder.resolve(STATE), state);
      return changed;
   }

   /** The pack can hold extra fields, so only the ones the site knows are compared. */
   private static boolean sameGun(JsonObject gun, JsonElement other) {
      if (other == null || !other.isJsonObject()) {
         return false;
      }

      for (Map.Entry<String, JsonElement> field : gun.entrySet()) {
         if (!field.getValue().equals(other.getAsJsonObject().get(field.getKey()))) {
            return false;
         }
      }

      return true;
   }

   /** Puts the downloaded guns into PortalMod's skin cache. Guns the skin pack has a newer version of are left out. */
   static void applySaved(Path game, Path cache) {
      Path folder = folder(game);
      if (!Files.isRegularFile(folder.resolve(STATE)) || !Files.isRegularFile(cache.resolve(CATALOG))) {
         return;
      }

      try {
         JsonObject state = readObject(folder.resolve(STATE));
         JsonObject files = object(state, "files");
         JsonObject packFiles = object(pack(game), "files");
         JsonArray guns = new JsonArray();

         for (JsonElement element : readArray(folder.resolve(CATALOG))) {
            JsonObject gun = element.getAsJsonObject();
            boolean current = true;

            for (String field : new String[]{"texture", "model"}) {
               String path = text(gun, field);
               if (files.has(path)) {
                  JsonObject file = files.getAsJsonObject(path);
                  String now = text(packFiles, path);
                  current &= Files.isRegularFile(folder.resolve(path)) && (now.equals(text(file, "pack")) || now.equals(text(file, "url")));
               }
            }

            if (current) {
               for (String field : new String[]{"texture", "model"}) {
                  String path = text(gun, field);
                  if (files.has(path)) {
                     CustomGunFolder.copyIfChanged(folder.resolve(path), cache.resolve(path));
                  }
               }

               guns.add(gun);
            }
         }

         Set<String> removed = new HashSet<>();
         Set<String> packed = new HashSet<>();
         array(pack(game), "skins").forEach(id -> packed.add(id.getAsString()));
         array(state, "removed").forEach(id -> {
            if (packed.contains(id.getAsString())) {
               removed.add(id.getAsString());
            }
         });
         if (!removed.isEmpty()) {
            JsonArray kept = new JsonArray();

            for (JsonElement element : readArray(cache.resolve(CATALOG))) {
               if (!element.isJsonObject() || !removed.contains(text(element.getAsJsonObject(), "skin_id"))) {
                  kept.add(element);
               }
            }

            write(cache.resolve(CATALOG), kept);
         }

         CustomGunFolder.mergeCatalog(cache.resolve(CATALOG), guns);
      } catch (IOException | RuntimeException exception) {
         log("Could not add the guns from the site: " + exception);
      }
   }

   private static void check(String path, byte[] data) throws IOException {
      if (path.endsWith(".png")) {
         if (data.length < 8 || data[0] != -119 || data[1] != 80 || data[2] != 78 || data[3] != 71) {
            throw new IOException("not a PNG");
         }
      } else if (!new JsonParser().parse(new String(data, StandardCharsets.UTF_8)).isJsonObject()) {
         throw new IOException("not a Blockbench model");
      }
   }

   private static byte[] get(String address) throws IOException {
      URL url = new URL(address);
      if (!"https".equals(url.getProtocol())) {
         throw new IOException("not an https address");
      }

      HttpURLConnection connection = (HttpURLConnection)url.openConnection();
      connection.setRequestProperty("User-Agent", "CMPG-FORK skin refresh");
      connection.setConnectTimeout(10000);
      connection.setReadTimeout(20000);

      try (InputStream input = connection.getInputStream()) {
         ByteArrayOutputStream output = new ByteArrayOutputStream();
         byte[] buffer = new byte[16384];
         int count;

         while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
            if (output.size() > MAX_FILE) {
               throw new IOException("file is too large");
            }
         }

         return output.toByteArray();
      }
   }

   private static Map<String, JsonElement> byId(JsonArray catalog) {
      Map<String, JsonElement> result = new HashMap<>();

      for (JsonElement element : catalog) {
         if (element.isJsonObject()) {
            result.put(text(element.getAsJsonObject(), "skin_id"), element);
         }
      }

      return result;
   }

   private static JsonElement parse(Path file) {
      try {
         return Files.isRegularFile(file) ? new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)) : null;
      } catch (IOException | RuntimeException exception) {
         return null;
      }
   }

   private static JsonObject readObject(Path file) {
      JsonElement json = parse(file);
      return json != null && json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
   }

   private static JsonArray readArray(Path file) {
      JsonElement json = parse(file);
      return json != null && json.isJsonArray() ? json.getAsJsonArray() : new JsonArray();
   }

   private static JsonObject object(JsonObject json, String name) {
      JsonElement element = json.get(name);
      return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
   }

   private static JsonArray array(JsonObject json, String name) {
      JsonElement element = json.get(name);
      return element != null && element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
   }

   private static String text(JsonObject json, String name) {
      JsonElement element = json.get(name);
      return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
   }

   private static void write(Path file, JsonElement json) throws IOException {
      Files.write(file, GSON.toJson(json).getBytes(StandardCharsets.UTF_8));
   }

   private static void log(String message) {
      System.out.println("[CPGS Site] " + message);
   }
}
