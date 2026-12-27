package net.cpgs;

import net.cpgs.featured.FeaturedSkinCatalog;
import net.cpgs.override.SkinOverrideLoader;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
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
      SkinOverrideLoader.init();
      FeaturedSkinCatalog.ensureLoaded();
   }
}
