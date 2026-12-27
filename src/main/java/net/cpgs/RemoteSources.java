package net.cpgs;

/**
 * Everything the mod downloads. The files on GitHub live in the {@code skins/} folder of this repository.
 * Moving the fork somewhere else only means changing {@link #SKINS_FOLDER}.
 */
public final class RemoteSources {
   private static final String SKINS_FOLDER = "https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/";
   public static final String SKIN_PACK_ZIP = SKINS_FOLDER + "portalmod_skin_override.zip";
   public static final String FEATURED = SKINS_FOLDER + "featured";
   public static final String PORTAL_SKINS = SKINS_FOLDER + "portal_skins.json";
   public static final String PORTAL_ENTITLEMENTS = SKINS_FOLDER + "portal_entitlements.json";

   /** Where the gun site keeps its uploads. The refresh button reads this, so new guns do not have to wait for GitHub. */
   public static final String SITE_SKINS = "https://portal-skin-forge.base44.app/api/apps/69f4b89c93a77477e1a8f2eb/entities/Texture";

   private RemoteSources() {
   }
}
