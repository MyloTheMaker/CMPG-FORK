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
import java.util.function.Consumer;
import net.cpgs.model.CustomModelManager;
import net.minecraft.client.Minecraft;

/** Which toggles are on: the player's own, which are saved for every gun, and those other players told about. */
public final class GunToggles {
   private static final Map<String, Map<String, Switch>> OWN = new HashMap<>();
   private static final Map<UUID, Remote> REMOTE = new ConcurrentHashMap<>();
   private static boolean loaded;

   private GunToggles() {
   }

   // ------------------------------------------------------------------ the player at this computer

   public static boolean isOn(String skin, GunToggle toggle) {
      Switch own = own(skin).get(toggle.id);
      return own != null && own.on;
   }

   public static void flip(String skin, GunToggle toggle) {
      flip(skin, toggle, CustomModelManager.getToggles(skin));
      save();
   }

   /** Switches off the others of its group first. */
   public static void flip(String skin, GunToggle toggle, List<GunToggle> all) {
      long now = System.currentTimeMillis();
      Map<String, Switch> own = own(skin);
      if (toggle.group != null && !isOn(skin, toggle)) {
         for (GunToggle other : all) {
            if (other != toggle && toggle.group.equals(other.group) && isOn(skin, other)) {
               own.get(other.id).flip(other.getLength(), now);
            }
         }
      }

      own.computeIfAbsent(toggle.id, id -> new Switch(false)).flip(toggle.getLength(), now);
   }

   /** One bit for every toggle that is on, in the order of the list. */
   public static int mask(String skin, List<GunToggle> toggles) {
      int mask = 0;

      for (int i = 0; i < toggles.size(); i++) {
         if (isOn(skin, toggles.get(i))) {
            mask |= 1 << i;
         }
      }

      return mask;
   }

   /** Sets all toggles of a gun, as if they had always been that way. */
   public static void setMask(String skin, List<GunToggle> toggles, int mask) {
      if (mask(skin, toggles) != mask) {
         for (int i = 0; i < toggles.size(); i++) {
            own(skin).put(toggles.get(i).id, new Switch((mask >> i & 1) != 0));
         }

         save();
      }
   }

   private static Map<String, Switch> own(String skin) {
      if (!loaded) {
         loaded = true;
         load();
      }

      return OWN.computeIfAbsent(skin, key -> new HashMap<>());
   }

   // ------------------------------------------------------------------ other players

   /** Called from the network. It is only compared with the gun once that player is drawn. */
   public static void onRemote(UUID player, String skin, int mask) {
      Remote remote = REMOTE.get(player);
      if (remote != null && remote.skin.equals(skin)) {
         remote.mask = mask;
      } else {
         REMOTE.put(player, new Remote(skin, mask));
      }
   }

   public static void forget(UUID player) {
      REMOTE.remove(player);
   }

   public static void forgetEveryone() {
      REMOTE.clear();
   }

   // ------------------------------------------------------------------ playing

   /** @param player whose gun it is, null for the player at this computer */
   private static Switch find(UUID player, String skin, List<GunToggle> toggles, int index, long now) {
      GunToggle toggle = toggles.get(index);
      if (player == null) {
         return own(skin).get(toggle.id);
      }

      Remote remote = REMOTE.get(player);
      if (remote == null || !remote.skin.equals(skin)) {
         return null;
      }

      boolean on = (remote.mask >> index & 1) != 0;
      Switch state = remote.switches.computeIfAbsent(toggle.id, id -> new Switch(on));
      if (state.on != on) {
         state.flip(toggle.getLength(), now);
      }

      return state;
   }

   static void addTo(GunPose pose, List<GunToggle> toggles, String skin, UUID player, long now) {
      for (int i = 0; i < toggles.size(); i++) {
         GunToggle toggle = toggles.get(i);
         Switch state = find(player, skin, toggles, i, now);
         float progress = state == null ? 0.0F : state.progress(toggle.getLength(), now);
         if (toggle.getChange() != null) {
            toggle.getChange().addTo(pose, progress * toggle.getLength(), 1.0F, progress > 0.0F && progress < 1.0F ? 1.0F : 0.0F);
         }

         if (toggle.getLoop() != null && state != null && progress > 0.0F && now >= state.loopStart) {
            toggle.getLoop().addTo(pose, (float)(seconds(now - state.loopStart) % (double)toggle.getLoop().getLength()), state.on ? 1.0F : progress);
         }
      }
   }

   /** How far each toggle is switched on, from 0 to 1. */
   static void collect(List<GunToggle> toggles, String skin, UUID player, long now, Map<String, Float> output) {
      for (int i = 0; i < toggles.size(); i++) {
         GunToggle toggle = toggles.get(i);
         Switch state = find(player, skin, toggles, i, now);
         output.put(toggle.id, state == null ? 0.0F : state.progress(toggle.getLength(), now));
      }
   }

   static void playEffects(List<GunToggle> toggles, String skin, UUID player, long before, long now, Consumer<GunEffect> output) {
      for (int i = 0; i < toggles.size(); i++) {
         GunToggle toggle = toggles.get(i);
         Switch state = find(player, skin, toggles, i, now);
         if (state != null) {
            if (toggle.getChange() != null) {
               toggle.getChange().effectsBetween(seconds(before - state.start), seconds(now - state.start), false, output);
            }

            if (toggle.getLoop() != null && state.on) {
               toggle.getLoop().effectsBetween(seconds(before - state.loopStart), seconds(now - state.loopStart), true, output);
            }
         }
      }
   }

   private static double seconds(long millis) {
      return (double)millis / 1000.0;
   }

   // ------------------------------------------------------------------ saving

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "portalmod"), "gun_toggles.properties");
   }

   private static void load() {
      File file = file();
      if (file.isFile()) {
         Properties saved = new Properties();

         try (InputStream input = new FileInputStream(file)) {
            saved.load(input);
         } catch (IOException | IllegalArgumentException exception) {
            System.err.println("[CPGS] Could not read the saved gun toggles: " + exception);
         }

         for (String key : saved.stringPropertyNames()) {
            int slash = key.lastIndexOf('/');
            if (slash > 0 && "on".equals(saved.getProperty(key))) {
               OWN.computeIfAbsent(key.substring(0, slash), skin -> new HashMap<>()).put(key.substring(slash + 1), new Switch(true));
            }
         }
      }
   }

   private static void save() {
      Properties saved = new Properties();
      OWN.forEach((skin, toggles) -> toggles.forEach((id, state) -> {
         if (state.on) {
            saved.setProperty(skin + "/" + id, "on");
         }
      }));
      File file = file();
      file.getParentFile().mkdirs();

      try (OutputStream output = new FileOutputStream(file)) {
         saved.store(output, "Portal gun toggles that are switched on");
      } catch (IOException exception) {
         System.err.println("[CPGS] Could not save the gun toggles: " + exception);
      }
   }

   private static final class Remote {
      final String skin;
      volatile int mask;
      final Map<String, Switch> switches = new HashMap<>();

      Remote(String skin, int mask) {
         this.skin = skin;
         this.mask = mask;
      }
   }

   static final class Switch {
      boolean on;
      /** When it was last switched, and how far it was at that moment. Long ago for one that was already on. */
      long start;
      long loopStart;
      private float from;

      Switch(boolean on) {
         this.on = on;
         this.from = on ? 1.0F : 0.0F;
      }

      float progress(float length, long now) {
         float moved = length <= 0.0F ? 1.0F : (float)Math.min(1.0, seconds(Math.max(0L, now - this.start)) / (double)length);
         return this.on ? Math.min(1.0F, this.from + moved) : Math.max(0.0F, this.from - moved);
      }

      void flip(float length, long now) {
         this.from = this.progress(length, now);
         this.on = !this.on;
         this.start = now;
         if (this.on) {
            this.loopStart = now + (long)((1.0F - this.from) * length * 1000.0F);
         }
      }
   }
}
