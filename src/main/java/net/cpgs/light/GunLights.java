package net.cpgs.light;

import net.portalmod.common.sorted.portalgun.PortalGun;
import net.minecraft.nbt.CompoundNBT;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.Collections;
import net.cpgs.more.client.ShownGun;
import net.cpgs.more.client.ShownGuns;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.cpgs.anim.GunEffectPlayer;
import net.cpgs.anim.GunPose;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.model.CustomModelManager;
import net.cpgs.model.SpecialPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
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
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.core.util.Colour;

/**
 * Light from guns. All of it is painted: the blocks around a lamp are drawn once more on top of themselves, in the colour
 * of the lamp. No light in the world changes and no chunk is built again, so it costs very little. Every game works it out
 * from the guns and toggles it sees, so all players with this mod see the same light, and the server needs nothing.
 */
@Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunLights {
   /** A lamp of full strength reaches this far, in blocks. */
   private static final double REACH = 8.0;
   private static final double SPOT_REACH = 32.0;
   private static final double VISIBLE = 72.0;
   /** So many lamps are painted at once, the nearest ones. */
   private static final int MOST = 12;
   private static final int MOST_FAST = 4;
   /** In ticks. Finds blocks that were placed or broken. */
   private static final long CHECK_AGAIN = 12L;
   private static final int WARM_WHITE = 0xFFF2D8;
   private static final String COMMAND = "/gunlights";

   private static final Map<String, Light> LIGHTS = new HashMap<>();
   /** The colour of the portal each player's gun showed last. The player at this computer has the key null. */
   private static final Map<UUID, Integer> PORTALS = new HashMap<>();
   private static Light[] shown = new Light[0];
   private static int painted;
   private static ClientWorld level;
   private static long ticks;
   private static Mode mode;

   private GunLights() {
   }

   // ------------------------------------------------------------------ used while drawing

   public static boolean isEmpty() {
      return shown.length == 0;
   }

   /** How many faces were painted in the last frame. */
   public static int getPainted() {
      return painted;
   }

   /** Makes an entity, particle or chest at least as bright as the lamps around it. These do not take the colour. */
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

   /** Told by the gun while it is drawn. */
   public static void setPortalColor(UUID player, Colour color) {
      PORTALS.put(player, color.getIntR() << 16 | color.getIntG() << 8 | color.getIntB());
   }

   @SubscribeEvent
   public static void onRenderWorldLast(RenderWorldLastEvent event) {
      painted = 0;
      Minecraft minecraft = Minecraft.getInstance();
      if (shown.length == 0 || minecraft.level == null || minecraft.player == null || minecraft.level != level) {
         return;
      }

      float partial = minecraft.isPaused() ? 1.0F : event.getPartialTicks();
      Vector3d eye = minecraft.gameRenderer.getMainCamera().getPosition();
      IRenderTypeBuffer.Impl buffers = minecraft.renderBuffers().bufferSource();
      IVertexBuilder builder = buffers.getBuffer(LightPainter.TYPE);

      for (Light light : shown) {
         if (light.mesh == null) {
            continue;
         }

         Vector3d lamp = light.at(partial);
         double strength = MathHelper.lerp((double)partial, light.oldLevel, light.level) / 15.0;
         double distance = lamp.distanceTo(eye);
         double far = MathHelper.clamp((VISIBLE - distance) / 16.0, 0.0, 1.0);
         Vector3d ray = light.spot > 0.0 ? light.source.getLook(partial) : null;
         if (ray != null && light.source.player == minecraft.player) {
            // Turning the head is smoother than a tick, so the spot has to be as well.
            Vector3d from = light.source.player.getEyePosition(partial);
            lamp = from.add(ray.scale(lamp.distanceTo(from)));
         }

         painted += LightPainter.draw(
            builder, event.getMatrixStack().last().pose(), light.mesh, eye, lamp, light.reach, (float)(strength * far * 1.15), light.color(partial), ray, light.spot, mode() == Mode.FAST || distance > 20.0 ? 1 : 2
         );
      }

      buffers.endBatch(LightPainter.TYPE);
   }

   // ------------------------------------------------------------------ finding the lamps

   public static void tick(Minecraft minecraft, long now) {
      if (minecraft.level != level) {
         level = minecraft.level;
         LIGHTS.clear();
         PORTALS.clear();
         shown = new Light[0];
      }

      ticks++;
      if (minecraft.level == null || minecraft.player == null) {
         return;
      }

      List<Light> found = new ArrayList<>();
      if (mode() != Mode.OFF) {
         for (AbstractClientPlayerEntity player : minecraft.level.players()) {
            if (player.distanceTo(minecraft.player) < VISIBLE && player.isAlive() && !player.isSpectator()) {
               found.addAll(lightsOf(player, player == minecraft.player, now));
            }
         }

         for (ShownGun gun : ShownGuns.getNear()) {
            found.addAll(lightsOf(gun, now));
         }
      }

      int most = mode() == Mode.FAST ? MOST_FAST : MOST;
      if (found.size() > most) {
         Vector3d eye = minecraft.player.getEyePosition(1.0F);
         found.sort(Comparator.comparingDouble(light -> eye.distanceToSqr(light.x, light.y, light.z)));
         found = found.subList(0, most);
      }

      Map<String, Light> before = new HashMap<>(LIGHTS);
      LIGHTS.clear();
      // Never much work in a single tick: a lamp can wait one or two.
      int build = 3;

      for (Light light : found) {
         Light old = before.get(light.key);
         if (old != null) {
            light.follow(old);
         }

         if (light.isOutdated(minecraft.level) && build > 0) {
            build--;
            light.mesh = new PaintedLight(minecraft.level, light.start(minecraft.level), light.reach, ticks);
         }

         LIGHTS.put(light.key, light);
      }

      shown = LIGHTS.values().toArray(new Light[0]);
   }

   private static List<Light> lightsOf(AbstractClientPlayerEntity player, boolean local, long now) {
      if (!GunStateTracker.isHoldingGun(player)) {
         return Collections.emptyList();
      }

      String skin = ShownGuns.getSkin(player, local);
      Integer portal = PORTALS.get(local ? null : player.getUUID());
      Source source = new Source(player.getUUID().toString(), player, player.getEyePosition(1.0F), player.getViewVector(1.0F));
      return lightsOf(source, skin, portal, () -> GunStateTracker.getPose(player, local, skin, now), place -> GunEffectPlayer.position(place, player, local));
   }

   private static List<Light> lightsOf(ShownGun gun, long now) {
      CompoundNBT tag = gun.gun.getTag();
      int last = tag == null ? 0 : tag.getInt("LastPortal");
      Integer portal = PORTALS.get(gun.id);
      if (portal == null && last != 0) {
         // Nobody has looked at it yet.
         Colour color = last < 0 ? PortalGun.getLeftColour(tag) : PortalGun.getRightColour(tag);
         portal = color.getIntR() << 16 | color.getIntG() << 8 | color.getIntB();
      }

      return lightsOf(new Source(gun.id.toString(), null, gun.center, gun.getLook()), gun.skin, portal, () -> GunStateTracker.getPose(gun, now), gun::getPosition);
   }

   private static List<Light> lightsOf(Source source, String skin, Integer portal, Supplier<GunPose> findPose, Function<float[], Vector3d> findPlace) {
      List<Light> result = new ArrayList<>();
      List<SpecialPart> parts = CustomModelManager.getSpecialParts(skin);
      GunPose pose = null;

      for (int i = 0; i < parts.size(); i++) {
         SpecialPart part = parts.get(i);
         if (part.kind != SpecialPart.Kind.LIGHT && part.kind != SpecialPart.Kind.SPOTLIGHT) {
            continue;
         }

         if (pose == null) {
            pose = findPose.get();
         }

         double strength = Math.min(15.0, (double)part.amount) * (double)part.getStrength(pose);
         if (strength < 0.5) {
            continue;
         }

         String key = source.key + "/" + i;
         Vector3d lamp = findPlace.apply(part.getPlace(pose));
         int color = part.paint(color(part, parts, portal), pose);
         if (part.kind == SpecialPart.Kind.LIGHT) {
            result.add(new Light(key, source, lamp, strength, color, 0.0));
         } else {
            // A little light at the lamp, and the rest where the beam ends.
            result.add(new Light(key, source, lamp, strength * 0.35, color, 0.0));
            Vector3d eye = source.eye;
            Vector3d look = source.look;
            BlockRayTraceResult hit = level.clip(
               new RayTraceContext(eye, eye.add(look.scale(SPOT_REACH)), RayTraceContext.BlockMode.VISUAL, RayTraceContext.FluidMode.NONE, source.player)
            );
            double distance = hit.getLocation().distanceTo(eye);
            if (hit.getType() != RayTraceResult.Type.MISS) {
               double end = strength * MathHelper.clamp(1.35 - distance / SPOT_REACH, 0.35, 1.0);
               result.add(new Light(key + "end", source, eye.add(look.scale(Math.max(0.0, distance - 0.7))), end, color, 1.9 + distance * 0.16));
            }
         }
      }

      return result;
   }

   /** A lamp without a colour takes that of the halo or beam with the same name, and otherwise that of the portal. */
   private static int color(SpecialPart part, List<SpecialPart> parts, Integer portal) {
      if (part.color >= 0) {
         return part.color;
      }

      boolean alone = true;

      for (SpecialPart other : parts) {
         if ((other.kind == SpecialPart.Kind.HALO || other.kind == SpecialPart.Kind.BEAM) && !part.name.isEmpty() && part.name.equals(other.name)) {
            if (other.color >= 0) {
               return other.color;
            }

            alone = false;
         }
      }

      return portal == null || alone && part.kind == SpecialPart.Kind.SPOTLIGHT ? WARM_WHITE : portal;
   }

   /** What a lamp belongs to: a player, or a gun that nobody holds. */
   private static final class Source {
      final String key;
      /** Null for a gun that nobody holds. */
      final AbstractClientPlayerEntity player;
      final Vector3d eye;
      final Vector3d look;

      Source(String key, AbstractClientPlayerEntity player, Vector3d eye, Vector3d look) {
         this.key = key;
         this.player = player;
         this.eye = eye;
         this.look = look;
      }

      Vector3d getLook(float partial) {
         return this.player == null ? this.look : this.player.getViewVector(partial);
      }
   }

   private static final class Light {
      final String key;
      final Source source;
      final double x;
      final double y;
      final double z;
      final double level;
      final double reach;
      final int color;
      /** How wide the spot of a spotlight is, or 0 for a lamp that shines everywhere. */
      final double spot;
      Vector3d old;
      double oldLevel;
      int oldColor;
      PaintedLight mesh;

      Light(String key, Source source, Vector3d position, double level, int color, double spot) {
         this.key = key;
         this.source = source;
         this.x = position.x;
         this.y = position.y;
         this.z = position.z;
         this.level = level;
         this.reach = Math.max(spot, REACH * level / 15.0 + 0.5 * (1.0 - level / 15.0));
         this.color = color;
         this.spot = spot;
         this.old = position;
         this.oldColor = color;
      }

      /** Changes smoothly between ticks. */
      int color(float partial) {
         int result = 0;

         for (int shift = 16; shift >= 0; shift -= 8) {
            result = result << 8 | Math.round(MathHelper.lerp(partial, (float)(this.oldColor >> shift & 255), (float)(this.color >> shift & 255)));
         }

         return result;
      }

      /** Goes on from where it was a tick ago. */
      void follow(Light before) {
         this.mesh = before.mesh;
         this.oldLevel = before.level;
         this.oldColor = before.color;
         if (this.old.distanceToSqr(before.x, before.y, before.z) < 9.0) {
            this.old = new Vector3d(before.x, before.y, before.z);
         }
      }

      Vector3d at(float partial) {
         return new Vector3d(MathHelper.lerp((double)partial, this.old.x, this.x), MathHelper.lerp((double)partial, this.old.y, this.y), MathHelper.lerp((double)partial, this.old.z, this.z));
      }

      /** The block the light starts in. The gun can be inside a wall, the player's head can not. */
      BlockPos start(ClientWorld world) {
         BlockPos pos = new BlockPos(this.x, this.y, this.z);
         return world.getBlockState(pos).isSolidRender(world, pos) ? new BlockPos(this.source.eye) : pos;
      }

      boolean isOutdated(ClientWorld world) {
         return this.mesh == null || ticks - this.mesh.built >= CHECK_AGAIN || this.reach > this.mesh.reach + 0.6 || !this.mesh.middle.equals(this.start(world));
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
      String text = "Gun lights are " + mode().name().toLowerCase(Locale.ROOT) + ". Use " + COMMAND + " on, fast or off. Fast shows fewer and simpler ones.";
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
