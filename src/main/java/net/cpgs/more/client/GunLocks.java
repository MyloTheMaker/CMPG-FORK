package net.cpgs.more.client;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import net.cpgs.more.GunLook;
import net.cpgs.more.MoreNetwork;
import net.cpgs.more.SkinLock;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.portalmod.common.sorted.portalgun.PortalGun;

/**
 * Which look is locked to which gun. A server with this mod keeps it in the gun itself, for whoever holds it. On any other
 * server this computer remembers it for every gun, and other players are told about the gun in the hand.
 */
final class GunLocks {
   private static final int WAIT = 100;
   private static Map<UUID, GunLook> own;
   /** What the server was asked for. Shown right away, because it takes a moment, and in the menu the game stands still. */
   private static UUID askedFor;
   private static GunLook asked;
   private static int wait;

   private GunLocks() {
   }

   /** The look locked to this gun, or null. */
   static GunLook get(ItemStack gun) {
      UUID id = PortalGun.getUUID(gun).orElse(null);
      GunLook look;
      if (id != null && id.equals(askedFor)) {
         look = asked;
      } else {
         look = id == null || MoreClient.isAvailable() ? null : own().get(id);
         if (look == null) {
            return SkinLock.getLook(gun);
         }
      }

      return look.skin.isEmpty() ? null : look;
   }

   /** @param look {@link GunLook#NONE} to take the lock off */
   static void set(ItemStack gun, GunLook look) {
      UUID id = PortalGun.getUUID(gun).orElse(null);
      if (MoreClient.isAvailable()) {
         askedFor = id;
         asked = look;
         wait = WAIT;
         MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.LockSkin(look));
         if (id != null && own().remove(id) != null) {
            save();
         }
      } else if (id != null) {
         own().put(id, look);
         save();
      }
   }

   /** @param held the gun in the main hand, or nothing */
   static void tick(ItemStack held) {
      Minecraft minecraft = Minecraft.getInstance();
      UUID id = PortalGun.getUUID(held).orElse(null);
      if (askedFor != null && !minecraft.isPaused()) {
         GunLook now = SkinLock.getLook(held);
         if (--wait <= 0 || askedFor.equals(id) && (now == null ? GunLook.NONE : now).isSame(asked)) {
            askedFor = null;
         }
      }

      if (id != null && askedFor == null && MoreClient.isAvailable() && SkinLock.getLook(held) == null) {
         // Locked while the server did not have the mod yet.
         GunLook before = own().get(id);
         if (before != null && !before.skin.isEmpty()) {
            set(held, before);
         }
      }
   }

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "portalmod"), "gun_locks.properties");
   }

   private static Map<UUID, GunLook> own() {
      if (own == null) {
         own = new HashMap<>();
         if (file().isFile()) {
            Properties saved = new Properties();

            try (InputStream input = new FileInputStream(file())) {
               saved.load(input);
            } catch (IOException | IllegalArgumentException exception) {
               System.err.println("[CPGS] Could not read the locked skins: " + exception);
            }

            for (String key : saved.stringPropertyNames()) {
               String[] parts = saved.getProperty(key).split(" ", -1);

               try {
                  own.put(UUID.fromString(key), new GunLook(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), parts[3]));
               } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException exception) {
                  System.err.println("[CPGS] Skipping a locked skin that cannot be read: " + key);
               }
            }
         }
      }

      return own;
   }

   private static void save() {
      Properties saved = new Properties();
      own().forEach((id, look) -> saved.setProperty(id.toString(), look.skin + " " + look.tint + " " + look.toggles + " " + look.sliders));
      file().getParentFile().mkdirs();

      try (OutputStream output = new FileOutputStream(file())) {
         saved.store(output, "Skins locked to guns on servers without this mod");
      } catch (IOException exception) {
         System.err.println("[CPGS] Could not save the locked skins: " + exception);
      }
   }
}
