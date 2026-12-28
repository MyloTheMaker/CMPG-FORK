package net.cpgs.more;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.cpgs.CustomizablePortalGunSkins;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.util.ModUtil;

/**
 * What players ask the server for. PortalMod keeps both mouse buttons to itself while a portal gun is held, so clicks on
 * stands and placed guns come this way as well.
 */
public final class MoreNetwork {
   private static final double REACH = 8.0;
   /** Accepts servers without the mod, so that "adds more" does not lock anybody out of other servers. */
   public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      new ResourceLocation(CustomizablePortalGunSkins.MOD_ID, "more"), () -> "1", version -> true, version -> true
   );

   private MoreNetwork() {
   }

   static void register() {
      add(0, UseStand.class, UseStand::write, UseStand::new, UseStand::run);
      add(1, UsePlacedGun.class, UsePlacedGun::write, UsePlacedGun::new, UsePlacedGun::run);
      add(2, PlaceGun.class, PlaceGun::write, PlaceGun::new, PlaceGun::run);
      add(3, LockSkin.class, LockSkin::write, LockSkin::new, LockSkin::run);
      add(4, EditStand.class, EditStand::write, EditStand::new, EditStand::run);
      add(5, EditPlacedGun.class, EditPlacedGun::write, EditPlacedGun::new, EditPlacedGun::run);
   }

   private static <T> void add(int id, Class<T> type, BiConsumer<T, PacketBuffer> write, Function<PacketBuffer, T> read, BiConsumer<T, ServerPlayerEntity> run) {
      CHANNEL.registerMessage(id, type, write, read, (message, source) -> {
         Supplier<NetworkEvent.Context> context = source;
         context.get().enqueueWork(() -> {
            ServerPlayerEntity player = context.get().getSender();
            if (player != null && player.isAlive() && !player.isSpectator()) {
               run.accept(message, player);
            }
         });
         context.get().setPacketHandled(true);
      }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
   }

   private static boolean isNear(ServerPlayerEntity player, Vector3d place) {
      // Written so that a place that is not a number fails as well.
      return player.getEyePosition(1.0F).distanceTo(place) < REACH;
   }

   private static GunStandTile findStand(ServerPlayerEntity player, BlockPos pos) {
      if (!isNear(player, Vector3d.atCenterOf(pos)) || !player.level.hasChunkAt(pos)) {
         return null;
      }

      TileEntity tile = player.level.getBlockEntity(pos);
      return tile instanceof GunStandTile ? (GunStandTile)tile : null;
   }

   private static PlacedGunEntity findPlacedGun(ServerPlayerEntity player, int id) {
      Entity entity = player.level.getEntity(id);
      return entity instanceof PlacedGunEntity && isNear(player, entity.position()) ? (PlacedGunEntity)entity : null;
   }

   /** Puts the held gun on a stand, or takes the one that is there. */
   public static final class UseStand {
      private final BlockPos pos;
      private final String skin;
      private final int tint;

      public UseStand(BlockPos pos, String skin, int tint) {
         this.pos = pos;
         this.skin = skin;
         this.tint = tint;
      }

      UseStand(PacketBuffer buffer) {
         this(buffer.readBlockPos(), buffer.readUtf(SkinLock.MAX_LENGTH), buffer.readInt());
      }

      void write(PacketBuffer buffer) {
         buffer.writeBlockPos(this.pos);
         buffer.writeUtf(this.skin, SkinLock.MAX_LENGTH);
         buffer.writeInt(this.tint);
      }

      void run(ServerPlayerEntity player) {
         GunStandTile stand = findStand(player, this.pos);
         if (stand == null) {
            return;
         }

         ItemStack held = player.getMainHandItem();
         if (!stand.getGun().isEmpty()) {
            stand.take(player);
         } else if (held.getItem() instanceof PortalGun) {
            stand.put(player, held.split(1), this.skin, this.tint);
         }
      }
   }

   public static final class UsePlacedGun {
      private final int entity;

      public UsePlacedGun(int entity) {
         this.entity = entity;
      }

      UsePlacedGun(PacketBuffer buffer) {
         this(buffer.readVarInt());
      }

      void write(PacketBuffer buffer) {
         buffer.writeVarInt(this.entity);
      }

      void run(ServerPlayerEntity player) {
         PlacedGunEntity gun = findPlacedGun(player, this.entity);
         if (gun != null) {
            gun.take(player);
         }
      }
   }

   public static final class PlaceGun {
      private final Vector3d center;
      private final float yaw;
      private final float pitch;
      private final float roll;
      private final String skin;
      private final int tint;

      public PlaceGun(Vector3d center, float yaw, float pitch, float roll, String skin, int tint) {
         this.center = center;
         this.yaw = yaw;
         this.pitch = pitch;
         this.roll = roll;
         this.skin = skin;
         this.tint = tint;
      }

      PlaceGun(PacketBuffer buffer) {
         this(
            new Vector3d(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()),
            buffer.readFloat(),
            buffer.readFloat(),
            buffer.readFloat(),
            buffer.readUtf(SkinLock.MAX_LENGTH),
            buffer.readInt()
         );
      }

      void write(PacketBuffer buffer) {
         buffer.writeDouble(this.center.x);
         buffer.writeDouble(this.center.y);
         buffer.writeDouble(this.center.z);
         buffer.writeFloat(this.yaw);
         buffer.writeFloat(this.pitch);
         buffer.writeFloat(this.roll);
         buffer.writeUtf(this.skin, SkinLock.MAX_LENGTH);
         buffer.writeInt(this.tint);
      }

      void run(ServerPlayerEntity player) {
         ItemStack held = player.getMainHandItem();
         if (!(held.getItem() instanceof PortalGun) || !isNear(player, this.center) || !player.mayBuild()) {
            return;
         }

         ItemStack gun = held.split(1);
         PortalGun.addUUID(gun);
         PortalGun.setHolding(gun, false);
         PlacedGunEntity entity = new PlacedGunEntity(player.level, gun, this.skin, this.tint, this.center, this.yaw, this.pitch, this.roll, 1.0F);
         if (player.level.addFreshEntity(entity)) {
            player.level.playSound(null, this.center.x, this.center.y, this.center.z, SoundInit.PORTALGUN_DROP.get(), SoundCategory.PLAYERS, 0.7F, ModUtil.randomSoundPitch());
         } else {
            player.setItemInHand(Hand.MAIN_HAND, gun);
         }
      }
   }

   /** An empty skin takes the lock off again. */
   public static final class LockSkin {
      private final String skin;
      private final int tint;

      public LockSkin(String skin, int tint) {
         this.skin = skin;
         this.tint = tint;
      }

      LockSkin(PacketBuffer buffer) {
         this(buffer.readUtf(SkinLock.MAX_LENGTH), buffer.readInt());
      }

      void write(PacketBuffer buffer) {
         buffer.writeUtf(this.skin, SkinLock.MAX_LENGTH);
         buffer.writeInt(this.tint);
      }

      void run(ServerPlayerEntity player) {
         ItemStack held = player.getMainHandItem();
         if (!(held.getItem() instanceof PortalGun)) {
            return;
         }

         if (this.skin.isEmpty()) {
            SkinLock.clear(held);
         } else {
            SkinLock.set(held, this.skin, this.tint);
         }
      }
   }

   public static final class EditStand {
      private final BlockPos pos;
      private final CompoundNBT settings;
      private final boolean fire;

      public EditStand(BlockPos pos, CompoundNBT settings, boolean fire) {
         this.pos = pos;
         this.settings = settings;
         this.fire = fire;
      }

      EditStand(PacketBuffer buffer) {
         this(buffer.readBlockPos(), buffer.readNbt(), buffer.readBoolean());
      }

      void write(PacketBuffer buffer) {
         buffer.writeBlockPos(this.pos);
         buffer.writeNbt(this.settings);
         buffer.writeBoolean(this.fire);
      }

      void run(ServerPlayerEntity player) {
         GunStandTile stand = findStand(player, this.pos);
         if (stand != null && this.settings != null && player.mayBuild()) {
            stand.setSettings(this.settings);
            stand.sync();
            if (this.fire) {
               stand.fire();
            }
         }
      }
   }

   public static final class EditPlacedGun {
      private final int entity;
      private final CompoundNBT settings;

      public EditPlacedGun(int entity, CompoundNBT settings) {
         this.entity = entity;
         this.settings = settings;
      }

      EditPlacedGun(PacketBuffer buffer) {
         this(buffer.readVarInt(), buffer.readNbt());
      }

      void write(PacketBuffer buffer) {
         buffer.writeVarInt(this.entity);
         buffer.writeNbt(this.settings);
      }

      void run(ServerPlayerEntity player) {
         PlacedGunEntity gun = findPlacedGun(player, this.entity);
         if (gun != null && this.settings != null && player.mayBuild()) {
            gun.setSettings(this.settings);
         }
      }
   }
}
