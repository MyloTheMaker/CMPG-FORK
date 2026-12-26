package net.cpgs;

/**
 * Every file the mod downloads from GitHub lives in the {@code skins/} folder of this repository.
 * Moving the fork somewhere else only means changing {@link #SKINS_FOLDER}.
 */
public final class RemoteSources {
   private static final String SKINS_FOLDER = "https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/";
   public static final String SKIN_PACK_ZIP = SKINS_FOLDER + "portalmod_skin_override.zip";
   public static final String FEATURED = SKINS_FOLDER + "featured";
   public static final String PORTAL_SKINS = SKINS_FOLDER + "portal_skins.json";
   public static final String PORTAL_ENTITLEMENTS = SKINS_FOLDER + "portal_entitlements.json";

   private RemoteSources() {
   }
}
