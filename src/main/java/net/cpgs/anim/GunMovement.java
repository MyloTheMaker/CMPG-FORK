package net.cpgs.anim;

import java.util.Map;

/**
 * Picks between idle, jump, fall and land for the gun in first person, and fades from one to the next.
 * These play underneath shoot, fizzle, lift and drop, so an action never interrupts them.
 */
public final class GunMovement {
   private static final long FADE_MILLIS = 120L;
   private static final long NEVER = Long.MIN_VALUE;
   /** What the player is doing. IDLE also covers swimming, flying, climbing and riding. */
   private static GunAction phase = GunAction.IDLE;
   private static long phaseStart = NEVER;
   /** When the jump of the current time in the air began, NEVER after walking off a ledge. */
   private static long jumpStart = NEVER;

   private static Map<GunAction, GunAnimation> gun;
   private static GunAction playing;
   private static long playingStart;
   private static GunPose shown;
   private static GunPose fadeFrom;
   private static long fadeStart = NEVER;

   private GunMovement() {
   }

   public static GunAction getPhase() {
      return phase;
   }

   public static void setPhase(GunAction next, long now) {
      if (next == GunAction.JUMP) {
         jumpStart = now;
      } else if (next != GunAction.FALL) {
         jumpStart = NEVER;
      }

      phase = next;
      phaseStart = now;
   }

   static void addTo(GunPose pose, Map<GunAction, GunAnimation> animations, long now) {
      GunAction next = choose(animations, now);
      long start = next == phase ? phaseStart : next == GunAction.JUMP ? jumpStart : now;
      if (next == GunAction.IDLE) {
         // Idle keeps running for as long as it is shown, whatever phase led to it.
         start = playing == GunAction.IDLE ? playingStart : now;
      }

      if (gun != animations) {
         gun = animations;
         fadeFrom = null;
         shown = null;
         playing = next;
         playingStart = start;
      } else if (playing != next || playingStart != start) {
         fadeFrom = shown == null ? new GunPose() : shown;
         fadeStart = now;
         playing = next;
         playingStart = start;
      }

      GunPose target = new GunPose();
      GunAnimation animation = animations.get(next);
      if (animation != null) {
         animation.addTo(target, time(animation, next, now - start));
      }

      if (fadeFrom != null && now - fadeStart < FADE_MILLIS) {
         float amount = (float)Math.max(0L, now - fadeStart) / (float)FADE_MILLIS;
         target = GunPose.mix(fadeFrom, target, amount * amount * (3.0F - 2.0F * amount));
      } else {
         fadeFrom = null;
      }

      shown = target;
      pose.add(target);
   }

   /** Guns do not need all of these animations. A missing one is replaced by what was playing, or by idle. */
   private static GunAction choose(Map<GunAction, GunAnimation> animations, long now) {
      if (phase == GunAction.FALL && animations.containsKey(GunAction.FALL)) {
         return GunAction.FALL;
      } else if ((phase == GunAction.JUMP || phase == GunAction.FALL) && jumpStart != NEVER && animations.containsKey(GunAction.JUMP)) {
         return GunAction.JUMP;
      } else if (phase == GunAction.LAND) {
         GunAnimation land = animations.get(GunAction.LAND);
         if (land != null && (double)(now - phaseStart) <= (double)land.getLength() * 1000.0) {
            return GunAction.LAND;
         }
      }

      return GunAction.IDLE;
   }

   private static float time(GunAnimation animation, GunAction action, long elapsedMillis) {
      double time = (double)Math.max(0L, elapsedMillis) / 1000.0;
      double length = (double)animation.getLength();
      boolean loops = action == GunAction.IDLE || action != GunAction.LAND && animation.isLooping();
      return (float)(loops ? time % length : Math.min(time, length));
   }
}
