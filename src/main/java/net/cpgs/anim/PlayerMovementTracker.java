package net.cpgs.anim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Watches the player for {@link GunMovement}. */
@Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class PlayerMovementTracker {
   /** Reached about 0.7 blocks into a fall, so stairs and slabs do not count as falling. */
   private static final double FALL_SPEED = -0.25;
   private static ClientPlayerEntity player;
   private static int ticksInPhase;

   private PlayerMovementTracker() {
   }

   @SubscribeEvent
   public static void onJump(LivingEvent.LivingJumpEvent event) {
      if (event.getEntityLiving() == Minecraft.getInstance().player) {
         set(GunAction.JUMP);
      }
   }

   @SubscribeEvent
   public static void onTick(TickEvent.ClientTickEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (event.phase != TickEvent.Phase.END || minecraft.isPaused()) {
         return;
      }

      ClientPlayerEntity current = minecraft.player;
      GunAction phase = GunMovement.getPhase();
      ticksInPhase++;
      if (current == null || current != player) {
         player = current;
         set(GunAction.IDLE);
      } else if (current.abilities.flying
         || current.isFallFlying()
         || current.isInWater()
         || current.isInLava()
         || current.onClimbable()
         || current.isPassenger()) {
         if (phase != GunAction.IDLE) {
            set(GunAction.IDLE);
         }
      } else if (current.isOnGround()) {
         if (phase == GunAction.FALL || phase == GunAction.JUMP && ticksInPhase > 1) {
            set(GunAction.LAND);
         }
      } else if (phase != GunAction.FALL && current.getDeltaMovement().y < FALL_SPEED) {
         set(GunAction.FALL);
      }
   }

   private static void set(GunAction phase) {
      ticksInPhase = 0;
      GunMovement.setPhase(phase, System.currentTimeMillis());
   }
}
