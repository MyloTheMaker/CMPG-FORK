package net.cpgs.more;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.cpgs.CustomizablePortalGunSkins;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * "Just client" keeps the mod the way it always was: nothing new in the world, and it works on every server. "Adds more"
 * also adds blocks and items, so the server needs the mod with the same setting. The game can only add those while it
 * starts, which is why a change needs a restart.
 */
public final class MoreSettings {
   /** What the game was started with. */
   public static final boolean ADDS_MORE = read();
   private static boolean saved = ADDS_MORE;

   private MoreSettings() {
   }

   /** What the next start will use. */
   public static boolean isSaved() {
      return saved;
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve(CustomizablePortalGunSkins.MOD_ID + ".properties");
   }

   private static boolean read() {
      Path file = file();
      if (!Files.exists(file)) {
         write(false);
         return false;
      }

      Properties properties = new Properties();

      try (InputStream input = Files.newInputStream(file)) {
         properties.load(input);
      } catch (IOException | IllegalArgumentException exception) {
         CustomizablePortalGunSkins.LOGGER.error("Could not read {}", file, exception);
      }

      return "adds_more".equalsIgnoreCase(properties.getProperty("mode", "").trim());
   }

   public static void save(boolean addsMore) {
      if (write(addsMore)) {
         saved = addsMore;
      }
   }

   private static boolean write(boolean addsMore) {
      String text = "# just_client: only changes how portal guns look. Works on every server.\n"
         + "# adds_more: also adds gun stands, guns on the ground and skins locked to a gun.\n"
         + "#            The server and all of its players need this mod with adds_more.\n"
         + "# Restart the game or the server after a change.\n"
         + "mode=" + (addsMore ? "adds_more" : "just_client") + "\n";

      try {
         Files.createDirectories(file().getParent());
         Files.write(file(), text.getBytes(StandardCharsets.UTF_8));
         return true;
      } catch (IOException exception) {
         CustomizablePortalGunSkins.LOGGER.error("Could not save {}", file(), exception);
         return false;
      }
   }
}
