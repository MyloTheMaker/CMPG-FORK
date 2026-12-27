package net.cpgs.anim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.portalmod.client.animation.Animation;
import net.portalmod.core.init.AnimationInit;

/** Remembers which action every portal gun is doing. Client thread only, like PortalMod's own animation state. */
public final class GunAnimationState {
   private static final Map<UUID, Playing> ACTIONS = new HashMap<>();
   /** PortalMod does not say which gun fizzled, so like in PortalMod it applies to whichever gun is held. */
   private static long fizzleStart = Long.MIN_VALUE;
   /** Animations of the gun that is being drawn in first person right now. */
   private static Map<GunAction, GunAnimation> firstPersonGun;

   private GunAnimationState() {
   }

   public static void start(UUID gun, GunAction action) {
      if (action == GunAction.FIZZLE) {
         fizzleStart = System.currentTimeMillis();
      } else {
         ACTIONS.put(gun, new Playing(action, System.currentTimeMillis()));
      }
   }

   /** The pose for third person, item frames and menus, where only the constant overlay plays. */
   public static GunPose getOverlayPose(Map<GunAction, GunAnimation> animations) {
      GunAnimation overlay = animations.get(GunAction.OVERLAY);
      if (overlay == null) {
         return null;
      }

      GunPose pose = new GunPose();
      overlay.addTo(pose, (float)((double)System.currentTimeMillis() / 1000.0 % (double)overlay.getLength()));
      return pose;
   }

   public static GunPose getPose(Map<GunAction, GunAnimation> animations, UUID gun) {
      if (animations.isEmpty()) {
         return null;
      }

      long now = System.currentTimeMillis();
      GunPose overlay = getOverlayPose(animations);
      GunPose pose = overlay == null ? new GunPose() : overlay;
      GunMovement.addTo(pose, animations, now);
      Playing playing = ACTIONS.get(gun);
      if (playing != null) {
         apply(pose, animations.get(playing.action), playing.action, now - playing.start);
      }

      if (fizzleStart != Long.MIN_VALUE) {
         apply(pose, animations.get(GunAction.FIZZLE), GunAction.FIZZLE, now - fizzleStart);
      }

      return pose;
   }

   static boolean apply(GunPose pose, GunAnimation animation, GunAction action, long elapsedMillis) {
      if (animation == null || elapsedMillis < 0L) {
         return false;
      }

      float length = animation.getLength();
      double time = (double)elapsedMillis / 1000.0;
      if (time > (double)length) {
         if (action == GunAction.LIFT) {
            // Something is being carried until DROP arrives, so loop or stay on the last frame.
            time = animation.isLooping() ? time % (double)length : (double)length;
         } else if (animation.isHeld() && action != GunAction.FIZZLE) {
            time = (double)length;
         } else {
            return false;
         }
      }

      animation.addTo(pose, (float)time);
      return true;
   }

   public static void beginFirstPerson(Map<GunAction, GunAnimation> animations) {
      firstPersonGun = animations;
   }

   public static void endFirstPerson() {
      firstPersonGun = null;
   }

   /** PortalMod also shakes the whole gun. That motion is left out for actions the custom gun animates itself. */
   public static double computeBodyMotion(Animation animation, long time) {
      if (firstPersonGun != null) {
         GunAction action = null;
         if (animation == AnimationInit.RECOIL_X || animation == AnimationInit.RECOIL_Y) {
            action = GunAction.SHOOT;
         } else if (animation == AnimationInit.FIZZLE_BODY) {
            action = GunAction.FIZZLE;
         } else if (animation == AnimationInit.LIFT) {
            action = GunAction.LIFT;
         }

         if (action != null && firstPersonGun.containsKey(action)) {
            return 0.0;
         }
      }

      return animation.compute(time);
   }

   private static final class Playing {
      final GunAction action;
      final long start;

      Playing(GunAction action, long start) {
         this.action = action;
         this.start = start;
      }
   }
}
