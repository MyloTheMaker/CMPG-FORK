package net.cpgs.more;

import net.minecraft.block.BlockRenderType;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.cpgs.more.client.MoreClient;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootContext;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.portalmod.common.blocks.InteractKeyInteractable;
import net.portalmod.common.items.WrenchItem;
import net.portalmod.common.sorted.antline.AntlineActivator;

/** Holds a portal gun, aims it and fires it with redstone. Antlines next to it carry its own signal. */
public class GunStandBlock extends Block implements AntlineActivator, InteractKeyInteractable {
   public static final BooleanProperty POWERED = BooleanProperty.create("powered");
   /** What antlines and comparators read. */
   public static final BooleanProperty SIGNAL = BooleanProperty.create("signal");
   private static final VoxelShape BASE = Block.box(3.0, 0.0, 3.0, 13.0, 3.0, 13.0);
   /** Which of the stand models it uses. */
   public final String look;

   public GunStandBlock(String look) {
      super(
         AbstractBlock.Properties.of(Material.METAL).strength(2.5F, 8.0F).sound(SoundType.METAL).noOcclusion().dynamicShape().noDrops().lightLevel(state -> state.getValue(POWERED) ? 7 : 4)
      );
      this.look = look;
      this.registerDefaultState(this.stateDefinition.any().setValue(POWERED, false).setValue(SIGNAL, false));
   }

   @Override
   protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
      builder.add(POWERED, SIGNAL);
   }

   @Override
   public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
      TileEntity tile = level.getBlockEntity(pos);
      double rise = tile instanceof GunStandTile ? (double)((GunStandTile)tile).getRise(1.0F) : 0.0;
      // Not higher than the block itself. The part above is found by the client, see ShownGuns.
      double head = Math.min(13.0, 5.0 + rise);
      return VoxelShapes.or(BASE, Block.box(6.5, 3.0, 6.5, 9.5, head, 9.5), Block.box(4.0, head, 4.0, 12.0, Math.min(16.0, head + 6.0), 12.0));
   }

   /** All of it moves, so {@link net.cpgs.more.client.GunStandRenderer} draws it. */
   @Override
   public BlockRenderType getRenderShape(BlockState state) {
      return BlockRenderType.ENTITYBLOCK_ANIMATED;
   }

   @Override
   public boolean hasTileEntity(BlockState state) {
      return true;
   }

   @Override
   public TileEntity createTileEntity(BlockState state, IBlockReader level) {
      return new GunStandTile();
   }

   /** The gun points the way the player looks. */
   @Override
   public void setPlacedBy(World level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
      TileEntity tile = level.getBlockEntity(pos);
      if (placer != null && tile instanceof GunStandTile) {
         ((GunStandTile)tile).setYaw((float)Math.round(placer.yRot / 90.0F) * 90.0F);
      }
   }

   @Override
   public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
      TileEntity tile = level.getBlockEntity(pos);
      if (!(tile instanceof GunStandTile) || hand != Hand.MAIN_HAND) {
         return ActionResultType.PASS;
      }

      GunStandTile stand = (GunStandTile)tile;
      if (WrenchItem.usedWrench(player, hand)) {
         if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MoreClient.openStand(stand));
         }

         return ActionResultType.sidedSuccess(level.isClientSide);
      }

      if (stand.getGun().isEmpty()) {
         return ActionResultType.PASS;
      }

      if (!level.isClientSide) {
         stand.take(player);
      }

      return ActionResultType.sidedSuccess(level.isClientSide);
   }

   /** PortalMod's key for buttons and cubes, only called on the client. */
   @Override
   public boolean interactKeyInteract(PlayerEntity player, BlockRayTraceResult hit) {
      return MoreClient.useStand(hit.getBlockPos());
   }

   @Override
   public void onRemove(BlockState state, World level, BlockPos pos, BlockState next, boolean moved) {
      if (!state.is(next.getBlock())) {
         TileEntity tile = level.getBlockEntity(pos);
         if (tile instanceof GunStandTile && !level.isClientSide && !((GunStandTile)tile).getGun().isEmpty()) {
            InventoryHelper.dropItemStack(level, (double)pos.getX(), (double)pos.getY() + 0.5, (double)pos.getZ(), ((GunStandTile)tile).getGun());
         }
      }

      super.onRemove(state, level, pos, next, moved);
   }

   /** The stand itself. The gun on it falls out in {@link #onRemove}. */
   @Override
   public List<ItemStack> getDrops(BlockState state, LootContext.Builder builder) {
      return Collections.singletonList(new ItemStack(this));
   }

   @Override
   public boolean triggerEvent(BlockState state, World level, BlockPos pos, int id, int value) {
      TileEntity tile = level.getBlockEntity(pos);
      return tile != null && tile.triggerEvent(id, value);
   }

   // ------------------------------------------------------------------ redstone and antlines

   @Override
   public boolean canConnectRedstone(BlockState state, IBlockReader level, BlockPos pos, @Nullable Direction side) {
      return true;
   }

   @Override
   public boolean hasAnalogOutputSignal(BlockState state) {
      return true;
   }

   @Override
   public int getAnalogOutputSignal(BlockState state, World level, BlockPos pos) {
      return state.getValue(SIGNAL) ? 15 : 0;
   }

   @Override
   public boolean isAntlineActive(BlockState state) {
      return state.getValue(SIGNAL);
   }

   @Override
   public Direction getHorsedOn(BlockState state) {
      return Direction.DOWN;
   }

   @Override
   public boolean antlineConnectsInDirection(Direction direction, BlockState state) {
      return direction.getAxis() != Direction.Axis.Y;
   }
}
