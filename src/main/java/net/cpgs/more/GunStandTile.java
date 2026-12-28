package net.cpgs.more;

import net.minecraft.util.SoundEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.cpgs.more.client.ShownGuns;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.items.ItemHandlerHelper;
import net.portalmod.common.sorted.antline.indicator.IndicatorActivated;
import net.portalmod.common.sorted.antline.indicator.IndicatorInfo;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalPlacer;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.SPortalGunFailShotPacket;
import net.portalmod.core.init.GameRuleInit;
import net.portalmod.core.init.PacketInit;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.math.Vec3;
import net.portalmod.core.util.ModUtil;

public class GunStandTile extends TileEntity implements ITickableTileEntity {
   /** What the stand does with a redstone signal. */
   public static final int FIRE = 0;
   public static final int REPEAT = 1;
   public static final int TURN = 2;
   public static final int SPIN = 3;
   public static final int STILL = 4;
   public static final int WATCH = 5;
   public static final int LIFT = 6;
   public static final int MODES = 7;
   /** Which portal it fires. */
   public static final int LEFT = 0;
   public static final int RIGHT = 1;
   public static final int BOTH = 2;
   /** How far the pistons slide out, in pixels: both together, and the lower one alone. */
   public static final float RISE = 11.5F;
   public static final float LOWER_PISTON = 6.5F;
   /** The joint the head tilts around, in pixels. */
   public static final float PIVOT = 4.5F;
   /** Roughly from there to the middle of a gun. */
   private static final double ABOVE_PIVOT = 5.3 / 16.0;
   private static final double RANGE = 200.0;
   private static final int SHOT_EVENT = 1;

   private ItemStack gun = ItemStack.EMPTY;
   private GunLook look = GunLook.NONE;
   private float yaw;
   private float pitch;
   private float height = 0.6F;
   private float powerHeight = 0.6F;
   private float size = 1.0F;
   private int mode = FIRE;
   private int side = LEFT;
   private int interval = 60;
   private float turn = 90.0F;
   private boolean copies;
   /** How the claws hold the gun: moved forward, to the right and up in pixels, then turned like a player turns. */
   private float gripForward;
   private float gripSide;
   private float gripUp;
   private float gunTurn;
   private float gunTilt;
   private float gunRoll;
   /** Further open, or tighter below 0, in pixels. */
   private float claws;
   private boolean locked;
   /** Taken by walking up to it, and not only by a click. */
   private boolean walkUp;
   /** False until everybody has stepped away, so that nobody gets back what they just put there. */
   private boolean armed;
   private boolean closesPortals;
   /** True for a signal while the gun is there, false for a signal after somebody took it. */
   private boolean signalWithGun;
   private boolean taken;
   private boolean lastWasLeft;
   private int timer;
   /** The rest is worked out on both sides, so that shots start where the gun is seen. How far the head is up, 0 to 1. */
   private float lift;
   private float liftBefore;
   /** Counts down from 1 while the claws open and close. */
   private float clawMove;
   private float clawMoveBefore;
   private float grip;
   private float gripBefore;
   private boolean held;
   private float shownYaw = Float.NaN;
   private float shownYawBefore;
   private float shownPitch;
   private float shownPitchBefore;

   public GunStandTile() {
      super(MoreContent.STAND_TILE.get());
   }

   public ItemStack getGun() {
      return this.gun;
   }

   /** How far the head is up, in pixels. */
   public float getRise(float partialTicks) {
      return MathHelper.lerp(partialTicks, this.liftBefore, this.lift) * RISE;
   }

   /** How far the claws are turned outwards, in degrees. */
   public float getOpening(float partialTicks) {
      return MathHelper.sin(MathHelper.lerp(partialTicks, this.clawMoveBefore, this.clawMove) * (float)Math.PI) * 28.0F;
   }

   /** 0 with the claws where they belong, 1 with the claws at the gun. */
   public float getGrip(float partialTicks) {
      return MathHelper.lerp(partialTicks, this.gripBefore, this.grip);
   }

   public GunLook getLook() {
      return this.look;
   }

   public float getSize() {
      return this.size;
   }

   public void setYaw(float yaw) {
      this.yaw = MathHelper.wrapDegrees(yaw);
      this.sync();
   }

   public float getShownYaw(float partialTicks) {
      return Float.isNaN(this.shownYaw) ? this.yaw : this.shownYawBefore + (this.shownYaw - this.shownYawBefore) * partialTicks;
   }

   public float getShownPitch(float partialTicks) {
      return Float.isNaN(this.shownYaw) ? this.pitch : this.shownPitchBefore + (this.shownPitch - this.shownPitchBefore) * partialTicks;
   }

   // ------------------------------------------------------------------ the gun

   /** @param look what the player has selected, because servers do not know about custom skins */
   public void put(ItemStack stack, GunLook look) {
      PortalGun.addUUID(stack);
      PortalGun.setHolding(stack, false);
      ((PortalGun)stack.getItem()).addDefaultNbt(stack.getOrCreateTag());
      this.gun = stack;
      this.look = look;
      this.taken = false;
      this.armed = false;
      this.playSound(SoundInit.PORTALGUN_DROP.get());
      this.playPiston(SoundEvents.PISTON_EXTEND);
      this.sync();
   }

   public void take(PlayerEntity player) {
      if (this.gun.isEmpty()) {
         return;
      }

      if (this.locked) {
         player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.gun_locked"), true);
         return;
      }

      if (this.copies) {
         if (hasGun(player)) {
            player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.has_gun"), true);
            return;
         }

         ItemStack copy = this.gun.copy();
         PortalGun.onDuplicate(copy);
         copy.getOrCreateTag().putInt("LastPortal", 0);
         ItemHandlerHelper.giveItemToPlayer(player, copy);
      } else {
         ItemHandlerHelper.giveItemToPlayer(player, this.gun);
         this.gun = ItemStack.EMPTY;
         this.playPiston(SoundEvents.PISTON_CONTRACT);
      }

      this.taken = true;
      this.sync();
   }

   private static boolean hasGun(PlayerEntity player) {
      return player.getOffhandItem().getItem() instanceof PortalGun || player.inventory.items.stream().anyMatch(stack -> stack.getItem() instanceof PortalGun);
   }

   /** Like in Portal: whoever comes close gets the gun. */
   private void giveToVisitor() {
      List<PlayerEntity> close = this.level.getEntitiesOfClass(PlayerEntity.class, new AxisAlignedBB(this.worldPosition).inflate(0.6, 1.0, 0.6), player -> player.isAlive() && !player.isSpectator());
      if (close.isEmpty()) {
         this.armed = true;
      } else if (this.armed) {
         for (PlayerEntity player : close) {
            if (!this.copies || !hasGun(player)) {
               this.take(player);
               return;
            }
         }
      }
   }

   // ------------------------------------------------------------------ redstone

   @Override
   public void tick() {
      if (this.level == null) {
         return;
      }

      this.move();
      if (this.level.isClientSide) {
         return;
      }

      BlockState state = this.getBlockState();
      if (!(state.getBlock() instanceof GunStandBlock)) {
         return;
      }

      boolean before = state.getValue(GunStandBlock.POWERED);
      boolean powered = this.level.hasNeighborSignal(this.worldPosition) || this.hasActiveIndicators();
      boolean signal = this.signalWithGun ? !this.gun.isEmpty() : this.taken;
      if (powered != before || signal != state.getValue(GunStandBlock.SIGNAL)) {
         this.level.setBlock(this.worldPosition, state.setValue(GunStandBlock.POWERED, powered).setValue(GunStandBlock.SIGNAL, signal), 3);
      }

      if (before && !powered && this.closesPortals && PortalGun.fizzleGunItem(this.gun)) {
         this.playSound(SoundInit.PORTALGUN_FIZZLE.get());
         this.sync();
      }

      if (this.walkUp && !this.locked && !this.gun.isEmpty() && this.level.getGameTime() % 4L == 0L) {
         this.giveToVisitor();
      }

      if (!powered || this.gun.isEmpty()) {
         this.timer = 0;
      } else if (this.mode == FIRE) {
         if (!before) {
            this.fire();
         }
      } else if (this.mode == REPEAT) {
         if (this.timer == 0) {
            this.fire();
         }

         this.timer = (this.timer + 1) % this.interval;
      } else if (this.mode == TURN) {
         // Turns, waits, fires and waits again, like the first stand with a gun in Portal.
         if (this.timer == 0) {
            this.setYaw(this.yaw + this.turn);
         } else if (this.timer == this.interval / 2) {
            this.fire();
         }

         this.timer = (this.timer + 1) % this.interval;
      }
   }

   /** Everything goes to where it should be a little further every tick. Without a gun, that is folded down. */
   private void move() {
      boolean here = !this.gun.isEmpty();
      BlockState state = this.getBlockState();
      boolean powered = state.getBlock() instanceof GunStandBlock && state.getValue(GunStandBlock.POWERED);
      // Folded, it stands straight on its base.
      float wantYaw = here ? this.yaw : (float)Math.round(this.yaw / 90.0F) * 90.0F;
      float wantPitch = here ? this.pitch : 0.0F;
      float wantLift = here ? powered ? this.powerHeight : this.height : 0.0F;
      if (here && this.mode == LIFT) {
         boolean same = Math.abs(this.powerHeight - this.height) < 0.05F;
         boolean up = this.level.getGameTime() / (long)this.interval % 2L == 0L;
         wantLift = up ? Math.max(this.powerHeight, this.height) : same ? 0.0F : Math.min(this.powerHeight, this.height);
      } else if (here && this.mode == WATCH) {
         Vector3d from = this.getGunPosition();
         PlayerEntity player = this.level.getNearestPlayer(from.x, from.y, from.z, 16.0, false);
         if (player != null) {
            Vector3d way = player.getEyePosition(1.0F).subtract(from);
            wantYaw = (float)Math.toDegrees(Math.atan2(-way.x, way.z));
            wantPitch = (float)-Math.toDegrees(Math.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)));
         }
      }

      // A head that is tilted or large needs room above the base.
      float room = 6.0F * this.size / RISE;
      wantLift = MathHelper.clamp(Math.max(wantLift, Math.abs(MathHelper.sin(wantPitch * ((float)Math.PI / 180.0F))) * room + (here ? (this.size - 1.0F) * 0.12F : 0.0F)), 0.0F, 1.0F);
      if (Float.isNaN(this.shownYaw)) {
         this.shownYaw = wantYaw;
         this.shownPitch = wantPitch;
         this.lift = wantLift;
         this.grip = here ? 1.0F : 0.0F;
         this.held = here;
      } else if (here != this.held) {
         this.held = here;
         this.clawMove = 1.0F;
      }

      this.shownYawBefore = this.shownYaw;
      this.shownPitchBefore = this.shownPitch;
      this.liftBefore = this.lift;
      this.clawMoveBefore = this.clawMove;
      this.gripBefore = this.grip;
      this.shownYaw += here && this.mode == SPIN ? 1.5F : MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - this.shownYaw), -7.5F, 7.5F);
      this.shownPitch += MathHelper.clamp(wantPitch - this.shownPitch, -7.5F, 7.5F);
      float most = this.lift >= room ? 90.0F : (float)Math.toDegrees(Math.asin((double)(this.lift / room)));
      this.shownPitch = MathHelper.clamp(this.shownPitch, -most, most);
      float way = wantLift - this.lift;
      this.lift = Math.abs(way) < 0.002F ? wantLift : this.lift + MathHelper.clamp(way * 0.25F, -0.04F, 0.04F);
      this.clawMove = Math.max(0.0F, this.clawMove - 0.06F);
      this.grip = MathHelper.clamp(this.grip + (here ? 0.06F : -0.12F), 0.0F, 1.0F);
   }

   /** PortalMod's own test elements listen to antline indicators next to them, so the stand does as well. */
   private boolean hasActiveIndicators() {
      List<BlockPos> around = new ArrayList<>();

      for (Direction direction : Direction.values()) {
         around.add(this.worldPosition.relative(direction));
      }

      IndicatorInfo info = IndicatorActivated.checkPositions(this.level, around);
      return info.hasIndicators && info.allIndicatorsActivated;
   }

   public Vector3d getGunPosition() {
      return this.getGunPosition(1.0F, ABOVE_PIVOT);
   }

   public float getClaws() {
      return this.claws;
   }

   /** How the gun is turned in the claws: three rows of three. */
   public double[] getTurnInClaws() {
      return turn(-this.gunTurn, -this.gunTilt, this.gunRoll);
   }

   /** Yaw, pitch and roll of the gun, from those of the head and how the claws hold it. */
   public float[] getGunAngles(float headYaw, float headPitch) {
      if (this.gunTurn == 0.0F && this.gunTilt == 0.0F && this.gunRoll == 0.0F) {
         return new float[]{headYaw, headPitch, 0.0F};
      }

      double[] m = times(turn(180.0F - headYaw, -headPitch, 0.0F), this.getTurnInClaws());
      double up = Math.asin(MathHelper.clamp(-m[5], -1.0, 1.0));
      boolean straight = Math.abs(m[5]) > 0.99999;
      double around = straight ? Math.atan2(-m[6], m[0]) : Math.atan2(m[2], m[8]);
      double roll = straight ? 0.0 : Math.atan2(m[3], m[4]);
      return new float[]{MathHelper.wrapDegrees(180.0F - (float)Math.toDegrees(around)), (float)-Math.toDegrees(up), (float)Math.toDegrees(roll)};
   }

   /** Turns around Y, then X, then Z, like {@link ShownGuns} draws guns. */
   private static double[] turn(float around, float up, float roll) {
      double y = Math.toRadians((double)around);
      double x = Math.toRadians((double)up);
      double z = Math.toRadians((double)roll);
      double sy = Math.sin(y);
      double cy = Math.cos(y);
      double sx = Math.sin(x);
      double cx = Math.cos(x);
      double sz = Math.sin(z);
      double cz = Math.cos(z);
      return new double[]{cy * cz + sy * sx * sz, -cy * sz + sy * sx * cz, sy * cx, cx * sz, cx * cz, -sx, -sy * cz + cy * sx * sz, sy * sz + cy * sx * cz, cy * cx};
   }

   private static double[] times(double[] a, double[] b) {
      double[] result = new double[9];

      for (int row = 0; row < 3; row++) {
         for (int column = 0; column < 3; column++) {
            result[row * 3 + column] = a[row * 3] * b[column] + a[row * 3 + 1] * b[3 + column] + a[row * 3 + 2] * b[6 + column];
         }
      }

      return result;
   }

   /** @param above from the joint to the middle of the gun, in blocks */
   public Vector3d getGunPosition(float partialTicks, double above) {
      double[] m = turn(180.0F - this.getShownYaw(partialTicks), -this.getShownPitch(partialTicks), 0.0F);
      double x = (double)this.gripSide / 16.0;
      double y = above + (double)this.gripUp / 16.0;
      double z = (double)-this.gripForward / 16.0;
      Vector3d way = new Vector3d(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z);
      return Vector3d.atLowerCornerOf(this.worldPosition).add(0.5, (double)(PIVOT + this.getRise(partialTicks)) / 16.0, 0.5).add(way.scale((double)this.size));
   }

   private void playPiston(SoundEvent sound) {
      this.level.playSound(null, this.worldPosition, sound, SoundCategory.BLOCKS, 0.25F, 1.5F);
   }

   /** Does what PortalMod does for a player's shot, without a player. */
   public void fire() {
      if (this.level == null || this.level.isClientSide || !(this.gun.getItem() instanceof PortalGun)) {
         return;
      }

      CompoundNBT tag = this.gun.getOrCreateTag();
      Optional<UUID> uuid = PortalGun.getUUID(this.gun);
      if (!uuid.isPresent()) {
         return;
      }

      boolean left = this.side == LEFT || this.side == BOTH && !this.lastWasLeft;
      if (tag.getString("Locked").equals(left ? "Left" : "Right")) {
         left = !left;
      }

      this.lastWasLeft = left;
      PortalEnd end = left ? PortalEnd.PRIMARY : PortalEnd.SECONDARY;
      this.playSound(left ? SoundInit.PORTALGUN_FIRE_PRIMARY.get() : SoundInit.PORTALGUN_FIRE_SECONDARY.get());
      this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), SHOT_EVENT, left ? 0 : 1);
      float[] angles = this.getGunAngles(this.yaw, this.pitch);
      Vector3d look = Vector3d.directionFromRotation(angles[1], angles[0]);
      BlockRayTraceResult hit = this.aim(this.getGunPosition(), look);
      if (hit.getType() == RayTraceResult.Type.MISS) {
         return;
      }

      Direction face = hit.getDirection();
      Direction up = face.getAxis().isHorizontal() ? Direction.UP : Direction.fromYRot((double)angles[0]);
      String color = tag.getString(left ? "LeftColor" : "RightColor");
      Vec3 place = new Vec3(hit.getLocation());
      boolean overwrite = this.level.getGameRules().getBoolean(GameRuleInit.ALLOW_PORTAL_OVERWRITE);
      PortalEntity portal = PortalPlacer.placePortal(this.level, end, color, uuid.get(), place.clone(), face, up, false, overwrite, null, null);
      if (portal == null) {
         this.level.playSound(null, place.x, place.y, place.z, SoundInit.PORTALGUN_MISS.get(), SoundCategory.BLOCKS, 1.0F, ModUtil.randomSlightSoundPitch());
         PacketInit.INSTANCE.send(PacketDistributor.DIMENSION.with(() -> this.level.dimension()), new SPortalGunFailShotPacket(place, new Vec3(face), new Vec3(up), color));
      } else {
         tag.putInt("LastPortal", left ? -1 : 1);
         this.sync();
      }
   }

   private BlockRayTraceResult aim(Vector3d from, Vector3d look) {
      // Looking into an area that is not loaded would make the server load all of it.
      double range = 8.0;
      while (range < RANGE && this.level.hasChunkAt(new BlockPos(from.add(look.scale(range + 8.0))))) {
         range += 8.0;
      }

      Vector3d to = from.add(look.scale(range));
      BlockRayTraceResult hit = this.clip(from, to);
      if (hit.getType() != RayTraceResult.Type.MISS && hit.getBlockPos().equals(this.worldPosition)) {
         // The stand itself is in the way: go on from where the shot leaves its block.
         Vector3d inside = hit.getLocation().subtract(Vector3d.atLowerCornerOf(this.worldPosition));
         double way = Math.min(leave(inside.x, look.x), Math.min(leave(inside.y, look.y), leave(inside.z, look.z)));
         hit = this.clip(hit.getLocation().add(look.scale(way - 0.001)), to);
      }

      return hit;
   }

   private BlockRayTraceResult clip(Vector3d from, Vector3d to) {
      return PortalGun.customClip(this.level, new RayTraceContext(from, to, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, null));
   }

   private static double leave(double inside, double direction) {
      return Math.abs(direction) < 1.0E-6 ? 9.0 : Math.max(0.0, ((direction > 0.0 ? 1.0 : 0.0) - inside) / direction);
   }

   /** Inside the block, which tells clients that no player fired this shot. */
   private void playSound(SoundEvent sound) {
      this.level.playSound(null, this.worldPosition, sound, SoundCategory.BLOCKS, 1.0F, ModUtil.randomSoundPitch());
   }

   @Override
   public boolean triggerEvent(int id, int value) {
      if (id != SHOT_EVENT) {
         return super.triggerEvent(id, value);
      }

      if (this.level != null && this.level.isClientSide) {
         DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShownGuns.shoot(this, this.gun, value == 0));
      }

      return true;
   }

   // ------------------------------------------------------------------ settings and saving

   public CompoundNBT getSettings() {
      CompoundNBT tag = new CompoundNBT();
      tag.putFloat("Yaw", this.yaw);
      tag.putFloat("Pitch", this.pitch);
      tag.putFloat("Height", this.height);
      tag.putFloat("PowerHeight", this.powerHeight);
      tag.putFloat("Size", this.size);
      tag.putInt("Mode", this.mode);
      tag.putInt("Side", this.side);
      tag.putInt("Interval", this.interval);
      tag.putFloat("Turn", this.turn);
      tag.putBoolean("Copies", this.copies);
      tag.putBoolean("Locked", this.locked);
      tag.putBoolean("SignalWithGun", this.signalWithGun);
      tag.putBoolean("WalkUp", this.walkUp);
      tag.putBoolean("ClosesPortals", this.closesPortals);
      tag.putFloat("GripForward", this.gripForward);
      tag.putFloat("GripSide", this.gripSide);
      tag.putFloat("GripUp", this.gripUp);
      tag.putFloat("GunTurn", this.gunTurn);
      tag.putFloat("GunTilt", this.gunTilt);
      tag.putFloat("GunRoll", this.gunRoll);
      tag.putFloat("Claws", this.claws);
      return tag;
   }

   public void setSettings(CompoundNBT tag) {
      this.yaw = MathHelper.wrapDegrees(finite(tag.getFloat("Yaw"), 0.0F));
      this.pitch = MathHelper.clamp(finite(tag.getFloat("Pitch"), 0.0F), -90.0F, 90.0F);
      this.height = MathHelper.clamp(finite(tag.getFloat("Height"), 0.6F), 0.0F, 1.0F);
      this.powerHeight = tag.contains("PowerHeight") ? MathHelper.clamp(finite(tag.getFloat("PowerHeight"), 0.6F), 0.0F, 1.0F) : this.height;
      this.size = MathHelper.clamp(finite(tag.getFloat("Size"), 1.0F), 0.25F, 4.0F);
      this.mode = MathHelper.clamp(tag.getInt("Mode"), 0, MODES - 1);
      this.side = MathHelper.clamp(tag.getInt("Side"), 0, BOTH);
      this.interval = MathHelper.clamp(tag.getInt("Interval"), 10, 400);
      this.turn = MathHelper.clamp(finite(tag.getFloat("Turn"), 90.0F), -180.0F, 180.0F);
      this.copies = tag.getBoolean("Copies");
      this.locked = tag.getBoolean("Locked");
      this.signalWithGun = tag.getBoolean("SignalWithGun");
      this.walkUp = tag.getBoolean("WalkUp");
      this.closesPortals = tag.getBoolean("ClosesPortals");
      this.gripForward = MathHelper.clamp(finite(tag.getFloat("GripForward"), 0.0F), -8.0F, 8.0F);
      this.gripSide = MathHelper.clamp(finite(tag.getFloat("GripSide"), 0.0F), -4.0F, 4.0F);
      this.gripUp = MathHelper.clamp(finite(tag.getFloat("GripUp"), 0.0F), -2.0F, 8.0F);
      this.gunTurn = MathHelper.wrapDegrees(finite(tag.getFloat("GunTurn"), 0.0F));
      this.gunTilt = MathHelper.clamp(finite(tag.getFloat("GunTilt"), 0.0F), -90.0F, 90.0F);
      this.gunRoll = MathHelper.wrapDegrees(finite(tag.getFloat("GunRoll"), 0.0F));
      this.claws = MathHelper.clamp(finite(tag.getFloat("Claws"), 0.0F), -3.0F, 4.0F);
   }

   static float finite(float value, float otherwise) {
      return Float.isNaN(value) || Float.isInfinite(value) ? otherwise : value;
   }

   public void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 2);
      }
   }

   @Override
   public CompoundNBT save(CompoundNBT tag) {
      tag.put("Settings", this.getSettings());
      tag.put("Gun", this.gun.save(new CompoundNBT()));
      tag.put("Look", this.look.save());
      tag.putBoolean("Taken", this.taken);
      tag.putBoolean("LastWasLeft", this.lastWasLeft);
      return super.save(tag);
   }

   @Override
   public void load(BlockState state, CompoundNBT tag) {
      super.load(state, tag);
      if (tag.contains("Settings")) {
         this.setSettings(tag.getCompound("Settings"));
      }

      this.gun = ItemStack.of(tag.getCompound("Gun"));
      // Version 1.15.0 had no part of its own for this.
      this.look = GunLook.load(tag.contains("Look") ? tag.getCompound("Look") : tag);
      this.taken = tag.getBoolean("Taken");
      this.lastWasLeft = tag.getBoolean("LastWasLeft");
   }

   @Override
   public CompoundNBT getUpdateTag() {
      return this.save(new CompoundNBT());
   }

   @Override
   public SUpdateTileEntityPacket getUpdatePacket() {
      return new SUpdateTileEntityPacket(this.worldPosition, -1, this.getUpdateTag());
   }

   @Override
   public void onDataPacket(NetworkManager connection, SUpdateTileEntityPacket packet) {
      this.load(this.getBlockState(), packet.getTag());
   }

   @Override
   public double getViewDistance() {
      return 128.0;
   }

   @Override
   public AxisAlignedBB getRenderBoundingBox() {
      return new AxisAlignedBB(this.worldPosition).inflate(2.0, 3.0, 2.0);
   }
}
