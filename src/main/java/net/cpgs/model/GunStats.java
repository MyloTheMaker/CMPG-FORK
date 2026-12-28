package net.cpgs.model;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** What drawing the guns costs, for /gunstats. Also knows whether the world is being drawn, or something flat on the screen. */
@EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunStats {
   private static boolean shown;
   private static boolean inWorld;
   // Since the last time the text changed
   private static int frames;
   private static long since;
   private static long time;
   private static long guns;
   private static long cubes;
   private static long sides;
   private static long drawn;
   private static int most;
   private static String biggest = "";
   private static String[] lines = new String[0];
   /** Of the gun that was drawn last in the world or in the hand, not as an icon. */
   private static int lastSides;
   private static int lastDrawn;

   private GunStats() {
   }

   public static boolean toggle() {
      shown = !shown;
      lines = new String[0];
      restart(System.nanoTime());
      return shown;
   }

   /** True from the moment the camera is in place until the first thing is drawn on the screen itself. */
   static boolean isInWorld() {
      return inWorld;
   }

   public static int getLastSides() {
      return lastSides;
   }

   public static int getLastDrawn() {
      return lastDrawn;
   }

   static void add(String skin, int cubeCount, int groups, int sideCount, int drawnCount, long nanos) {
      if (inWorld) {
         lastSides = sideCount;
         lastDrawn = drawnCount;
      }

      if (shown) {
         guns++;
         cubes += cubeCount;
         sides += sideCount;
         drawn += drawnCount;
         time += nanos;
         if (cubeCount > most) {
            most = cubeCount;
            biggest = skin + ": " + cubeCount + " cubes, " + groups + " groups";
         }
      }
   }

   private static void restart(long now) {
      since = now;
      frames = 0;
      time = guns = cubes = sides = drawn = 0L;
      most = 0;
      biggest = "";
   }

   @SubscribeEvent
   public static void onFrame(TickEvent.RenderTickEvent event) {
      inWorld = false;
      if (shown && event.phase == TickEvent.Phase.END) {
         frames++;
         long now = System.nanoTime();
         if (now - since > 500000000L) {
            double count = (double)frames;
            lines = new String[]{
               String.format(Locale.ROOT, "Portal guns: %.0f drawn, %.0f cubes", (double)guns / count, (double)cubes / count),
               String.format(Locale.ROOT, "%.0f of %.0f sides (%d%%)", (double)drawn / count, (double)sides / count, sides == 0L ? 0L : drawn * 100L / sides),
               String.format(Locale.ROOT, "%.2f ms of %.2f ms per frame", (double)time / count / 1000000.0, (double)(now - since) / count / 1000000.0),
               biggest.isEmpty() ? "" : "Biggest: " + biggest
            };
            restart(now);
         }
      }
   }

   @SubscribeEvent
   public static void onCamera(EntityViewRenderEvent.CameraSetup event) {
      inWorld = true;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
   public static void onOverlay(RenderGameOverlayEvent.Pre event) {
      inWorld = false;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
   public static void onScreen(GuiScreenEvent.DrawScreenEvent.Pre event) {
      inWorld = false;
   }

   @SubscribeEvent
   public static void onText(RenderGameOverlayEvent.Text event) {
      if (shown && !Minecraft.getInstance().options.renderDebug) {
         List<String> left = event.getLeft();

         for (String line : lines) {
            if (!line.isEmpty()) {
               left.add(line);
            }
         }
      }
   }
}
