package net.cpgs.more;

import net.minecraft.util.NonNullList;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemGroup;
import net.cpgs.more.client.MoreClient;
import net.cpgs.CustomizablePortalGunSkins;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.core.PortalModTab;

/** Everything that needs the mod on the server as well. Without it there, {@link MoreClient} turns this off. */
public final class MoreContent {
   private static final String ID = CustomizablePortalGunSkins.MOD_ID;
   private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
   private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
   private static final DeferredRegister<TileEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, ID);
   private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, ID);

   public static final RegistryObject<Block> STAND = BLOCKS.register("gun_stand", GunStandBlock::new);
   public static final RegistryObject<Item> STAND_ITEM = ITEMS.register(
      "gun_stand", () -> new BlockItem(STAND.get(), new Item.Properties().tab(PortalModTab.INSTANCE)) {
         @Override
         public void fillItemCategory(ItemGroup group, NonNullList<ItemStack> items) {
            // Only the client asks for this.
            if (!MoreClient.isHidden()) {
               super.fillItemCategory(group, items);
            }
         }
      }
   );
   public static final RegistryObject<TileEntityType<GunStandTile>> STAND_TILE = TILES.register(
      "gun_stand", () -> TileEntityType.Builder.of(GunStandTile::new, STAND.get()).build(null)
   );
   public static final RegistryObject<EntityType<PlacedGunEntity>> PLACED_GUN = ENTITIES.register(
      "placed_gun",
      () -> EntityType.Builder.<PlacedGunEntity>of(PlacedGunEntity::new, EntityClassification.MISC)
         .sized(PlacedGunEntity.WIDTH, PlacedGunEntity.HEIGHT)
         .clientTrackingRange(8)
         .updateInterval(10)
         .setShouldReceiveVelocityUpdates(false)
         .build(ID + ":placed_gun")
   );

   private MoreContent() {
   }

   public static void register(IEventBus bus) {
      BLOCKS.register(bus);
      ITEMS.register(bus);
      TILES.register(bus);
      ENTITIES.register(bus);
      MoreNetwork.register();
   }
}
