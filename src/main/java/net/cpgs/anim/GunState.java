package net.cpgs.anim;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * What one player and their portal gun are doing, and the pose that follows from it. {@link GunStateTracker} keeps one
 * of these for every player in sight, so guns move the same for their owner and for everybody else.
 */
public final class GunState {
   private static final long NEVER = Long.MIN_VALUE / 2L;
   private static final long FIDGET_AFTER = 10000L;
   private static final long FIDGET_EVERY = 16000L;

   private GunAction ground = GunAction.IDLE;
   private long groundStart = NEVER;
   private GunAction air;
   private long airStart = NEVER;
   /** When the jump of the current time in the air began, NEVER after walking off a ledge. */
   private long jumpStart = NEVER;
   private long landStart = NEVER;
   private boolean hardLanding;

   private GunAction action;
   private long actionStart = NEVER;
   private UUID actionGun;
   private boolean holding;
   private boolean lowHealth;
   private final Map<GunAction, Long> events = new EnumMap<>(GunAction.class);
   private final Movement firstPerson = new Movement();
   private final Movement thirdPerson = new Movement();

   public GunAction getGround() {
      return this.ground;
   }

   public GunAction getAir() {
      return this.air;
   }

   public GunAction getAction() {
      return this.action;
   }

   public boolean isHolding() {
      return this.holding;
   }

   public void setHolding(boolean holding) {
      this.holding = holding;
   }

   public void setLowHealth(boolean lowHealth) {
      this.lowHealth = lowHealth;
   }

   public void setGround(GunAction next, long now) {
      if (this.ground != next) {
         this.ground = next;
         this.groundStart = now;
      }
   }

   public void jump(long now) {
      this.air = GunAction.JUMP;
      this.airStart = now;
      this.jumpStart = now;
      this.landStart = NEVER;
   }

   public void fall(long now) {
      this.air = GunAction.FALL;
      this.airStart = now;
      this.landStart = NEVER;
   }

   public void land(boolean hard, long now) {
      this.leaveAir();
      this.landStart = now;
      this.hardLanding = hard;
   }

   /** Ends a jump or fall without a landing, for example in water. */
   public void leaveAir() {
      this.air = null;
      this.jumpStart = NEVER;
   }

   /** Starts one of the actions that replace each other: shooting, lifting, dropping, drawing the gun and so on. */
   public void start(GunAction next, UUID gun, long now) {
      this.action = next;
      this.actionStart = now;
      this.actionGun = gun;
   }

   /** The first news of a shot does not say which portal it was. */
   public boolean tellShotSide(GunAction side, long now) {
      if (this.action == GunAction.SHOOT && now - this.actionStart < 1000L) {
         this.action = side;
         return true;
      } else {
         return false;
      }
   }

   /** Starts something that plays on top of whatever else is going on. */
   public void event(GunAction event, long now) {
      this.events.put(event, now);
   }

   /** Whether an action such as shooting is still running, as opposed to carrying something or doing nothing. */
   public boolean isBusy(Map<GunAction, GunAnimation> animations, long now) {
      GunAnimation animation = this.action == null ? null : animations.get(this.action.in(animations));
      return this.holding || animation != null && seconds(now - this.actionStart) <= (double)animation.getLength();
   }

   /** @param gun the gun to draw, because the player can have a second one in the other hand */
   public void addTo(GunPose pose, Map<GunAction, GunAnimation> animations, UUID gun, boolean firstPersonView, long now) {
      (firstPersonView ? this.firstPerson : this.thirdPerson).addTo(pose, animations, now);
      if (this.actionGun == null || gun == null || this.actionGun.equals(gun)) {
         this.addAction(pose, animations, now);
      }

      for (Map.Entry<GunAction, Long> event : this.events.entrySet()) {
         GunAnimation animation = animations.get(event.getKey());
         double time = seconds(now - event.getValue());
         if (animation != null && time >= 0.0 && time <= (double)animation.getLength()) {
            animation.addTo(pose, (float)time);
         }
      }

      if (this.lowHealth) {
         loop(pose, animations.get(GunAction.LOW_HEALTH), now);
      }
   }

   /** The overlays that belong to the gun itself, so they also play on guns nobody is holding. */
   public static void addOverlays(GunPose pose, Map<GunAction, GunAnimation> animations, int lastPortal, long now) {
      loop(pose, animations.get(GunAction.OVERLAY), now);
      if (lastPortal != 0) {
         loop(pose, animations.get(lastPortal < 0 ? GunAction.OVERLAY_PRIMARY : GunAction.OVERLAY_SECONDARY), now);
      }
   }

   private static void loop(GunPose pose, GunAnimation animation, long now) {
      if (animation != null) {
         animation.addTo(pose, (float)(seconds(now) % (double)animation.getLength()));
      }
   }

   private void addAction(GunPose pose, Map<GunAction, GunAnimation> animations, long now) {
      GunAnimation hold = animations.get(GunAction.HOLD);
      double carried = 0.0;
      if (this.action != null) {
         GunAnimation animation = animations.get(this.action.in(animations));
         double time = seconds(Math.max(0L, now - this.actionStart));
         double length = animation == null ? 0.0 : (double)animation.getLength();
         if (animation != null && time <= length) {
            animation.addTo(pose, (float)time);
            return;
         }

         if (this.action == GunAction.LIFT && hold == null && animation != null) {
            // Something is being carried until it is dropped, so loop or stay on the last frame.
            animation.addTo(pose, (float)(animation.isLooping() ? time % length : length));
            return;
         }

         if (animation != null && animation.isHeld() && !this.holding) {
            animation.addTo(pose, (float)length);
            return;
         }

         carried = time - length;
      }

      if (hold != null && (this.holding || this.action == GunAction.LIFT)) {
         hold.addTo(pose, (float)(carried % (double)hold.getLength()));
      }
   }

   private static double seconds(long millis) {
      return (double)millis / 1000.0;
   }

   /** Picks one of the movement animations and fades from the one before. */
   private final class Movement {
      private static final long FADE = 140L;
      private Map<GunAction, GunAnimation> gun;
      private GunAction playing;
      private long start;
      private GunPose shown;
      private GunPose fadeFrom;
      private long fadeStart;

      void addTo(GunPose pose, Map<GunAction, GunAnimation> animations, long now) {
         GunAction next = null;
         long nextStart = NEVER;
         if (GunState.this.air == GunAction.FALL && animations.containsKey(GunAction.FALL)) {
            next = GunAction.FALL;
            nextStart = GunState.this.airStart;
         } else if (GunState.this.air != null && GunState.this.jumpStart != NEVER && animations.containsKey(GunAction.JUMP)) {
            next = GunAction.JUMP;
            nextStart = GunState.this.jumpStart;
         } else if (GunState.this.air == null && GunState.this.landStart != NEVER) {
            GunAction land = (GunState.this.hardLanding ? GunAction.LAND_HARD : GunAction.LAND).in(animations);
            if (land != null && seconds(now - GunState.this.landStart) <= (double)animations.get(land).getLength()) {
               next = land;
               nextStart = GunState.this.landStart;
            }
         }

         if (next == null && GunState.this.ground == GunAction.IDLE && animations.containsKey(GunAction.FIDGET) && !GunState.this.holding) {
            long still = now - Math.max(GunState.this.groundStart, Math.max(GunState.this.actionStart, GunState.this.landStart));
            if (GunState.this.groundStart != NEVER && still >= FIDGET_AFTER) {
               long time = (still - FIDGET_AFTER) % FIDGET_EVERY;
               if (seconds(time) <= (double)animations.get(GunAction.FIDGET).getLength()) {
                  next = GunAction.FIDGET;
                  nextStart = now - time;
               }
            }
         }

         boolean loops = next == null;
         if (loops) {
            // Loops keep running while they are shown, even if what the player does changes to something with the same animation.
            next = GunState.this.ground.in(animations);
            nextStart = next == this.playing ? this.start : now;
         }

         if (this.gun != animations) {
            this.gun = animations;
            this.fadeFrom = null;
            this.shown = null;
         } else if (this.playing != next || this.start != nextStart) {
            this.fadeFrom = this.shown == null ? new GunPose() : this.shown;
            this.fadeStart = now;
         }

         this.playing = next;
         this.start = nextStart;
         GunPose target = new GunPose();
         GunAnimation animation = next == null ? null : animations.get(next);
         if (animation != null) {
            double time = seconds(Math.max(0L, now - nextStart));
            double length = (double)animation.getLength();
            boolean wraps = loops || animation.isLooping() && (next == GunAction.JUMP || next == GunAction.FALL);
            animation.addTo(target, (float)(wraps ? time % length : Math.min(time, length)));
         }

         if (this.fadeFrom != null && now - this.fadeStart < FADE) {
            float amount = (float)Math.max(0L, now - this.fadeStart) / (float)FADE;
            target = GunPose.mix(this.fadeFrom, target, amount * amount * (3.0F - 2.0F * amount));
         } else {
            this.fadeFrom = null;
         }

         this.shown = target;
         pose.add(target);
      }
   }
}
