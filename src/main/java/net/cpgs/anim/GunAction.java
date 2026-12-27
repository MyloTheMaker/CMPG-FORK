package net.cpgs.anim;

import java.util.Locale;
import java.util.Map;

/**
 * Everything a custom gun can animate. The Blockbench animation has to be called like the constant in lower case, or
 * like one of the other names. A gun without an animation uses the one of the fallback instead, if it has that.
 */
public enum GunAction {
   // What the player does with the gun
   SHOOT(null),
   SHOOT_PRIMARY(SHOOT, "shoot_left", "shoot_blue"),
   SHOOT_SECONDARY(SHOOT, "shoot_right", "shoot_orange"),
   MISS(null, "shoot_fail"),
   LIFT(null, "grab"),
   HOLD(null, "holding", "carry"),
   DROP(null, "release"),
   THROW(DROP),
   FIZZLE(null),
   EQUIP(null, "draw"),
   INSPECT(null),
   // What happens to the player
   HURT(null, "damage"),
   TELEPORT(null, "portal"),
   // How the player moves, one at a time
   IDLE(null),
   FIDGET(null, "bored"),
   WALK(IDLE, "walking"),
   WALK_BACK(WALK, "walk_backwards"),
   STRAFE_LEFT(WALK),
   STRAFE_RIGHT(WALK),
   SPRINT(WALK, "run", "running", "sprinting"),
   SNEAK(IDLE, "crouch", "sneaking"),
   SNEAK_WALK(SNEAK, "crouch_walk"),
   WATER(IDLE, "float"),
   SWIM(WATER, "swimming"),
   CLIMB(IDLE, "climbing"),
   FLY(IDLE, "flying"),
   GLIDE(FLY, "elytra"),
   RIDE(IDLE, "riding"),
   JUMP(null, "jumping"),
   FALL(null, "falling"),
   LAND(null, "landing"),
   LAND_HARD(LAND),
   // Always running, on top of everything else
   OVERLAY(null, "constant"),
   OVERLAY_PRIMARY(null, "overlay_left", "overlay_blue"),
   OVERLAY_SECONDARY(null, "overlay_right", "overlay_orange"),
   LOW_HEALTH(null, "overlay_low_health");

   private final GunAction fallback;
   private final String[] otherNames;

   GunAction(GunAction fallback, String... otherNames) {
      this.fallback = fallback;
      this.otherNames = otherNames;
   }

   /** This action or the closest one the gun has an animation for, null if there is none. */
   public GunAction in(Map<GunAction, GunAnimation> animations) {
      GunAction action = this;

      while (action != null && !animations.containsKey(action)) {
         action = action.fallback;
      }

      return action;
   }

   public boolean isShot() {
      return this == SHOOT || this == SHOOT_PRIMARY || this == SHOOT_SECONDARY;
   }

   /** Accepts "shoot" as well as Bedrock style names such as "animation.portal_gun.shoot". */
   public static GunAction fromAnimationName(String name) {
      if (name == null) {
         return null;
      }

      String key = name.trim().toLowerCase(Locale.ROOT);
      key = key.substring(key.lastIndexOf('.') + 1).replace(' ', '_').replace('-', '_');

      for (GunAction action : values()) {
         if (action.name().toLowerCase(Locale.ROOT).equals(key)) {
            return action;
         }

         for (String other : action.otherNames) {
            if (other.equals(key)) {
               return action;
            }
         }
      }

      return null;
   }
}
