package net.cpgs.more.client;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.cpgs.anim.GunSliders;
import net.cpgs.anim.GunState;
import net.cpgs.anim.GunToggles;
import net.cpgs.model.CustomModelManager;
import net.cpgs.more.GunLook;
import net.cpgs.more.GunStandTile;
import net.cpgs.more.PlacedGunEntity;
import net.cpgs.more.SkinLock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

/** A gun that nobody holds, on a stand or on the ground, the way it is at this moment. */
public final class ShownGun {
   /** Blocks for a block of the model. */
   static final float SCALE = 0.75F;
   /** How far the middle of a gun is above the place it is drawn at. */
   static final double MIDDLE = 0.15;
   private static final Map<Object, GunState> STATES = new WeakHashMap<>();
   /** Stands for the player in everything that is remembered for players: toggles, sliders and portal colors. */
   public final UUID id;
   public final ItemStack gun;
   public final String skin;
   public final int tint;
   public final GunState state;
   public final Vector3d center;
   public final float yaw;
   public final float pitch;
   public final float roll;
   public final float size;

   private ShownGun(Object place, UUID id, ItemStack gun, GunLook look, Vector3d center, float yaw, float pitch, float roll, float size) {
      GunLook locked = SkinLock.getLook(gun);
      GunLook used = locked != null && ShownGuns.canShow(locked.skin) ? locked : look;
      this.id = id;
      this.gun = gun;
      this.skin = !used.skin.isEmpty() && ShownGuns.canShow(used.skin) ? used.skin : "default";
      this.tint = used.tint;
      this.state = stateOf(place);
      this.center = center;
      this.yaw = yaw;
      this.pitch = pitch;
      this.roll = roll;
      this.size = size;
      GunToggles.onRemote(id, this.skin, used.toggles);
      GunSliders.onRemote(id, this.skin, used.sliders);
   }

   static ShownGun of(GunStandTile stand, float partialTicks) {
      UUID id = new UUID(0x63706773L, stand.getBlockPos().asLong());
      return new ShownGun(stand, id, stand.getGun(), stand.getLook(), stand.getGunPosition(), stand.getShownYaw(partialTicks), stand.getShownPitch(partialTicks), 0.0F, stand.getSize());
   }

   static ShownGun of(PlacedGunEntity gun) {
      return new ShownGun(gun, gun.getUUID(), gun.getGun(), gun.getLook(), gun.getCenter(), gun.getYaw(), gun.getPitch(), gun.getRoll(), gun.getSize());
   }

   static ShownGun preview(Object place, ItemStack gun, GunLook look, Vector3d center, float yaw, float pitch, float roll) {
      return new ShownGun(place, new UUID(0x63706773L, -1L), gun, look, center, yaw, pitch, roll, 1.0F);
   }

   static GunState stateOf(Object place) {
      return STATES.computeIfAbsent(place, key -> new GunState());
   }

   public Vector3d getLook() {
      return Vector3d.directionFromRotation(this.pitch, this.yaw);
   }

   /** Where a part of the gun is in the world. @param part a point in Blockbench's pixels, or null for the front of the gun */
   public Vector3d getPosition(float[] part) {
      double[] place = CustomModelManager.getPlaceOnGround(this.skin, part);
      Vector3f point = new Vector3f((float)place[0], (float)(place[1] - MIDDLE), (float)place[2]);
      point.mul(SCALE * this.size);
      // The same turns as in ShownGuns.draw, the last one first.
      point.transform(turn(Vector3f.ZP, this.roll));
      point.transform(turn(Vector3f.XP, -this.pitch));
      point.transform(turn(Vector3f.YP, 180.0F - this.yaw));
      return this.center.add((double)point.x(), (double)point.y(), (double)point.z());
   }

   private static Quaternion turn(Vector3f axis, float degrees) {
      return axis.rotationDegrees(degrees);
   }
}
