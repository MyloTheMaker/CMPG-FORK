package net.cpgs.anim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.cpgs.light.GunLights;
import net.cpgs.model.CustomModelManager;
import net.cpgs.relay.RelaySkinSync;
import net.cpgs.ui.GunToggleScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.core.init.SoundInit;

/**
 * Works out what every player in sight is doing. PortalMod only tells the shooter to play an animation, so for other
 * players this uses what the server sends to everyone anyway: positions, poses, the held gun and PortalMod's sounds.
 * That way nothing has to be installed on the server and no extra packets are needed.
 */
@Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunStateTracker {
   private static final String KEY_CATEGORY = "key.category.portalmod";
   private static final KeyBinding INSPECT_KEY = new KeyBinding("key.customizableportalgunskins.inspect", 86, KEY_CATEGORY);
   public static final KeyBinding TOGGLES_KEY = new KeyBinding("key.customizableportalgunskins.toggles", 66, KEY_CATEGORY);
   private static final Map<UUID, Tracked> PLAYERS = new HashMap<>();
   private static final List<Shot> SHOTS = new ArrayList<>();
   private static Object level;
   private static long lastThrow;

   private GunStateTracker() {
   }

   public static GunState get(UUID player) {
      if (player == null) {
         PlayerEntity local = Minecraft.getInstance().player;
         player = local == null ? null : local.getUUID();
      }

      Tracked tracked = PLAYERS.get(player);
      return tracked == null ? null : tracked.state;
   }

   // ------------------------------------------------------------------ the player at this computer

   /** PortalMod started one of its own animations. It only does that for the local player. */
   public static void onLocalAction(GunAction action, UUID gun) {
      PlayerEntity local = Minecraft.getInstance().player;
      if (local == null) {
         return;
      }

      long now = System.currentTimeMillis();
      Tracked tracked = track(local);
      if (action == GunAction.FIZZLE) {
         tracked.state.event(GunAction.FIZZLE, now);
      } else {
         tracked.state.start(action == GunAction.DROP && now - lastThrow < 1000L ? GunAction.THROW : action, gun, now);
      }
   }

   public static void onLocalThrow() {
      lastThrow = System.currentTimeMillis();
   }

   @SubscribeEvent
   public static void onJump(LivingEvent.LivingJumpEvent event) {
      PlayerEntity local = Minecraft.getInstance().player;
      if (local != null && event.getEntityLiving() == local) {
         track(local).state.jump(System.currentTimeMillis());
      }
   }

   private static void checkInspectKey(Minecraft minecraft, long now) {
      boolean pressed = false;

      while (INSPECT_KEY.consumeClick()) {
         pressed = true;
      }

      ItemStack gun = heldGun(minecraft.player);
      if (pressed && !gun.isEmpty()) {
         GunState state = track(minecraft.player).state;
         Map<GunAction, GunAnimation> animations = CustomModelManager.getAnimations(ClientSkinManager.getInstance().getSelectedSkinForPlayer(null));
         if (!state.isBusy(animations, now)) {
            state.start(GunAction.INSPECT, PortalGun.getUUID(gun).orElse(null), now);
         }
      }
   }

   private static void checkToggles(Minecraft minecraft) {
      String skin = ClientSkinManager.getInstance().getSelectedSkinForPlayer(null);
      List<GunToggle> toggles = CustomModelManager.getToggles(skin);
      RelaySkinSync.setLocalToggles(skin, toggles.isEmpty() ? null : GunToggles.mask(skin, toggles));
      boolean pressed = false;

      while (TOGGLES_KEY.consumeClick()) {
         pressed = true;
      }

      if (pressed && minecraft.screen == null && !heldGun(minecraft.player).isEmpty()) {
         if (toggles.isEmpty()) {
            minecraft.player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.no_toggles"), true);
         } else {
            minecraft.setScreen(new GunToggleScreen(skin));
         }
      }
   }

   // ------------------------------------------------------------------ everybody

   @SubscribeEvent
   public static void onTick(TickEvent.ClientTickEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
         return;
      }

      if (minecraft.level != level) {
         level = minecraft.level;
         PLAYERS.clear();
         SHOTS.clear();
      }

      if (minecraft.level == null || minecraft.player == null) {
         GunLights.tick(minecraft, 0L);
         return;
      }

      long now = System.currentTimeMillis();
      List<UUID> present = new ArrayList<>();

      for (AbstractClientPlayerEntity player : minecraft.level.players()) {
         present.add(player.getUUID());
         track(player).tick(player, player == minecraft.player, now);
      }

      PLAYERS.keySet().retainAll(present);
      SHOTS.removeIf(shot -> now - shot.time > 8000L);
      checkInspectKey(minecraft, now);
      checkToggles(minecraft);
      GunLights.tick(minecraft, now);
   }

   /** Called for every positioned sound the server sends. */
   public static void onSound(SoundEvent sound, double x, double y, double z) {
      if (sound == SoundInit.PORTALGUN_FIRE_PRIMARY.get()) {
         onShot(GunAction.SHOOT_PRIMARY, new Vector3d(x, y, z));
      } else if (sound == SoundInit.PORTALGUN_FIRE_SECONDARY.get()) {
         onShot(GunAction.SHOOT_SECONDARY, new Vector3d(x, y, z));
      } else if (sound == SoundInit.PORTALGUN_MISS.get()) {
         onMiss(new Vector3d(x, y, z));
      } else if (sound == SoundInit.PORTALGUN_FIZZLE.get()) {
         AbstractClientPlayerEntity player = findOtherPlayer(new Vector3d(x, y, z));
         if (player != null) {
            track(player).state.event(GunAction.FIZZLE, System.currentTimeMillis());
         }
      }
   }

   private static void onShot(GunAction side, Vector3d position) {
      long now = System.currentTimeMillis();
      PlayerEntity local = Minecraft.getInstance().player;
      // The local player's shot was announced right before its sound, so it is only a matter of telling the side.
      if (local != null && position.distanceTo(local.position()) < 8.0 && track(local).state.tellShotSide(side, now)) {
         SHOTS.add(new Shot(local, now));
         return;
      }

      AbstractClientPlayerEntity player = findOtherPlayer(position);
      if (player != null) {
         track(player).state.start(side, PortalGun.getUUID(heldGun(player)).orElse(null), now);
         SHOTS.add(new Shot(player, now));
      }
   }

   /** A portal could not open at this place. The shot that was aimed at it tells who fired. */
   private static void onMiss(Vector3d position) {
      Shot best = null;
      double bestAim = 0.97;

      for (Shot shot : SHOTS) {
         double aim = position.subtract(shot.eye).normalize().dot(shot.look);
         if (aim > bestAim) {
            bestAim = aim;
            best = shot;
         }
      }

      if (best != null) {
         SHOTS.remove(best);
         Tracked tracked = PLAYERS.get(best.player);
         if (tracked != null) {
            tracked.state.event(GunAction.MISS, System.currentTimeMillis());
         }
      }
   }

   /** The other player with a gun closest to where the server says they are. They can look a bit behind when they move fast. */
   private static AbstractClientPlayerEntity findOtherPlayer(Vector3d position) {
      Minecraft minecraft = Minecraft.getInstance();
      AbstractClientPlayerEntity closest = null;
      double closestDistance = 8.0;
      if (minecraft.level != null) {
         for (AbstractClientPlayerEntity player : minecraft.level.players()) {
            double distance = player.position().distanceTo(position);
            if (player != minecraft.player && distance < closestDistance && !heldGun(player).isEmpty()) {
               closest = player;
               closestDistance = distance;
            }
         }
      }

      return closest;
   }

   public static boolean isHoldingGun(PlayerEntity player) {
      return !heldGun(player).isEmpty();
   }

   /** How the gun of a player looks at this moment. */
   public static GunPose getPose(PlayerEntity player, boolean local, String skin, long now) {
      Map<GunAction, GunAnimation> animations = CustomModelManager.getAnimations(skin);
      ItemStack gun = heldGun(player);
      GunPose pose = new GunPose();
      GunState.addOverlays(pose, animations, gun.hasTag() ? gun.getTag().getInt("LastPortal") : 0, now);
      Tracked tracked = PLAYERS.get(player.getUUID());
      if (tracked != null) {
         tracked.state.peek(pose, animations, now);
      }

      GunToggles.addTo(pose, CustomModelManager.getToggles(skin), skin, local ? null : player.getUUID(), now);
      return pose;
   }

   private static ItemStack heldGun(PlayerEntity player) {
      ItemStack main = player.getMainHandItem();
      if (main.getItem() instanceof PortalGun) {
         return main;
      }

      ItemStack off = player.getOffhandItem();
      return off.getItem() instanceof PortalGun ? off : ItemStack.EMPTY;
   }

   private static Tracked track(PlayerEntity player) {
      return PLAYERS.computeIfAbsent(player.getUUID(), uuid -> new Tracked());
   }

   private static final class Tracked {
      /** Reached about 0.7 blocks into a fall, so stairs and slabs do not count as falling. */
      private static final double FALL_SPEED = -0.25;
      /** Reached after falling about 6 blocks. */
      private static final double HARD_LANDING_SPEED = -0.85;
      final GunState state = new GunState();
      private PlayerEntity entity;
      private Vector3d position;
      private boolean wasOnGround;
      private GunAction lastSpecial;
      private int hoverTicks;
      private boolean flying;
      private double fallSpeed;
      private double forward;
      private double left;
      private int lastHurtTime;
      private UUID gun;
      private boolean seenGun;
      private long lastTick;

      void tick(PlayerEntity player, boolean local, long now) {
         if (this.entity != player) {
            // First seen, or a new body after respawning.
            this.entity = player;
            this.position = player.position();
            this.wasOnGround = true;
            this.lastHurtTime = player.hurtTime;
            this.state.leaveAir();
         }

         // A tick normally starts where the last one ended. Going through a portal moves the start as well.
         Vector3d from = new Vector3d(player.xo, player.yo, player.zo);
         Vector3d moved = player.position().subtract(from);
         boolean teleported = from.distanceTo(this.position) > 0.9 || moved.length() > 10.0;
         this.position = player.position();
         if (teleported) {
            this.state.event(GunAction.TELEPORT, now);
         } else {
            this.trackMovement(player, local, moved, now);
         }

         if (player.hurtTime > this.lastHurtTime) {
            this.state.event(GunAction.HURT, now);
         }

         this.lastHurtTime = player.hurtTime;
         this.state.setLowHealth(player.isAlive() && player.getHealth() <= player.getMaxHealth() * 0.3F);
         this.trackGun(player, local, now);
         if (this.lastTick != 0L) {
            GunEffectPlayer.tick(player, local, this.state, heldGun(player), this.lastTick, now);
         }

         this.lastTick = now;
      }

      private void trackGun(PlayerEntity player, boolean local, long now) {
         ItemStack stack = heldGun(player);
         UUID uuid = stack.isEmpty() ? null : PortalGun.getUUID(stack).orElse(null);
         boolean holding = !stack.isEmpty() && stack.hasTag() && stack.getTag().getBoolean("Holding");
         if (uuid != null && !uuid.equals(this.gun) && this.seenGun) {
            this.state.start(GunAction.EQUIP, uuid, now);
         } else if (!local && uuid != null && uuid.equals(this.gun) && holding != this.state.isHolding()) {
            this.state.start(holding ? GunAction.LIFT : GunAction.DROP, uuid, now);
         }

         this.gun = uuid;
         this.seenGun = true;
         this.state.setHolding(holding);
      }

      private void trackMovement(PlayerEntity player, boolean local, Vector3d moved, long now) {
         boolean onGround = player.isOnGround();
         double vertical = local ? player.getDeltaMovement().y : moved.y;
         // The server does not tell who is flying in creative mode, but staying in mid-air gives it away.
         this.hoverTicks = !onGround && Math.abs(moved.y) < 0.02 ? this.hoverTicks + 1 : 0;
         this.flying = local ? player.abilities.flying : !onGround && (this.flying || this.hoverTicks > 6);
         GunAction special = this.specialMovement(player, onGround);
         if (special != null) {
            this.state.leaveAir();
            this.state.setGround(special, now);
         } else if (onGround) {
            // The jump event comes before the player leaves the ground, so wait for one tick in the air.
            if (this.state.getAir() == GunAction.FALL || this.state.getAir() == GunAction.JUMP && !this.wasOnGround) {
               this.state.land(this.fallSpeed < HARD_LANDING_SPEED, now);
            }

            this.state.setGround(this.walkMovement(player, moved), now);
         } else {
            if (!local && this.wasOnGround && this.state.getAir() == null && vertical > 0.08) {
               this.state.jump(now);
            } else if (this.state.getAir() != GunAction.FALL && vertical < FALL_SPEED) {
               this.state.fall(now);
            } else if (this.lastSpecial != null) {
               this.state.setGround(GunAction.IDLE, now);
            }

            this.fallSpeed = vertical;
         }

         if (onGround) {
            this.fallSpeed = 0.0;
         }

         this.lastSpecial = special;
         this.wasOnGround = onGround;
      }

      private GunAction specialMovement(PlayerEntity player, boolean onGround) {
         if (player.isPassenger()) {
            return GunAction.RIDE;
         } else if (player.isFallFlying()) {
            return GunAction.GLIDE;
         } else if (this.flying) {
            return GunAction.FLY;
         } else if (player.isSwimming()) {
            return GunAction.SWIM;
         } else if (!onGround && (player.isInWater() || player.isInLava())) {
            return GunAction.WATER;
         } else {
            return !onGround && player.onClimbable() ? GunAction.CLIMB : null;
         }
      }

      private GunAction walkMovement(PlayerEntity player, Vector3d moved) {
         double yaw = Math.toRadians((double)player.yRot);
         double sin = Math.sin(yaw);
         double cos = Math.cos(yaw);
         // Smoothed, because other players' movement arrives in uneven steps.
         this.forward += (-moved.x * sin + moved.z * cos - this.forward) * 0.5;
         this.left += (moved.x * cos + moved.z * sin - this.left) * 0.5;
         boolean moving = Math.hypot(this.forward, this.left) > 0.025;
         if (player.isCrouching()) {
            return moving ? GunAction.SNEAK_WALK : GunAction.SNEAK;
         } else if (!moving) {
            return GunAction.IDLE;
         } else if (player.isSprinting()) {
            return GunAction.SPRINT;
         } else if (Math.abs(this.left) > Math.abs(this.forward) * 1.5) {
            return this.left > 0.0 ? GunAction.STRAFE_LEFT : GunAction.STRAFE_RIGHT;
         } else {
            return this.forward < 0.0 ? GunAction.WALK_BACK : GunAction.WALK;
         }
      }
   }

   private static final class Shot {
      final UUID player;
      final Vector3d eye;
      final Vector3d look;
      final long time;

      Shot(PlayerEntity player, long time) {
         this.player = player.getUUID();
         this.eye = player.getEyePosition(1.0F);
         this.look = player.getViewVector(1.0F);
         this.time = time;
      }
   }

   @Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
   public static final class Setup {
      private Setup() {
      }

      @SubscribeEvent
      public static void onClientSetup(FMLClientSetupEvent event) {
         event.enqueueWork(() -> {
            ClientRegistry.registerKeyBinding(INSPECT_KEY);
            ClientRegistry.registerKeyBinding(TOGGLES_KEY);
         });
      }
   }
}
