package net.cpgs.more;

import java.util.List;
import java.util.ArrayList;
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

   /** The different looks of the stand. They all do the same. */
   private static final String[] LOOKS = {"gun_stand", "gun_stand_dark", "gun_stand_vintage", "gun_stand_overgrown", "gun_stand_heavy"};
   private static final List<RegistryObject<Block>> STANDS = new ArrayList<>();
   public static final RegistryObject<TileEntityType<GunStandTile>> STAND_TILE = TILES.register(
      "gun_stand", () -> TileEntityType.Builder.of(GunStandTile::new, STANDS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null)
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

   static {
      for (String look : LOOKS) {
         RegistryObject<Block> stand = BLOCKS.register(look, () -> new GunStandBlock(look));
         STANDS.add(stand);
         ITEMS.register(look, () -> new BlockItem(stand.get(), new Item.Properties().tab(PortalModTab.INSTANCE)) {
            @Override
            public void fillItemCategory(ItemGroup group, NonNullList<ItemStack> items) {
               // Only the client asks for this.
               if (!MoreClient.isHidden()) {
                  super.fillItemCategory(group, items);
               }
            }
         });
      }
   }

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
