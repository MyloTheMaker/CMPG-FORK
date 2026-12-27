package net.cpgs.anim;

import java.util.Locale;

/** Everything a custom gun can animate. The first name is what the Blockbench animation has to be called, the others work too. */
public enum GunAction {
   SHOOT("shoot"),
   FIZZLE("fizzle"),
   LIFT("lift"),
   DROP("drop"),
   IDLE("idle"),
   JUMP("jump", "jumping"),
   FALL("fall", "falling"),
   LAND("land", "landing"),
   /** Always running, on top of everything else. */
   OVERLAY("overlay", "constant");

   private final String[] names;

   GunAction(String... names) {
      this.names = names;
   }

   /** Accepts "shoot" as well as Bedrock style names such as "animation.portal_gun.shoot". */
   public static GunAction fromAnimationName(String name) {
      if (name == null) {
         return null;
      }

      String key = name.trim().toLowerCase(Locale.ROOT);
      key = key.substring(key.lastIndexOf('.') + 1);

      for (GunAction action : values()) {
         for (String accepted : action.names) {
            if (accepted.equals(key)) {
               return action;
            }
         }
      }

      return null;
   }
}
