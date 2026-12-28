package net.cpgs.anim;

import java.util.function.Consumer;
import java.util.List;
import net.minecraft.world.World;
import net.cpgs.more.client.ShownGun;
import net.cpgs.more.client.ShownGuns;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.cpgs.config.GunOptions;
import net.cpgs.model.CustomModelManager;
import net.cpgs.sound.GunSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particles.IParticleData;
import net.minecraft.particles.ParticleType;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.registry.Registry;

/** Plays the sound and particle keyframes of every gun in sight. */
public final class GunEffectPlayer {
   /** Blocks per Blockbench pixel of a gun in the hand. */
   private static final double PIXEL = 1.0 / 24.0;
   private static final Random RANDOM = new Random();

   private static int played;

   private GunEffectPlayer() {
   }

   /** How many effects have been played so far. */
   public static int getPlayed() {
      return played;
   }

   static void tick(PlayerEntity player, boolean local, GunState state, ItemStack gun, long before, long now) {
      if (gun.isEmpty()) {
         return;
      }

      String skin = ShownGuns.getSkin(player, local);
      Map<GunAction, GunAnimation> animations = CustomModelManager.getAnimations(skin);
      int lastPortal = gun.hasTag() ? gun.getTag().getInt("LastPortal") : 0;
      state.playEffects(animations, lastPortal, before, now, effect -> play(effect, player, local, skin));
      GunToggles.playEffects(CustomModelManager.getToggles(skin), skin, local ? null : player.getUUID(), before, now, effect -> play(effect, player, local, skin));
   }

   /** The same for a gun that nobody holds. */
   public static void tick(ShownGun gun, World level, long before, long now) {
      Map<GunAction, GunAnimation> animations = CustomModelManager.getAnimations(gun.skin);
      List<GunToggle> toggles = CustomModelManager.getToggles(gun.skin);
      if (animations.isEmpty() && toggles.isEmpty()) {
         return;
      }

      Consumer<GunEffect> output = effect -> play(effect, level, gun.getPosition(CustomModelManager.getPartOrigin(gun.skin, effect.locator)), gun.skin, false);
      gun.state.playEffects(animations, gun.gun.hasTag() ? gun.gun.getTag().getInt("LastPortal") : 0, before, now, output);
      GunToggles.playEffects(toggles, gun.skin, gun.id, before, now, output);
   }

   private static void play(GunEffect effect, PlayerEntity player, boolean local, String skin) {
      play(effect, player.level, position(effect, player, local, skin), skin, local);
   }

   private static void play(GunEffect effect, World level, Vector3d position, String skin, boolean mine) {
      played++;
      if (effect.sound) {
         GunSounds.play(CustomModelManager.getSound(skin, effect.name), effect, position, GunOptions.getVolume(mine));
         return;
      }

      IParticleData particle = particle(effect.name);
      if (particle != null) {
         for (int i = 0; i < effect.count; i++) {
            level.addParticle(
               particle,
               position.x + RANDOM.nextGaussian() * (double)effect.spread,
               position.y + RANDOM.nextGaussian() * (double)effect.spread,
               position.z + RANDOM.nextGaussian() * (double)effect.spread,
               RANDOM.nextGaussian() * (double)effect.speed,
               RANDOM.nextGaussian() * (double)effect.speed,
               RANDOM.nextGaussian() * (double)effect.speed
            );
         }
      }
   }

   /** Roughly where that part of the gun is in the world. The hand itself is only known while it is being drawn. */
   private static Vector3d position(GunEffect effect, PlayerEntity player, boolean local, String skin) {
      return position(CustomModelManager.getPartOrigin(skin, effect.locator), player, local);
   }

   /** @param part a point in Blockbench's pixels, or null for the front of the gun */
   public static Vector3d position(float[] part, PlayerEntity player, boolean local) {
      boolean firstPerson = local && Minecraft.getInstance().options.getCameraType().isFirstPerson();
      Vector3d look = player.getViewVector(1.0F);
      double yaw = Math.toRadians((double)(firstPerson ? player.yRot : player.yBodyRot));
      Vector3d right = new Vector3d(-Math.cos(yaw), 0.0, -Math.sin(yaw));
      Vector3d up = right.cross(look);
      Vector3d hand = firstPerson
         ? player.getEyePosition(1.0F).add(look.scale(0.62)).add(right.scale(0.36)).add(up.scale(-0.28))
         : player.position().add(0.0, (double)player.getBbHeight() * 0.62, 0.0).add(right.scale(0.36)).add(look.scale(0.55));
      double x = part == null ? 0.0 : (double)part[0] - 8.0;
      double y = part == null ? 0.0 : (double)part[1] - 4.0;
      double z = part == null ? -10.0 : (double)part[2] - 8.0;
      return hand.add(right.scale(x * PIXEL)).add(up.scale(y * PIXEL)).add(look.scale(-z * PIXEL));
   }

   /** The name of a particle that needs no settings, such as "flame", or "dust#ff00aa" for coloured dust. */
   private static IParticleData particle(String name) {
      String id = name.toLowerCase(Locale.ROOT);
      if (id.startsWith("dust#")) {
         try {
            int color = Integer.parseInt(id.substring(5), 16);
            return new RedstoneParticleData((float)(color >> 16 & 255) / 255.0F, (float)(color >> 8 & 255) / 255.0F, (float)(color & 255) / 255.0F, 0.6F);
         } catch (NumberFormatException exception) {
            return null;
         }
      }

      ResourceLocation location = ResourceLocation.tryParse(id);
      ParticleType<?> type = location == null ? null : Registry.PARTICLE_TYPE.getOptional(location).orElse(null);
      return type instanceof IParticleData ? (IParticleData)type : null;
   }
}
