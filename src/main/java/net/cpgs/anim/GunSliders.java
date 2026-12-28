package net.cpgs.anim;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;

/**
 * Values between 0 and 1 the player sets next to the toggle wheel, such as the colour of a lamp. A gun has one for every
 * "q.slider_some_name" in its formulas. They are saved for every gun, and other players are told about them.
 */
public final class GunSliders {
   public static final int MOST = 8;
   private static final float MIDDLE = 0.5F;
   private static final Map<String, Map<String, Float>> OWN = new HashMap<>();
   private static final Map<UUID, Remote> REMOTE = new ConcurrentHashMap<>();
   private static boolean loaded;

   private GunSliders() {
   }

   private static Map<String, Float> own(String skin) {
      if (!loaded) {
         loaded = true;
         load();
      }

      return OWN.computeIfAbsent(skin, key -> new HashMap<>());
   }

   public static float get(String skin, String id) {
      return own(skin).getOrDefault(id, MIDDLE);
   }

   /** Call {@link #save} when the player lets go. */
   public static void set(String skin, String id, float value) {
      own(skin).put(id, Math.max(0.0F, Math.min(1.0F, value)));
   }

   public static String label(String id) {
      String text = id.replace('_', ' ').trim();
      return text.isEmpty() ? id : text.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + text.substring(1);
   }

   /** Two hexadecimal digits for each, in the order of the list. Null without sliders. */
   public static String encode(String skin, List<String> sliders) {
      if (sliders.isEmpty()) {
         return null;
      }

      StringBuilder text = new StringBuilder();

      for (String id : sliders) {
         text.append(String.format("%02x", Math.round(get(skin, id) * 255.0F)));
      }

      return text.toString();
   }

   /** Sets the sliders to what {@link #encode} said. */
   public static void decode(String skin, List<String> sliders, String text) {
      if (!text.isEmpty() && !text.equals(encode(skin, sliders))) {
         float[] values = values(text);

         for (int i = 0; i < Math.min(values.length, sliders.size()); i++) {
            set(skin, sliders.get(i), values[i]);
         }

         save();
      }
   }

   /** Called from the network. */
   public static void onRemote(UUID player, String skin, String text) {
      REMOTE.put(player, new Remote(skin, values(text)));
   }

   private static float[] values(String text) {
      float[] values = new float[Math.min(MOST, text.length() / 2)];

      try {
         for (int i = 0; i < values.length; i++) {
            values[i] = (float)Integer.parseInt(text.substring(i * 2, i * 2 + 2), 16) / 255.0F;
         }
      } catch (NumberFormatException exception) {
         return new float[0];
      }

      return values;
   }

   public static void forget(UUID player) {
      REMOTE.remove(player);
   }

   public static void forgetEveryone() {
      REMOTE.clear();
   }

   /** @param player whose gun it is, null for the player at this computer */
   static void collect(List<String> sliders, String skin, UUID player, Map<String, Float> output) {
      Remote remote = player == null ? null : REMOTE.get(player);

      for (int i = 0; i < sliders.size(); i++) {
         String id = sliders.get(i);
         output.put(id, player == null ? get(skin, id) : remote != null && remote.skin.equals(skin) && i < remote.values.length ? remote.values[i] : MIDDLE);
      }
   }

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "portalmod"), "gun_sliders.properties");
   }

   private static void load() {
      File file = file();
      if (!file.isFile()) {
         return;
      }

      Properties saved = new Properties();

      try (InputStream input = new FileInputStream(file)) {
         saved.load(input);
      } catch (IOException | IllegalArgumentException exception) {
         System.err.println("[CPGS] Could not read the saved gun sliders: " + exception);
      }

      for (String key : saved.stringPropertyNames()) {
         int slash = key.lastIndexOf('/');

         try {
            float value = Float.parseFloat(saved.getProperty(key));
            if (slash > 0 && value >= 0.0F && value <= 1.0F) {
               OWN.computeIfAbsent(key.substring(0, slash), skin -> new HashMap<>()).put(key.substring(slash + 1), value);
            }
         } catch (NumberFormatException exception) {
            // Somebody changed the file. That slider starts in the middle again.
         }
      }
   }

   public static void save() {
      Properties saved = new Properties();
      OWN.forEach((skin, sliders) -> sliders.forEach((id, value) -> saved.setProperty(skin + "/" + id, Float.toString(value))));
      File file = file();
      file.getParentFile().mkdirs();

      try (OutputStream output = new FileOutputStream(file)) {
         saved.store(output, "Portal gun sliders, from 0 to 1");
      } catch (IOException exception) {
         System.err.println("[CPGS] Could not save the gun sliders: " + exception);
      }
   }

   private static final class Remote {
      final String skin;
      final float[] values;

      Remote(String skin, float[] values) {
         this.skin = skin;
         this.values = values;
      }
   }
}
