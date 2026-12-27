package net.cpgs.launchtest;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.cpgs.model.CustomModelManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IGuiEventListener;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.datafix.codec.DatapackCodec;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;

/** Runs in CI only: plays with the skin selector and the animated template in the real game, then quits. */
@Mod("cpgslaunchtest")
public class LaunchTest {
   private static final String TEMPLATE = "animated_gun_template";
   private final List<Step> steps = new ArrayList<>();
   private int next;
   private long due;
   private boolean worldRequested;
   private final long deadline = System.currentTimeMillis() + 300000L;

   public LaunchTest() {
      Minecraft mc = Minecraft.getInstance();
      this.step(6000, () -> mc.setScreen(SkinSelectorScreen.getInstance(null)));
      this.shot(1500, "selector");
      this.step(0, () -> {
         for (IGuiEventListener child : mc.screen.children()) {
            if (child instanceof Button && ((Button)child).getMessage().getString().equals("Gun Template")) {
               ((Button)child).onPress();
               return;
            }
         }

         throw new IllegalStateException("There is no template button");
      });
      this.shot(1500, "template_saved");
      this.step(0, () -> {
         check(CustomModelManager.getAnimations(TEMPLATE).size() == 4, "the template should have 4 animations");
         check(ClientSkinManager.getInstance().getSkinCatalog().containsKey(TEMPLATE), "the template should be in the skin list");
         check(ClientSkinManager.getInstance().playerHasSkin(null, TEMPLATE), "the template should be selectable");
         ClientSkinManager.getInstance().onSkinSelected(TEMPLATE, 0);
         mc.setScreen(null);
         mc.player.chat("/give @p portalmod:portalgun");
      });
      this.shot(3000, "rest");
      this.step(0, () -> PortalGunISTER.startShootAnimation(gun()));
      this.shot(70, "shoot");
      this.step(1000, PortalGunISTER::startFizzleAnimation);
      this.shot(80, "fizzle");
      this.step(1000, () -> PortalGunISTER.startLiftAnimation(gun()));
      this.shot(1500, "lift_held");
      this.step(0, () -> PortalGunISTER.stopLiftAnimation(gun()));
      this.shot(1000, "dropped");
      this.step(0, () -> ClientSkinManager.getInstance().onSkinSelected("default", 0));
      this.step(500, () -> PortalGunISTER.startShootAnimation(gun()));
      this.shot(70, "default_shoot");
      this.step(500, () -> {
         System.out.println("[CPGS LAUNCH TEST] PASSED");
         mc.stop();
      });
      MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.RenderTickEvent>)this::onRender);
   }

   private void onRender(TickEvent.RenderTickEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (System.currentTimeMillis() > this.deadline) {
         System.out.println("[CPGS LAUNCH TEST] FAILED, stuck in step " + this.next + " on screen " + mc.screen);
         Runtime.getRuntime().halt(1);
      }

      if (event.phase != TickEvent.Phase.END || this.next >= this.steps.size()) {
         return;
      }

      if (mc.level == null || mc.player == null) {
         if (!this.worldRequested && mc.screen instanceof MainMenuScreen && mc.getOverlay() == null) {
            this.worldRequested = true;
            mc.options.pauseOnLostFocus = false;
            DynamicRegistries.Impl registries = DynamicRegistries.builtin();
            mc.createLevel(
               "launch_test",
               new WorldSettings("launch_test", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), DatapackCodec.DEFAULT),
               registries,
               DimensionGeneratorSettings.demoSettings(registries)
            );
         }

         if (this.worldRequested && mc.screen instanceof ConfirmScreen) {
            // "Worlds using experimental settings are not supported": the first button is "Yes".
            for (IGuiEventListener child : new ArrayList<>(mc.screen.children())) {
               if (child instanceof Button) {
                  ((Button)child).onPress();
                  break;
               }
            }
         }

         return;
      }

      Step step = this.steps.get(this.next);
      if (this.due == 0L) {
         this.due = System.currentTimeMillis() + step.delay;
      }

      if (System.currentTimeMillis() >= this.due) {
         this.due = 0L;
         this.next++;

         try {
            step.action.run();
         } catch (Throwable error) {
            this.next = this.steps.size();
            System.out.println("[CPGS LAUNCH TEST] FAILED in step " + this.next + ": " + error);
            error.printStackTrace();
            mc.stop();
         }
      }
   }

   private static UUID gun() {
      ItemStack stack = Minecraft.getInstance().player.getMainHandItem();
      return PortalGun.getUUID(stack).orElseThrow(() -> new IllegalStateException("Not holding a portal gun: " + stack));
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException(message);
      }
   }

   private void step(int delay, Runnable action) {
      this.steps.add(new Step(delay, action));
   }

   private void shot(int delay, String name) {
      this.step(delay, () -> {
         Minecraft mc = Minecraft.getInstance();
         File file = new File(mc.gameDirectory, "screenshots/" + name + ".png");
         file.getParentFile().mkdirs();

         try (net.minecraft.client.renderer.texture.NativeImage image = ScreenShotHelper.takeScreenshot(
               mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getMainRenderTarget()
            )) {
            image.writeToFile(file);
         } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
         }
      });
   }

   private static final class Step {
      final int delay;
      final Runnable action;

      Step(int delay, Runnable action) {
         this.delay = delay;
         this.action = action;
      }
   }
}
