package net.cpgs.anim;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Something the player can switch on a gun with the toggle wheel. A gun has one for every animation called
 * "toggle.some_name". It runs forwards when it is switched on, stays on its last frame, and runs backwards when it is
 * switched off. An animation called "toggle.some_name.on" loops while it is on.
 * Of those with the same word in front of a slash, such as "toggle.song/lullaby", only one is on at a time.
 */
public final class GunToggle {
   /** One bit each in the messages to other players. */
   public static final int MOST = 32;
   private static final Pattern NAME = Pattern.compile("toggle[ ._:-]+(.+?)([ ._:-]+on)?", Pattern.CASE_INSENSITIVE);
   public final String id;
   public final String label;
   /** The word in front of the slash, or null. */
   public final String group;
   private GunAnimation change;
   private GunAnimation loop;

   private GunToggle(String id, String label, String group) {
      this.id = id;
      this.label = label;
      this.group = group;
   }

   public static boolean isToggle(String animationName) {
      return animationName != null && NAME.matcher(animationName.trim()).matches();
   }

   /** Always in the same order for the same gun, on every computer. */
   public static List<GunToggle> readAll(JsonElement json, boolean legacyAxes, GunAnimation.BoneResolver bones) {
      if (json != null && json.isJsonObject()) {
         json = json.getAsJsonObject().get("animations");
      }

      if (json == null || !json.isJsonArray()) {
         return Collections.emptyList();
      }

      TreeMap<String, GunToggle> toggles = new TreeMap<>();

      for (JsonElement element : json.getAsJsonArray()) {
         JsonElement name = element.isJsonObject() ? element.getAsJsonObject().get("name") : null;
         Matcher matcher = NAME.matcher(name == null || !name.isJsonPrimitive() ? "" : name.getAsString().trim());
         if (matcher.matches()) {
            JsonObject object = element.getAsJsonObject();
            String id = matcher.group(1).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "_");
            GunAnimation animation = GunAnimation.read(object, legacyAxes, bones);
            if (animation.getLength() > 0.0F && (toggles.containsKey(id) || toggles.size() < MOST)) {
               GunToggle toggle = toggles.computeIfAbsent(id, key -> create(key, matcher.group(1)));
               if (matcher.group(2) == null) {
                  toggle.change = animation;
               } else {
                  toggle.loop = animation;
               }
            }
         }
      }

      return Collections.unmodifiableList(new ArrayList<>(toggles.values()));
   }

   private static GunToggle create(String id, String name) {
      int slash = name.indexOf('/');
      if (slash <= 0 || slash >= name.length() - 1) {
         return new GunToggle(id, label(name), null);
      }

      String group = label(name.substring(0, slash));
      return new GunToggle(id, group + ": " + label(name.substring(slash + 1)), group.toLowerCase(Locale.ROOT));
   }

   private static String label(String name) {
      String text = name.replaceAll("[ ._:-]+", " ").trim();
      return text.isEmpty() ? name : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
   }

   /** How long switching takes, in seconds. */
   float getLength() {
      return this.change == null ? 0.0F : this.change.getLength();
   }

   /** Tells which bone is a hand, see {@link GunAnimation#setHand}. */
   public void setHand(String bone) {
      if (this.getChange() != null) {
         this.getChange().setHand(bone);
      }
   }

   GunAnimation getChange() {
      return this.change;
   }

   GunAnimation getLoop() {
      return this.loop;
   }
}
