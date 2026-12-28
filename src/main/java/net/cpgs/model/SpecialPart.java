package net.cpgs.model;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cpgs.anim.GunPose;

/**
 * A group in the model that does something because of its name. It is animated like every other group:
 * <pre>
 * light.12.lamp           lights up the world around it, up to 15
 * spotlight.14.torch      lights up what the player points at
 * halo.10.core            a soft glow of 10 pixels, always facing the viewer
 * beam.40.torch           a beam of light, 40 pixels long, along the group's -Z
 * halo.10.ffcc88.core     all of them can have their own colour. Without one it is the colour of the portal
 * hand_right, hand_left   the player's own arm, only in first person and while an animation moves it
 * camera                  its rotation tilts the view of the player
 * </pre>
 */
public final class SpecialPart {
   private static final Pattern NUMBERED = Pattern.compile("(light|spotlight|halo|beam)\\.(\\d{1,3})(?:\\.([0-9a-f]{6}))?(?:\\.(.*))?");
   private static final Pattern PLAIN = Pattern.compile("(hand_right|hand_left|camera)\\d*");

   public enum Kind {
      LIGHT, SPOTLIGHT, HALO, BEAM, HAND_RIGHT, HAND_LEFT, CAMERA
   }

   public final Kind kind;
   public final int amount;
   /** Red, green and blue, or -1 for the colour of the portal. */
   public final int color;
   /** The last part of the name. A lamp and its halo that share it belong together. */
   public final String name;
   final float[] origin;
   /** From the outermost group to this one. */
   final List<CustomPortalGunModel.GroupTransform> chain;
   CustomPortalGunModel model;

   private SpecialPart(Kind kind, int amount, int color, String name, float[] origin, List<CustomPortalGunModel.GroupTransform> chain) {
      this.kind = kind;
      this.amount = amount;
      this.color = color;
      this.name = name;
      this.origin = origin;
      this.chain = chain;
   }

   /** Returns null for all normal groups. */
   static SpecialPart read(String name, float[] origin, List<CustomPortalGunModel.GroupTransform> chain) {
      String text = name.trim().toLowerCase(Locale.ROOT);
      Matcher plain = PLAIN.matcher(text);
      if (plain.matches()) {
         return new SpecialPart(Kind.valueOf(plain.group(1).toUpperCase(Locale.ROOT)), 0, -1, "", origin, chain);
      }

      Matcher numbered = NUMBERED.matcher(text);
      if (!numbered.matches()) {
         return null;
      }

      int color = numbered.group(3) == null ? -1 : Integer.parseInt(numbered.group(3), 16);
      return new SpecialPart(Kind.valueOf(numbered.group(1).toUpperCase(Locale.ROOT)), Integer.parseInt(numbered.group(2)), color, numbered.group(4) == null ? "" : numbered.group(4), origin, chain);
   }

   public String getUuid() {
      return this.chain.get(this.chain.size() - 1).uuid;
   }

   /** The scale of this group and all around it: 0 is off, 1 is as bright as its name says. */
   public float getStrength(GunPose pose) {
      float strength = 1.0F;

      for (CustomPortalGunModel.GroupTransform group : this.chain) {
         GunPose.Bone bone = pose == null ? null : pose.get(group.uuid);
         if (bone != null) {
            strength *= Math.max(0.0F, (bone.scale[0] + bone.scale[1] + bone.scale[2]) / 3.0F);
         }
      }

      return Math.min(1.0F, strength);
   }

   /** Where it is now, as if the model was built around 8, 8, 8. */
   public float[] getPlace(GunPose pose) {
      return this.model.aroundTheMiddle(this.getPosition(pose));
   }

   /** Where it is now, in Blockbench's pixels. */
   float[] getPosition(GunPose pose) {
      return CustomPortalGunModel.applyGroupTransforms(this.origin, this.chain, pose);
   }
}
