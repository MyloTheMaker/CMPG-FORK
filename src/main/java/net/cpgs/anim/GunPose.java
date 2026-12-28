package net.cpgs.anim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Offsets from the rest pose for each bone (Blockbench group), keyed by group UUID. */
public final class GunPose {
   private static final Bone REST = new Bone();
   private final Map<String, Bone> bones = new HashMap<>();

   public Bone get(String boneUuid) {
      return boneUuid == null ? null : this.bones.get(boneUuid);
   }

   public Bone getOrCreate(String boneUuid) {
      return this.bones.computeIfAbsent(boneUuid, key -> new Bone());
   }

   void add(GunPose other) {
      other.bones.forEach((uuid, added) -> {
         Bone bone = this.getOrCreate(uuid);

         for (int axis = 0; axis < 3; axis++) {
            bone.rotation[axis] += added.rotation[axis];
            bone.position[axis] += added.position[axis];
            bone.scale[axis] *= added.scale[axis];
         }

         bone.presence = Math.max(bone.presence, added.presence);
      });
   }

   /** @param amount 0 gives the first pose, 1 the second */
   static GunPose mix(GunPose from, GunPose to, float amount) {
      GunPose result = new GunPose();
      Set<String> uuids = new HashSet<>(from.bones.keySet());
      uuids.addAll(to.bones.keySet());

      for (String uuid : uuids) {
         Bone a = from.bones.getOrDefault(uuid, REST);
         Bone b = to.bones.getOrDefault(uuid, REST);
         Bone mixed = result.getOrCreate(uuid);

         for (int axis = 0; axis < 3; axis++) {
            mixed.rotation[axis] = a.rotation[axis] + (b.rotation[axis] - a.rotation[axis]) * amount;
            mixed.position[axis] = a.position[axis] + (b.position[axis] - a.position[axis]) * amount;
            mixed.scale[axis] = a.scale[axis] + (b.scale[axis] - a.scale[axis]) * amount;
         }

         mixed.presence = a.presence + (b.presence - a.presence) * amount;
      }

      return result;
   }

   public static final class Bone {
      /** Degrees, added to the group's own rotation. */
      public final float[] rotation = new float[]{0.0F, 0.0F, 0.0F};
      /** Pixels, in the space of the parent group. */
      public final float[] position = new float[]{0.0F, 0.0F, 0.0F};
      public final float[] scale = new float[]{1.0F, 1.0F, 1.0F};
      /** 1 while an animation that moves this bone is playing, 0 if there is none. Hands are only shown with one. */
      public float presence;
   }
}
