package net.cpgs.anim;

import java.util.Locale;

/** The portal gun actions PortalMod animates. The lower-case name is what the Blockbench animation has to be called. */
public enum GunAction {
   SHOOT,
   FIZZLE,
   LIFT,
   DROP;

   /** Accepts "shoot" as well as Bedrock style names such as "animation.portal_gun.shoot". */
   public static GunAction fromAnimationName(String name) {
      if (name == null) {
         return null;
      }

      String key = name.trim().toLowerCase(Locale.ROOT);
      key = key.substring(key.lastIndexOf('.') + 1);

      for (GunAction action : values()) {
         if (action.name().toLowerCase(Locale.ROOT).equals(key)) {
            return action;
         }
      }

      return null;
   }
}
