package net.cpgs.anim;

import java.util.HashMap;
import java.util.Map;

/** Offsets from the rest pose for each bone (Blockbench group), keyed by group UUID. */
public final class GunPose {
   private final Map<String, Bone> bones = new HashMap<>();

   public Bone get(String boneUuid) {
      return boneUuid == null ? null : this.bones.get(boneUuid);
   }

   Bone getOrCreate(String boneUuid) {
      return this.bones.computeIfAbsent(boneUuid, key -> new Bone());
   }

   public static final class Bone {
      /** Degrees, added to the group's own rotation. */
      public final float[] rotation = new float[]{0.0F, 0.0F, 0.0F};
      /** Pixels, in the space of the parent group. */
      public final float[] position = new float[]{0.0F, 0.0F, 0.0F};
      public final float[] scale = new float[]{1.0F, 1.0F, 1.0F};
   }
}
