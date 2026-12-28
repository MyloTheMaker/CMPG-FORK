package net.cpgs.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.Properties;
import net.cpgs.model.GunStats;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** How loud guns are and how they are drawn, only on this computer: /gunvolume, /gundetail and /gunstats. */
@EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunOptions {
   private static float own = 1.0F;
   private static float others = 1.0F;
   private static boolean fullDetail;
   private static boolean loaded;

   private GunOptions() {
   }

   /** @param mine the gun of the player at this computer. Everything else is for the guns of others, on stands and on the ground */
   public static float getVolume(boolean mine) {
      load();
      return mine ? own : others;
   }

   /** Remember to {@link #save}. */
   public static void setVolume(boolean mine, float volume) {
      load();
      volume = Math.max(0.0F, Math.min(1.0F, volume));
      if (mine) {
         own = volume;
      } else {
         others = volume;
      }
   }

   /** Draws every side of every cube, also those nobody can see. */
   public static boolean isFullDetail() {
      load();
      return fullDetail;
   }

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "portalmod"), "gun_options.properties");
   }

   private static void load() {
      if (loaded) {
         return;
      }

      loaded = true;
      if (file().isFile()) {
         Properties saved = new Properties();

         try (InputStream input = new FileInputStream(file())) {
            saved.load(input);
            setVolume(true, Float.parseFloat(saved.getProperty("volume_own", "1")));
            setVolume(false, Float.parseFloat(saved.getProperty("volume_others", "1")));
            fullDetail = "full".equals(saved.getProperty("detail"));
         } catch (IOException | IllegalArgumentException exception) {
            System.err.println("[CPGS] Could not read the gun options: " + exception);
         }
      }
   }

   public static void save() {
      Properties saved = new Properties();
      saved.setProperty("volume_own", Float.toString(own));
      saved.setProperty("volume_others", Float.toString(others));
      saved.setProperty("detail", fullDetail ? "full" : "auto");
      file().getParentFile().mkdirs();

      try (OutputStream output = new FileOutputStream(file())) {
         saved.store(output, "Portal guns: volume from 0 to 1, detail auto or full");
      } catch (IOException exception) {
         System.err.println("[CPGS] Could not save the gun options: " + exception);
      }
   }

   @SubscribeEvent
   public static void onChat(ClientChatEvent event) {
      String[] words = event.getMessage().trim().toLowerCase(Locale.ROOT).split("\\s+");
      String text;
      switch (words[0]) {
         case "/gunvolume":
            text = volume(words);
            break;
         case "/gundetail":
            text = detail(words);
            break;
         case "/gunstats":
            text = GunStats.toggle() ? "Showing what portal guns cost to draw. Type it again to hide it." : "Gun stats are hidden.";
            break;
         default:
            return;
      }

      event.setCanceled(true);
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.gui.getChat().addRecentChat(event.getMessage());
      minecraft.player.sendMessage(new StringTextComponent(text), Util.NIL_UUID);
   }

   private static String volume(String[] words) {
      load();
      boolean forOthers = words.length > 1 && words[1].startsWith("other");
      int place = forOthers ? 2 : 1;
      if (words.length > place) {
         try {
            setVolume(!forOthers, Float.parseFloat(words[place].replace("%", "")) / 100.0F);
            save();
         } catch (NumberFormatException exception) {
            return "Use a number from 0 to 100, such as /gunvolume 50 or /gunvolume others 20.";
         }
      }

      return "Your gun: " + Math.round(own * 100.0F) + "%. Other guns: " + Math.round(others * 100.0F) + "%. Change it with /gunvolume 50 or /gunvolume others 20.";
   }

   private static String detail(String[] words) {
      load();
      if (words.length > 1 && (words[1].equals("auto") || words[1].equals("full"))) {
         fullDetail = words[1].equals("full");
         save();
      }

      return "Gun detail is " + (fullDetail ? "full: every side of every cube is drawn." : "auto: sides and cubes too small or hidden to be seen are left out.") + " Use /gundetail auto or full.";
   }
}
