package net.cpgs.light;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.cpgs.anim.GunEffectPlayer;
import net.cpgs.anim.GunPose;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.model.CustomModelManager;
import net.cpgs.model.SpecialPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/**
 * Light from guns. The light in the world itself is never changed: while the game draws blocks and entities, it is only
 * told that it is brighter around a lamp. Every game works that out from the guns and toggles it sees, so all players
 * with this mod see the same light, and the server needs nothing.
 */
@Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunLights {
   /** A lamp of full strength reaches this far, in blocks. That never touches more than 8 chunk sections. */
   private static final double REACH = 8.0;
   private static final double SPOT_REACH = 32.0;
   private static final double VISIBLE = 72.0;
   private static final String COMMAND = "/gunlights";

   private static final Map<String, Light> LIGHTS = new HashMap<>();
   /** Read by the threads that build chunks, so it is replaced and never changed. */
   private static volatile Light[] shown = new Light[0];
   private static ClientWorld level;
   private static long ticks;
   private static Mode mode;

   private GunLights() {
   }

   // ------------------------------------------------------------------ used while drawing

   public static boolean isEmpty() {
      return shown.length == 0;
   }

   /** Makes the light of a block or entity at least as bright as the lamps around it. */
   public static int brighten(double x, double y, double z, int packedLight) {
      double best = 0.0;

      for (Light light : shown) {
         double dx = x - light.x;
         double dy = y - light.y;
         double dz = z - light.z;
         double squared = dx * dx + dy * dy + dz * dz;
         if (squared < light.reach * light.reach) {
            best = Math.max(best, light.level * (1.0 - Math.sqrt(squared) / light.reach));
         }
      }

      // 16 steps for every level of light, so it fades smoothly.
      int block = Math.min(240, (int)(best * 16.0));
      return block > (packedLight & 65535) ? packedLight & -65536 | block : packedLight;
   }

   // ------------------------------------------------------------------ finding the lamps

   public static void tick(Minecraft minecraft, long now) {
      if (minecraft.level != level) {
         level = minecraft.level;
         LIGHTS.clear();
         shown = new Light[0];
      }

      ticks++;
      if (minecraft.level == null || minecraft.player == null) {
         return;
      }

      Set<String> present = new HashSet<>();
      boolean changed = false;
      if (mode() != Mode.OFF) {
         for (AbstractClientPlayerEntity player : minecraft.level.players()) {
            double distance = player.distanceTo(minecraft.player);
            if (distance < VISIBLE && player.isAlive() && !player.isSpectator()) {
               for (Light light : lightsOf(player, player == minecraft.player, now)) {
                  present.add(light.key);
                  Light old = LIGHTS.get(light.key);
                  int wait = mode() == Mode.FAST ? 8 : distance > 24.0 ? 6 : 2;
                  if (old == null || old.differs(light) && (ticks - old.since >= (long)wait || old.isFar(light))) {
                     light.since = ticks;
                     LIGHTS.put(light.key, light);
                     redraw(minecraft, old);
                     redraw(minecraft, light);
                     changed = true;
                  }
               }
            }
         }
      }

      for (Iterator<Light> lights = LIGHTS.values().iterator(); lights.hasNext(); ) {
         Light light = lights.next();
         if (!present.contains(light.key)) {
            lights.remove();
            redraw(minecraft, light);
            changed = true;
         }
      }

      if (changed) {
         shown = LIGHTS.values().toArray(new Light[0]);
      }
   }

   private static List<Light> lightsOf(AbstractClientPlayerEntity player, boolean local, long now) {
      List<Light> result = new ArrayList<>();
      if (!GunStateTracker.isHoldingGun(player)) {
         return result;
      }

      String skin = ClientSkinManager.getInstance().getSelectedSkinForPlayer(local ? null : player.getUUID());
      List<SpecialPart> parts = CustomModelManager.getSpecialParts(skin);
      GunPose pose = null;

      for (int i = 0; i < parts.size(); i++) {
         SpecialPart part = parts.get(i);
         if (part.kind != SpecialPart.Kind.LIGHT && part.kind != SpecialPart.Kind.SPOTLIGHT) {
            continue;
         }

         if (pose == null) {
            pose = GunStateTracker.getPose(player, local, skin, now);
         }

         double strength = Math.min(15.0, (double)part.amount) * (double)part.getStrength(pose);
         if (strength < 0.5) {
            continue;
         }

         String key = player.getUUID() + "/" + i;
         Vector3d lamp = GunEffectPlayer.position(part.getPosition(pose), player, local);
         if (part.kind == SpecialPart.Kind.LIGHT) {
            result.add(new Light(key, lamp, strength));
         } else {
            // A little light at the lamp, and the rest where the beam ends.
            result.add(new Light(key, lamp, strength * 0.45));
            Vector3d eye = player.getEyePosition(1.0F);
            Vector3d look = player.getViewVector(1.0F);
            BlockRayTraceResult hit = player.level.clip(
               new RayTraceContext(eye, eye.add(look.scale(SPOT_REACH)), RayTraceContext.BlockMode.VISUAL, RayTraceContext.FluidMode.NONE, player)
            );
            double distance = hit.getLocation().distanceTo(eye);
            if (hit.getType() != RayTraceResult.Type.MISS) {
               double end = strength * MathHelper.clamp(1.35 - distance / SPOT_REACH, 0.35, 1.0);
               result.add(new Light(key + "end", eye.add(look.scale(Math.max(0.0, distance - 0.7))), end));
            }

            if (distance > 7.0) {
               result.add(new Light(key + "middle", eye.add(look.scale(distance * 0.5)), strength * 0.55));
            }
         }
      }

      return result;
   }

   /** The game keeps finished chunks, so those around a lamp have to be built again. */
   private static void redraw(Minecraft minecraft, Light light) {
      if (light == null) {
         return;
      }

      for (int x = section(light.x - light.reach); x <= section(light.x + light.reach); x++) {
         for (int y = Math.max(0, section(light.y - light.reach)); y <= Math.min(15, section(light.y + light.reach)); y++) {
            for (int z = section(light.z - light.reach); z <= section(light.z + light.reach); z++) {
               minecraft.levelRenderer.setSectionDirty(x, y, z);
            }
         }
      }
   }

   private static int section(double position) {
      return MathHelper.floor(position) >> 4;
   }

   private static final class Light {
      final String key;
      final double x;
      final double y;
      final double z;
      final double level;
      final double reach;
      long since;

      Light(String key, Vector3d position, double level) {
         this.key = key;
         this.x = position.x;
         this.y = position.y;
         this.z = position.z;
         this.level = level;
         this.reach = REACH * level / 15.0 + 0.5 * (1.0 - level / 15.0);
      }

      boolean differs(Light other) {
         return Math.abs(this.level - other.level) > 0.4 || this.distance(other) > 0.12;
      }

      boolean isFar(Light other) {
         return Math.abs(this.level - other.level) > 5.0;
      }

      private double distance(Light other) {
         return Math.sqrt((this.x - other.x) * (this.x - other.x) + (this.y - other.y) * (this.y - other.y) + (this.z - other.z) * (this.z - other.z));
      }
   }

   // ------------------------------------------------------------------ the setting

   private enum Mode {
      ON, FAST, OFF
   }

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "portalmod"), "gun_lights.properties");
   }

   private static Mode mode() {
      if (mode == null) {
         mode = Mode.ON;
         if (file().isFile()) {
            Properties saved = new Properties();

            try (InputStream input = new FileInputStream(file())) {
               saved.load(input);
               mode = Mode.valueOf(saved.getProperty("lights", "on").trim().toUpperCase(Locale.ROOT));
            } catch (IOException | IllegalArgumentException exception) {
               System.err.println("[CPGS] Could not read the setting for gun lights: " + exception);
            }
         }
      }

      return mode;
   }

   /** Typed in the chat, but it never leaves this computer. */
   @SubscribeEvent
   public static void onChat(ClientChatEvent event) {
      String[] words = event.getMessage().trim().toLowerCase(Locale.ROOT).split("\\s+");
      if (!words[0].equals(COMMAND)) {
         return;
      }

      event.setCanceled(true);
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.gui.getChat().addRecentChat(event.getMessage());
      String text = "Gun lights are " + mode().name().toLowerCase(Locale.ROOT) + ". Use " + COMMAND + " on, fast or off. Fast updates them less often.";
      if (words.length > 1) {
         try {
            mode = Mode.valueOf(words[1].toUpperCase(Locale.ROOT));
            Properties saved = new Properties();
            saved.setProperty("lights", mode.name().toLowerCase(Locale.ROOT));
            file().getParentFile().mkdirs();

            try (OutputStream output = new FileOutputStream(file())) {
               saved.store(output, "Light from portal guns: on, fast or off");
            }

            text = "Gun lights are now " + words[1] + ".";
         } catch (IllegalArgumentException exception) {
            text = "Use " + COMMAND + " on, fast or off.";
         } catch (IOException exception) {
            System.err.println("[CPGS] Could not save the setting for gun lights: " + exception);
         }
      }

      minecraft.player.sendMessage(new StringTextComponent(text), Util.NIL_UUID);
   }

   /** The middle of a block. */
   public static int brighten(BlockPos pos, int packedLight) {
      return brighten((double)pos.getX() + 0.5, (double)pos.getY() + 0.5, (double)pos.getZ() + 0.5, packedLight);
   }
}
