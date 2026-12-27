package net.cpgs;

import net.cpgs.featured.FeaturedSkinCatalog;
import net.cpgs.override.SkinOverrideLoader;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod("customizableportalgunskins")
public class CustomizablePortalGunSkins {
   public static final String MOD_ID = "customizableportalgunskins";
   public static final Logger LOGGER = LogManager.getLogger("CustomizablePortalGunSkins");

   public CustomizablePortalGunSkins() {
      SkinOverrideLoader.init();
      FeaturedSkinCatalog.ensureLoaded();
   }
}
