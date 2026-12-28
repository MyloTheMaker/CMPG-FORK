package net.cpgs;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.cpgs.more.client.MoreClient;
import net.cpgs.more.MoreContent;
import net.cpgs.more.MoreSettings;
import net.cpgs.featured.FeaturedSkinCatalog;
import net.cpgs.override.SkinOverrideLoader;
import net.cpgs.sound.GunSounds;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod("customizableportalgunskins")
public class CustomizablePortalGunSkins {
   public static final String MOD_ID = "customizableportalgunskins";
   public static final Logger LOGGER = LogManager.getLogger("CustomizablePortalGunSkins");

   public CustomizablePortalGunSkins() {
      // Joining servers without this mod is fine, so do not mark them as incompatible in the server list.
      ModLoadingContext.get()
         .registerExtensionPoint(ExtensionPoint.DISPLAYTEST, () -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (version, isServer) -> true));
      if (FMLEnvironment.dist == Dist.CLIENT) {
         GunSounds.register();
      }

      if (MoreSettings.ADDS_MORE) {
         MoreContent.register(FMLJavaModLoadingContext.get().getModEventBus());
         if (FMLEnvironment.dist == Dist.CLIENT) {
            MoreClient.register(FMLJavaModLoadingContext.get().getModEventBus());
         }
      }

      SkinOverrideLoader.init();
      FeaturedSkinCatalog.ensureLoaded();
   }
}
