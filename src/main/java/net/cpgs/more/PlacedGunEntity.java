package net.cpgs.more;

import net.cpgs.more.client.MoreClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.Pose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkHooks;
import net.minecraftforge.items.ItemHandlerHelper;
import net.portalmod.common.items.WrenchItem;
import net.portalmod.common.sorted.portalgun.PortalGun;

/** A portal gun that lies, leans or hangs anywhere, turned any way. */
public class PlacedGunEntity extends Entity {
   public static final float WIDTH = 0.6F;
   public static final float HEIGHT = 0.3F;
   private static final DataParameter<ItemStack> GUN = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.ITEM_STACK);
   private static final DataParameter<String> SKIN = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.STRING);
   private static final DataParameter<Integer> TINT = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.INT);
   // Not the rotation every entity has, because the game only sends that in steps of 1.4 degrees.
   private static final DataParameter<Float> YAW = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.FLOAT);
   private static final DataParameter<Float> PITCH = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.FLOAT);
   private static final DataParameter<Float> ROLL = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.FLOAT);
   private static final DataParameter<Float> SIZE = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.FLOAT);
   private static final DataParameter<Boolean> LOCKED = EntityDataManager.defineId(PlacedGunEntity.class, DataSerializers.BOOLEAN);

   public PlacedGunEntity(EntityType<? extends PlacedGunEntity> type, World level) {
      super(type, level);
      this.setNoGravity(true);
   }

   /** @param center where the middle of the gun is */
   public PlacedGunEntity(World level, ItemStack gun, String skin, int tint, Vector3d center, float yaw, float pitch, float roll, float size) {
      this(MoreContent.PLACED_GUN.get(), level);
      this.entityData.set(GUN, gun);
      this.entityData.set(SKIN, SkinLock.isValid(skin) ? skin : "");
      this.entityData.set(TINT, tint);
      this.setPose(center, yaw, pitch, roll, size);
   }

   @Override
   protected void defineSynchedData() {
      this.entityData.define(GUN, ItemStack.EMPTY);
      this.entityData.define(SKIN, "");
      this.entityData.define(TINT, 0);
      this.entityData.define(YAW, 0.0F);
      this.entityData.define(PITCH, 0.0F);
      this.entityData.define(ROLL, 0.0F);
      this.entityData.define(SIZE, 1.0F);
      this.entityData.define(LOCKED, false);
   }

   public ItemStack getGun() {
      return this.entityData.get(GUN);
   }

   public String getSkin() {
      return this.entityData.get(SKIN);
   }

   public int getTint() {
      return this.entityData.get(TINT);
   }

   public float getYaw() {
      return this.entityData.get(YAW);
   }

   public float getPitch() {
      return this.entityData.get(PITCH);
   }

   public float getRoll() {
      return this.entityData.get(ROLL);
   }

   public float getSize() {
      return this.entityData.get(SIZE);
   }

   public Vector3d getCenter() {
      return this.position().add(0.0, (double)(HEIGHT * this.getSize() / 2.0F), 0.0);
   }

   private void setPose(Vector3d center, float yaw, float pitch, float roll, float size) {
      size = MathHelper.clamp(GunStandTile.finite(size, 1.0F), 0.25F, 4.0F);
      this.entityData.set(YAW, MathHelper.wrapDegrees(GunStandTile.finite(yaw, 0.0F)));
      this.entityData.set(PITCH, MathHelper.clamp(GunStandTile.finite(pitch, 0.0F), -90.0F, 90.0F));
      this.entityData.set(ROLL, MathHelper.wrapDegrees(GunStandTile.finite(roll, 0.0F)));
      this.entityData.set(SIZE, size);
      this.setPos(center.x, center.y - (double)(HEIGHT * size / 2.0F), center.z);
   }

   @Override
   public EntitySize getDimensions(Pose pose) {
      return EntitySize.scalable(WIDTH, HEIGHT).scale(this.getSize());
   }

   @Override
   public void onSyncedDataUpdated(DataParameter<?> parameter) {
      super.onSyncedDataUpdated(parameter);
      if (SIZE.equals(parameter)) {
         Vector3d position = this.position();
         this.refreshDimensions();
         this.setPos(position.x, position.y, position.z);
      }
   }

   // ------------------------------------------------------------------ settings

   public CompoundNBT getSettings() {
      Vector3d center = this.getCenter();
      CompoundNBT tag = new CompoundNBT();
      tag.putFloat("Yaw", this.getYaw());
      tag.putFloat("Pitch", this.getPitch());
      tag.putFloat("Roll", this.getRoll());
      tag.putFloat("Size", this.getSize());
      tag.putDouble("X", center.x);
      tag.putDouble("Y", center.y);
      tag.putDouble("Z", center.z);
      tag.putBoolean("Locked", this.entityData.get(LOCKED));
      return tag;
   }

   /** @return whether the new place was close enough to the old one */
   public boolean setSettings(CompoundNBT tag) {
      Vector3d center = new Vector3d(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
      // Written so that a place that is not a number fails as well.
      if (!(center.distanceTo(this.getCenter()) < 8.0)) {
         return false;
      }

      this.setPose(center, tag.getFloat("Yaw"), tag.getFloat("Pitch"), tag.getFloat("Roll"), tag.getFloat("Size"));
      this.entityData.set(LOCKED, tag.getBoolean("Locked"));
      return true;
   }

   // ------------------------------------------------------------------ picking it up

   @Override
   public ActionResultType interact(PlayerEntity player, Hand hand) {
      if (hand != Hand.MAIN_HAND) {
         return ActionResultType.PASS;
      }

      if (WrenchItem.usedWrench(player, hand)) {
         if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MoreClient.openPlacedGun(this));
         }
      } else if (!this.level.isClientSide) {
         this.take(player);
      }

      return ActionResultType.sidedSuccess(this.level.isClientSide);
   }

   public void take(PlayerEntity player) {
      if (this.removed) {
         return;
      }

      if (this.entityData.get(LOCKED)) {
         player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.gun_locked"), true);
         return;
      }

      ItemStack gun = this.getGun().copy();
      this.remove();
      if (!gun.isEmpty()) {
         ItemHandlerHelper.giveItemToPlayer(player, gun);
      }
   }

   @Override
   public boolean hurt(DamageSource source, float amount) {
      if (this.level.isClientSide || this.removed || this.isInvulnerableTo(source)) {
         return false;
      }

      boolean creative = source.isCreativePlayer();
      if (this.entityData.get(LOCKED) && !creative) {
         return false;
      }

      ItemStack gun = this.getGun().copy();
      this.remove();
      if (!creative && !gun.isEmpty()) {
         this.spawnAtLocation(gun);
      }

      return true;
   }

   @Override
   public boolean isPickable() {
      return !this.removed;
   }

   @Override
   public ItemStack getPickedResult(RayTraceResult target) {
      ItemStack gun = this.getGun().copy();
      if (gun.getItem() instanceof PortalGun) {
         PortalGun.onDuplicate(gun);
      }

      return gun;
   }

   // ------------------------------------------------------------------ saving

   @Override
   protected void addAdditionalSaveData(CompoundNBT tag) {
      tag.put("Settings", this.getSettings());
      tag.put("Gun", this.getGun().save(new CompoundNBT()));
      tag.putString("Skin", this.getSkin());
      tag.putInt("Tint", this.getTint());
   }

   @Override
   protected void readAdditionalSaveData(CompoundNBT tag) {
      CompoundNBT settings = tag.getCompound("Settings");
      this.entityData.set(GUN, ItemStack.of(tag.getCompound("Gun")));
      this.entityData.set(SKIN, tag.getString("Skin"));
      this.entityData.set(TINT, tag.getInt("Tint"));
      this.entityData.set(LOCKED, settings.getBoolean("Locked"));
      Vector3d center = new Vector3d(settings.getDouble("X"), settings.getDouble("Y"), settings.getDouble("Z"));
      float size = settings.contains("Size") ? settings.getFloat("Size") : 1.0F;
      if (!settings.contains("X") || !(center.distanceTo(this.position()) < 8.0)) {
         // Summoned by a command, or moved by a tool that copies buildings.
         center = this.position().add(0.0, (double)(HEIGHT * size / 2.0F), 0.0);
      }

      this.setPose(center, settings.getFloat("Yaw"), settings.getFloat("Pitch"), settings.getFloat("Roll"), size);
   }

   @Override
   public IPacket<?> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
