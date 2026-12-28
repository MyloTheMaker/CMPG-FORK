package net.cpgs.model;

import java.util.Collections;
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
 * color.lamp              changes the colour of the lamp, halo and beam that are called the same, and of everything inside it:
 *                         turning it around X goes round the rainbow, moving it adds red, green and blue (up to 255), and its
 *                         size is how colourful (X) and how bright (Y) it is
 * camera                  its rotation tilts the view of the player
 * </pre>
 */
public final class SpecialPart {
   private static final Pattern NUMBERED = Pattern.compile("(light|spotlight|halo|beam)\\.(\\d{1,3})(?:\\.([0-9a-f]{6}))?(?:\\.(.*))?");
   private static final Pattern PLAIN = Pattern.compile("(hand_right|hand_left|camera)\\d*");

   private static final Pattern CHANGER = Pattern.compile("colou?r\\.(.*[^\\d.].*)");

   public enum Kind {
      LIGHT, SPOTLIGHT, HALO, BEAM, COLOR, HAND_RIGHT, HAND_LEFT, CAMERA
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
   /** The colour changers that belong to this part. */
   List<SpecialPart> changers = Collections.emptyList();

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

      Matcher changer = CHANGER.matcher(text);
      if (changer.matches()) {
         return new SpecialPart(Kind.COLOR, 0, -1, changer.group(1), origin, chain);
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
         GunPose.Bone bone = pose == null || group.changesColor ? null : pose.get(group.uuid);
         if (bone != null) {
            strength *= Math.max(0.0F, (bone.scale[0] + bone.scale[1] + bone.scale[2]) / 3.0F);
         }
      }

      return Math.min(1.0F, strength);
   }

   static boolean changesColor(String name) {
      return CHANGER.matcher(name.trim().toLowerCase(Locale.ROOT)).matches();
   }

   /** The colour this part has now, if it normally has this one. */
   public int paint(int color, GunPose pose) {
      return paint(color, this.changers, pose);
   }

   static int paint(int color, List<SpecialPart> changers, GunPose pose) {
      if (pose == null) {
         return color;
      }

      for (int i = 0; i < changers.size(); i++) {
         GunPose.Bone bone = pose.get(changers.get(i).getUuid());
         if (bone != null) {
            color = paint(color, bone.rotation[0], bone.scale[0], bone.scale[1], bone.position);
         }
      }

      return color;
   }

   /** The animator does the same, see paint in studio/index.html. */
   static int paint(int color, float turn, float colorful, float bright, float[] add) {
      float[] rgb = new float[]{(float)(color >> 16 & 255), (float)(color >> 8 & 255), (float)(color & 255)};
      float most = Math.max(rgb[0], Math.max(rgb[1], rgb[2]));
      float least = Math.min(rgb[0], Math.min(rgb[1], rgb[2]));
      float range = most - least;
      float hue = range <= 0.0F ? 0.0F : most == rgb[0] ? (rgb[1] - rgb[2]) / range : most == rgb[1] ? 2.0F + (rgb[2] - rgb[0]) / range : 4.0F + (rgb[0] - rgb[1]) / range;
      hue += turn / 60.0F;
      range = Math.min(most, range * Math.max(0.0F, colorful));
      int result = 0;

      for (int i = 0; i < 3; i++) {
         // How far this colour is from the one that is brightest at the moment, on a circle of 6.
         float away = hue - (float)(i * 2);
         away -= 6.0F * (float)Math.floor((double)(away / 6.0F));
         away = Math.min(away, 6.0F - away);
         float value = (most - range * Math.max(0.0F, Math.min(1.0F, away - 1.0F))) * Math.max(0.0F, bright) + add[i];
         result = result << 8 | Math.max(0, Math.min(255, Math.round(value)));
      }

      return result;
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
