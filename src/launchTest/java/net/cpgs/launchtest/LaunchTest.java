package net.cpgs.launchtest;

import com.mojang.authlib.GameProfile;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunEffectPlayer;
import net.cpgs.anim.GunState;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.anim.GunToggle;
import net.cpgs.anim.GunToggles;
import net.cpgs.model.CustomModelManager;
import net.cpgs.ui.GunToggleScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.cpgs.override.CustomGunFolder;
import net.cpgs.override.SiteSkins;
import net.cpgs.sound.GunSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.RemoteClientPlayerEntity;
import net.minecraft.client.gui.IGuiEventListener;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.settings.PointOfView;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.datafix.codec.DatapackCodec;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.registry.DynamicRegistries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.gen.settings.DimensionGeneratorSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portalgun.CPortalGunInteractionPacket;
import net.portalmod.common.sorted.portalgun.PortalGunInteraction;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen;
import net.portalmod.core.init.PacketInit;
import net.portalmod.core.init.SoundInit;

/** Runs in CI only: plays with the skin selector and the animated template in the real game, then quits. */
@Mod("cpgslaunchtest")
public class LaunchTest {
   private static final String TEMPLATE = "animated_gun_template";
   private static final String LAMP = "z2krbe1wzx";
   private static final String FLIPSIDE = "jchufah59q";
   private final List<Step> steps = new ArrayList<>();
   private NativeImage detail;
   private double sway;
   private static final String PHYSICS = "physics_demo";
   private RemoteClientPlayerEntity other;
   private int effects;
   private int next;
   private long due;
   private boolean worldRequested;
   private final long deadline = System.currentTimeMillis() + 420000L;

   public LaunchTest() {
      Minecraft mc = Minecraft.getInstance();
      this.step(6000, () -> {
         mc.getTutorial().setStep(TutorialSteps.NONE);
         mc.setScreen(SkinSelectorScreen.getInstance(null));
      });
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
         check(CustomModelManager.getAnimations(TEMPLATE).size() == 36, "the template should have 36 animations");
         check(ClientSkinManager.getInstance().getSkinCatalog().containsKey(TEMPLATE), "the template should be in the skin list");
         check(ClientSkinManager.getInstance().playerHasSkin(null, TEMPLATE), "the template should be selectable");
         check(CustomModelManager.getAnimations("innovations").size() == 36, "the innovations gun should have the built-in animations");
         ClientSkinManager.getInstance().onSkinSelected("innovations", 0);
         mc.setScreen(null);
         mc.player.chat("/gamerule doMobSpawning false");
         mc.player.chat("/time set noon");
         mc.player.chat("/fill ~-8 ~ ~-8 ~8 ~12 ~8 minecraft:air");
         mc.player.chat("/fill ~-8 ~-1 ~-8 ~8 ~-1 ~8 minecraft:white_concrete");
         mc.player.chat("/give @p portalmod:portalgun");
         mc.player.yRot = 0.0F;
         mc.player.xRot = 5.0F;
      });
      this.shot(3000, "own_rest");
      // A real shot: the packet goes to the server, which answers with the animation and the sound.
      this.step(0, () -> PacketInit.INSTANCE
            .sendToServer(new CPortalGunInteractionPacket.Builder(PortalGunInteraction.SHOOT_PORTAL).end(PortalEnd.SECONDARY).blockHit(aim()).build()));
      this.shot(130, "own_shoot");
      this.step(500, () -> check(own().getAction() == GunAction.SHOOT_SECONDARY, "the shot should be known as secondary, not " + own().getAction()));
      this.step(0, () -> mc.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
      this.shot(700, "third_person_rest");
      this.step(0, () -> GunStateTracker.onLocalAction(GunAction.LIFT, null));
      this.shot(700, "third_person_lift");
      this.step(0, () -> mc.options.setCameraType(PointOfView.FIRST_PERSON));

      // A second player, moved the way the server would move one.
      this.step(300, () -> {
         this.other = new RemoteClientPlayerEntity(mc.level, new GameProfile(UUID.randomUUID(), "Chell"));
         this.other.setPos(mc.player.getX() + 2.0, mc.player.getY(), mc.player.getZ() + 3.5);
         this.other.setOnGround(true);
         ItemStack gun = mc.player.getMainHandItem().copy();
         gun.getOrCreateTag().putUUID("gunUUID", UUID.randomUUID());
         this.other.setItemInHand(Hand.MAIN_HAND, gun);
         ClientSkinManager.getInstance().setSelectedSkinForPlayer(this.other.getUUID(), "innovations");
         mc.level.addPlayer(-4242, this.other);
      });
      this.shot(1500, "other_rest");
      this.step(0, () -> check(other().getGround() == GunAction.IDLE, "the other player should stand still, not " + other().getGround()));
      this.move(800, -0.216, 0.0, true);
      this.step(0, () -> check(isWalking(other().getGround()), "the other player should walk, not " + other().getGround()));
      this.move(120, 0.0, 0.33, false);
      this.step(0, () -> check(other().getAir() == GunAction.JUMP, "the other player should jump, not " + other().getAir()));
      this.move(500, 0.0, -0.4, false);
      this.step(0, () -> check(other().getAir() == GunAction.FALL, "the other player should fall, not " + other().getAir()));
      this.step(0, () -> this.other.lerpTo(this.other.getX(), mc.player.getY(), this.other.getZ(), 90.0F, 0.0F, 3, true));
      this.step(0, () -> this.other.setOnGround(true));
      this.step(400, () -> check(other().getAir() == null, "the other player should have landed"));
      this.step(500, () -> GunStateTracker.onSound(SoundInit.PORTALGUN_FIRE_PRIMARY.get(), this.other.getX(), this.other.getY(), this.other.getZ()));
      this.shot(100, "other_shoot");
      this.step(0, () -> check(other().getAction() == GunAction.SHOOT_PRIMARY, "the other player should shoot, not " + other().getAction()));
      this.step(0, () -> check(own().getAction() == GunAction.LIFT, "the other player's shot must not play on the own gun"));
      this.step(800, () -> this.other.getMainHandItem().getOrCreateTag().putBoolean("Holding", true));
      this.shot(700, "other_lift");
      this.step(0, () -> check(other().getAction() == GunAction.LIFT, "the other player should lift, not " + other().getAction()));
      // A gun with a glowing texture, its own sound and particles, at midnight.
      this.step(500, () -> {
         File target = new File(mc.gameDirectory, "portalmod_custom_guns/glow_gun.zip");
         target.getParentFile().mkdirs();

         try (InputStream input = LaunchTest.class.getResourceAsStream("/glow_gun.zip")) {
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException exception) {
            throw new IllegalStateException(exception);
         }

         CustomGunFolder.syncInGame();
         check(ClientSkinManager.getInstance().getSkinCatalog().containsKey("glow_test"), "the glowing gun should be in the skin list");
         ClientSkinManager.getInstance().onSkinSelected("glow_test", 0);
         mc.player.chat("/time set midnight");
      });
      this.shot(2500, "glow_night");
      this.step(0, () -> {
         String key = CustomModelManager.getSound("glow_test", "zap");
         check(key != null, "the gun should have its own sound");
         check(mc.getResourceManager().hasResource(GunSounds.file(key)), "the sound should be a resource");
         this.effects = GunEffectPlayer.getPlayed();
         PacketInit.INSTANCE.sendToServer(new CPortalGunInteractionPacket.Builder(PortalGunInteraction.SHOOT_PORTAL).end(PortalEnd.PRIMARY).blockHit(aim()).build());
      });
      this.shot(260, "glow_shoot");
      this.step(900, () -> check(GunEffectPlayer.getPlayed() - this.effects == 3, "the shot should play 3 effects, not " + (GunEffectPlayer.getPlayed() - this.effects)));
      this.step(0, () -> mc.options.setCameraType(PointOfView.THIRD_PERSON_FRONT));
      this.shot(700, "glow_third_person");
      this.step(0, () -> mc.options.setCameraType(PointOfView.FIRST_PERSON));

      // The toggle wheel. The other gun has no toggles.
      this.step(300, () -> {
         check(CustomModelManager.getToggles("glow_test").isEmpty() && CustomModelManager.getToggles("innovations").isEmpty(), "old guns should have no toggles");
         KeyBinding.click(InputMappings.Type.KEYSYM.getOrCreate(66));
      });
      this.step(300, () -> {
         check(mc.screen == null, "a gun without toggles should not open the wheel");
         File target = new File(mc.gameDirectory, "portalmod_custom_guns/toggle_gun.zip");

         try (InputStream input = LaunchTest.class.getResourceAsStream("/toggle_gun.zip")) {
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException exception) {
            throw new IllegalStateException(exception);
         }

         CustomGunFolder.syncInGame();
         ClientSkinManager.getInstance().onSkinSelected(FLIPSIDE, 0);
         mc.player.chat("/time set noon");
      });
      this.shot(2000, "toggle_off");
      this.step(0, () -> {
         check(CustomModelManager.getToggles(FLIPSIDE).size() == 3, "there should be 3 toggles");
         check(CustomModelManager.getAnimations(FLIPSIDE).size() == 36, "toggles should not count as other animations");
         KeyBinding.click(InputMappings.Type.KEYSYM.getOrCreate(66));
      });
      this.step(300, () -> {
         check(mc.screen instanceof GunToggleScreen, "the key should open the wheel");
         // The first toggle is at the top.
         mc.screen.mouseClicked((double)mc.screen.width / 2.0, (double)mc.screen.height / 2.0 - 60.0, 0);
         check(GunToggles.isOn(FLIPSIDE, CustomModelManager.getToggles(FLIPSIDE).get(0)), "the click should switch the first toggle on");
      });
      this.shot(1400, "toggle_wheel");
      this.step(0, () -> {
         mc.setScreen(null);

         try {
            // What a restart does: forget everything and read the file.
            java.lang.reflect.Field own = GunToggles.class.getDeclaredField("OWN");
            java.lang.reflect.Field loaded = GunToggles.class.getDeclaredField("loaded");
            own.setAccessible(true);
            loaded.setAccessible(true);
            ((java.util.Map<?, ?>)own.get(null)).clear();
            loaded.setBoolean(null, false);
         } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
         }

         check(GunToggles.mask(FLIPSIDE, CustomModelManager.getToggles(FLIPSIDE)) == 1, "the toggle should have been saved");
         ClientSkinManager.getInstance().setSelectedSkinForPlayer(this.other.getUUID(), FLIPSIDE);
         GunToggles.onRemote(this.other.getUUID(), FLIPSIDE, 2);
      });
      this.shot(1500, "toggle_on_both_players");

      // Lamps, hands and glass, at midnight.
      this.step(300, () -> {
         File target = new File(mc.gameDirectory, "portalmod_custom_guns/light_gun.zip");

         try (InputStream input = LaunchTest.class.getResourceAsStream("/light_gun.zip")) {
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException exception) {
            throw new IllegalStateException(exception);
         }

         CustomGunFolder.syncInGame();
         ClientSkinManager.getInstance().onSkinSelected(LAMP, 0);
         ClientSkinManager.getInstance().setSelectedSkinForPlayer(this.other.getUUID(), LAMP);
         GunToggles.onRemote(this.other.getUUID(), LAMP, 0);
         mc.player.chat("/time set midnight");
         mc.player.xRot = 22.0F;
      });
      this.shot(3000, "light_off");
      this.step(0, () -> {
         check(CustomModelManager.getSpecialParts(LAMP).size() == 10, "there should be 10 special parts, not " + CustomModelManager.getSpecialParts(LAMP).size());
         check(lightAhead() < 90, "it should be dark, not " + lightAhead());
         GunToggles.flip(LAMP, lamp());
      });
      this.shot(1800, "light_on");
      // The slider next to the wheel turns the blue lamp green.
      this.step(0, () -> {
         check(CustomModelManager.getSliders(LAMP).size() == 1, "there should be 1 slider");
         mc.setScreen(new GunToggleScreen(LAMP));
         int right = mc.screen.width;
         mc.screen.mouseClicked((double)right * 0.8, (double)mc.screen.height / 2.0, 0);
         float clicked = net.cpgs.anim.GunSliders.get(LAMP, "hue");
         mc.screen.mouseReleased((double)right * 0.8, (double)mc.screen.height / 2.0, 0);
         check(Math.abs(clicked - 0.5F) > 0.01F, "a click should move the slider, not " + clicked);
         net.cpgs.anim.GunSliders.set(LAMP, "hue", 0.17F);
      });
      this.shot(900, "slider_wheel");
      this.step(0, () -> mc.setScreen(null));
      this.step(0, () -> {
         net.cpgs.anim.GunStateTracker.getPose(mc.player, true, LAMP, System.currentTimeMillis());
         float health = net.cpgs.anim.GunInputs.get(net.cpgs.anim.GunInputs.HEALTH);
         float height = net.cpgs.anim.GunInputs.get(net.cpgs.anim.GunInputs.Y);
         check(health == mc.player.getHealth() && Math.abs((double)height - mc.player.getY()) < 0.1, "formulas should know the player, not health " + health + " at height " + height);
         check(net.cpgs.light.GunLights.getPainted() > 20, "the light should be painted on the blocks, not on " + net.cpgs.light.GunLights.getPainted() + " faces");
         check(lightAhead() > 150, "the spotlight should light up the floor, not " + lightAhead());
         check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gunlights off")), "the command should not reach the server");
      });
      this.step(400, () -> {
         check(net.cpgs.light.GunLights.isEmpty() && lightAhead() < 90, "the command should turn the lights off");
         check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gunlights on")), "the command should not reach the server");
         GunToggles.flip(LAMP, lamp());
         GunToggles.onRemote(this.other.getUUID(), LAMP, 1 << CustomModelManager.getToggles(LAMP).indexOf(lamp()));
      });
      this.shot(1800, "light_of_other_player");
      this.step(0, () -> {
         int near = net.minecraft.client.renderer.WorldRenderer.getLightColor(mc.level, this.other.blockPosition()) & 65535;
         check(near > 60, "the other player's lamp should light up the place, not " + near);
         GunToggles.onRemote(this.other.getUUID(), LAMP, 0);
         mc.player.chat("/time set noon");
         mc.player.xRot = 5.0F;
      });
      // From close behind, to see whether the writing on the gun can be read.
      this.step(0, () -> {
         this.other.setPos(mc.player.getX() + 0.45, mc.player.getY(), mc.player.getZ() + 1.0);
         this.other.lerpTo(this.other.getX(), this.other.getY(), this.other.getZ(), 0.0F, 0.0F, 1, true);
         this.other.yBodyRot = this.other.yHeadRot = 0.0F;
         mc.player.xRot = 28.0F;
      });
      this.shot(700, "writing");
      // Leaving out what nobody can see must not change the picture.
      this.step(0, () -> {
         check(net.cpgs.model.GunStats.getLastSides() > 500, "a gun should have been counted, not " + net.cpgs.model.GunStats.getLastSides() + " sides");
         check(net.cpgs.model.GunStats.getLastDrawn() < net.cpgs.model.GunStats.getLastSides() * 3 / 4, "hidden sides should be left out, not " + net.cpgs.model.GunStats.getLastDrawn() + " of " + net.cpgs.model.GunStats.getLastSides() + " drawn");
         System.out.println("[CPGS LAUNCH TEST] sides drawn: " + net.cpgs.model.GunStats.getLastDrawn() + " of " + net.cpgs.model.GunStats.getLastSides());
         this.detail = capture();
         check(net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gundetail full")), "the command should not reach the server");
      });
      this.step(60, () -> {
         NativeImage full = capture();
         int different = 0;

         // Without the chat in the lower left corner.
         for (int y = 0; y < full.getHeight() / 2; y++) {
            for (int x = 0; x < full.getWidth(); x++) {
               int a = this.detail.getPixelRGBA(x, y);
               int b = full.getPixelRGBA(x, y);
               if (Math.abs((a & 255) - (b & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a >> 16 & 255) - (b >> 16 & 255)) > 60) {
                  different++;
               }
            }
         }

         System.out.println("[CPGS LAUNCH TEST] pixels that differ between auto and full detail: " + different + " of " + full.getHeight() / 2 * full.getWidth());
         check(net.cpgs.model.GunStats.getLastDrawn() > net.cpgs.model.GunStats.getLastSides() * 9 / 10, "full detail should draw everything, not " + net.cpgs.model.GunStats.getLastDrawn() + " of " + net.cpgs.model.GunStats.getLastSides());
         check(different < full.getHeight() * full.getWidth() / 25, "leaving out hidden sides should not change the picture, but " + different + " pixels differ");
         save("detail_auto", this.detail);
         save("detail_full", full);
         net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gundetail auto"));
         net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gunstats"));
      });
      this.shot(1500, "gun_stats");
      this.step(0, () -> {
         net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.ClientChatEvent("/gunstats"));
         // Of toggles with the same word in front of a slash, only one is on.
         java.util.List<GunToggle> songs = GunToggle.readAll(new com.google.gson.JsonParser().parse(
            "{\"animations\":[{\"name\":\"toggle.song/a_b\",\"length\":1},{\"name\":\"toggle.song/c\",\"length\":1},{\"name\":\"toggle.lamp\",\"length\":1}]}"
         ), false, (uuid, name) -> null);
         check(songs.size() == 3 && songs.get(1).id.equals("song_a_b") && songs.get(1).label.equals("Song: A b") && songs.get(0).group == null, "the toggles should be read with their group");
         GunToggles.flip("songs", songs.get(0), songs);
         GunToggles.flip("songs", songs.get(1), songs);
         GunToggles.flip("songs", songs.get(2), songs);
         check(GunToggles.mask("songs", songs) == 5, "the second song should switch the first one off, not leave " + GunToggles.mask("songs", songs));
         GunToggles.flip("songs", songs.get(2), songs);
         check(GunToggles.mask("songs", songs) == 1, "a song can be switched off, too");
         mc.setScreen(new GunToggleScreen(FLIPSIDE));
         mc.screen.mouseClicked(27.0, (double)mc.screen.height - 30.0, 0);
         mc.screen.mouseReleased(27.0, (double)mc.screen.height - 30.0, 0);
         float volume = net.cpgs.config.GunOptions.getVolume(true);
         check(volume > 0.15F && volume < 0.35F && net.cpgs.config.GunOptions.getVolume(false) == 1.0F, "the click should set the volume of the own gun, not " + volume);
      });
      this.shot(300, "volume");
      this.step(0, () -> {
         net.cpgs.config.GunOptions.setVolume(true, 1.0F);
         net.cpgs.config.GunOptions.save();
         mc.setScreen(null);
         // Parts that swing.
         File target = new File(mc.gameDirectory, "portalmod_custom_guns/physics_gun.zip");

         try (InputStream input = LaunchTest.class.getResourceAsStream("/physics_gun.zip")) {
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException exception) {
            throw new IllegalStateException(exception);
         }

         CustomGunFolder.syncInGame();
         ClientSkinManager.getInstance().onSkinSelected(PHYSICS, 0);
         ClientSkinManager.getInstance().setSelectedSkinForPlayer(this.other.getUUID(), PHYSICS);
         mc.player.xRot = 0.0F;
      });
      this.shot(6000, "physics_level");
      this.step(0, () -> {
         check(hanging(null, true) < -0.97, "a chain should hang down, not " + hanging(null, true));
         check(hanging(this.other.getUUID(), false) < -0.97, "the chain of the other player should hang down, not " + hanging(this.other.getUUID(), false));
         mc.player.xRot = 55.0F;
      });
      this.shot(6000, "physics_down");
      this.step(0, () -> {
         check(hanging(null, true) < -0.97, "a chain should still hang down when looking down, not " + hanging(null, true));
         this.sway = 0.0;
         mc.player.xRot = 35.0F;
         mc.options.setCameraType(PointOfView.THIRD_PERSON_FRONT);
         this.other.setPos(mc.player.getX() + 1.6, mc.player.getY(), mc.player.getZ() + 2.0);
         this.other.lerpTo(this.other.getX(), this.other.getY(), this.other.getZ(), 90.0F, -30.0F, 1, true);
         this.other.yBodyRot = this.other.yHeadRot = 90.0F;
      });
      this.shot(4000, "physics_outside");
      this.step(0, () -> {
         mc.options.setCameraType(PointOfView.FIRST_PERSON);
         mc.player.xRot = 12.0F;
      });
      this.shot(2500, "physics_other_player");
      // From the other side, right after the gun was moved.
      this.step(0, () -> {
         this.other.lerpTo(this.other.getX(), this.other.getY(), this.other.getZ(), -90.0F, 0.0F, 1, true);
         this.other.yBodyRot = this.other.yHeadRot = -90.0F;
      });
      this.shot(120, "physics_turned");
      this.shot(3500, "physics_other_side");
      this.step(0, () -> mc.player.xRot = 5.0F);
      this.steps.add(new Step(0, null) {
         private long begin;

         @Override
         boolean run() {
            if (this.begin == 0L) {
               this.begin = System.currentTimeMillis();
            }

            // Looking around makes everything swing.
            double time = (double)(System.currentTimeMillis() - this.begin) / 1000.0;
            mc.player.yRotO = mc.player.yRot;
            mc.player.yRot += (float)Math.sin(time * 6.0) * 25.0F;
            LaunchTest.this.sway = Math.max(LaunchTest.this.sway, 1.0 + hanging(null, true));
            return time > 2.5;
         }
      });
      this.shot(0, "physics_swinging");
      this.step(0, () -> {
         check(this.sway > 0.005, "looking around should make the chain swing, not " + this.sway);
         mc.player.yRot = 0.0F;
      });
      this.step(0, () -> mc.player.xRot = 5.0F);
      this.step(900, () -> GunStateTracker.onLocalAction(GunAction.INSPECT, null));
      this.shot(430, "hand_inspect");
      this.shot(1400, "inspect_open");
      this.shot(1450, "hand_closes_panel");

      this.addsMore(mc);

      // The refresh button. One upload is made to look outdated, so that there is something to download from the site.
      this.step(0, () -> {
         File list = new File(mc.gameDirectory, "portalmod_skin_override/site_sync.json");

         try {
            String text = new String(Files.readAllBytes(list.toPath()), StandardCharsets.UTF_8);
            Files.write(list.toPath(), text.replaceFirst("(\"textures/[^\"]+\": \")", "$1old").getBytes(StandardCharsets.UTF_8));
         } catch (IOException exception) {
            throw new IllegalStateException(exception);
         }

         mc.setScreen(SkinSelectorScreen.getInstance(null));
         ClientSkinManager.getInstance().onSkinCatalogRefresh();
         check(SiteSkins.isRunning(), "the refresh should have started");
      });
      this.shot(400, "refresh_running");
      this.steps.add(new Step(0, null) {
         @Override
         boolean run() {
            return !SiteSkins.isRunning();
         }
      });
      this.shot(400, "refresh_done");
      this.step(0, () -> check(SiteSkins.status().matches("[1-9][0-9]* new guns?"), "a gun should have been downloaded: " + SiteSkins.status()));
      this.step(0, () -> check(ClientSkinManager.getInstance().getSkinCatalog().size() > 200, "all skins should still be there"));
      this.twoGunsInSinglePlayer(mc);
      this.joinServerWithout(mc);
      this.step(500, () -> {
         System.out.println("[CPGS LAUNCH TEST] PASSED");
         mc.stop();
      });
      MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.RenderTickEvent>)this::onRender);
   }

   /** Gun stands with redstone and antlines, guns on the ground and locked skins. The workflow turns "adds more" on. */
   private void addsMore(Minecraft mc) {
      net.minecraft.util.math.BlockPos[] at = new net.minecraft.util.math.BlockPos[1];
      java.util.function.Supplier<net.cpgs.more.GunStandTile> stand = () -> (net.cpgs.more.GunStandTile)mc.level.getBlockEntity(at[0]);
      this.step(500, () -> {
         this.other.setPos(mc.player.getX() - 30.0, mc.player.getY(), mc.player.getZ());
         this.other.lerpTo(this.other.getX(), this.other.getY(), this.other.getZ(), 0.0F, 0.0F, 1, true);
         ClientSkinManager.getInstance().onSkinSelected("innovations", 0);
         at[0] = mc.player.blockPosition().offset(0, 0, 3);
         String x = at[0].getX() + " ";
         int y = at[0].getY();
         int z = at[0].getZ();
         mc.player.chat("/fill " + (at[0].getX() - 3) + " " + y + " " + (z + 4) + " " + (at[0].getX() + 3) + " " + (y + 4) + " " + (z + 4) + " portalmod:lunecast");
         mc.player.chat("/setblock " + x + y + " " + z + " customizableportalgunskins:gun_stand");
         mc.player.xRot = 25.0F;
      });
      this.step(1500, () -> {
         check(stand.get() != null && stand.get().getGun().isEmpty(), "there should be an empty stand");
         check(net.cpgs.more.client.MoreClient.onRightClickWithGun(), "the click should be for the stand, not on " + mc.hitResult);
      });
      this.shot(1500, "more_stand");
      this.step(0, () -> {
         check(!stand.get().getGun().isEmpty() && mc.player.getMainHandItem().isEmpty(), "the gun should be on the stand");
         check(stand.get().getRise(1.0F) > 5.0F, "the stand should have lifted the gun, not " + stand.get().getRise(1.0F));
         check(stand.get().getLook().skin.equals("innovations"), "the gun should keep the skin, not " + stand.get().getLook().skin);
         mc.player.chat("/setblock " + (at[0].getX() + 1) + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:redstone_block");
      });
      this.shot(700, "more_stand_fires");
      this.step(600, () -> {
         check(stand.get().getGun().getTag().getInt("LastPortal") == -1, "redstone should have fired the left portal");
         check(mc.level.getEntitiesOfClass(net.portalmod.common.sorted.portal.PortalEntity.class, mc.player.getBoundingBox().inflate(10.0)).stream().anyMatch(portal -> portal.getGunUUID().equals(net.portalmod.common.sorted.portalgun.PortalGun.getUUID(stand.get().getGun()).get())), "there should be a portal of the stand's gun");
         net.minecraft.nbt.CompoundNBT settings = stand.get().getSettings();
         settings.putBoolean("ClosesPortals", true);
         net.cpgs.more.MoreNetwork.CHANNEL.sendToServer(new net.cpgs.more.MoreNetwork.EditStand(at[0], settings.copy(), false));
         mc.player.chat("/setblock " + (at[0].getX() + 1) + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:air");
      });
      this.step(1200, () -> {
         check(mc.level.getEntitiesOfClass(net.portalmod.common.sorted.portal.PortalEntity.class, mc.player.getBoundingBox().inflate(10.0)).stream().noneMatch(portal -> portal.getGunUUID().equals(net.portalmod.common.sorted.portalgun.PortalGun.getUUID(stand.get().getGun()).get())), "the portal should close without power");
         mc.player.chat("/setblock " + (at[0].getX() + 1) + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:redstone_block");
         net.minecraft.nbt.CompoundNBT settings = stand.get().getSettings();
         settings.putInt("Mode", net.cpgs.more.GunStandTile.TURN);
         settings.putInt("Interval", 20);
         net.cpgs.more.MoreNetwork.CHANNEL.sendToServer(new net.cpgs.more.MoreNetwork.EditStand(at[0], settings, false));
      });
      this.step(1700, () -> check(Math.abs(stand.get().getSettings().getFloat("Yaw")) > 80.0F, "the stand should have turned"));
      this.step(0, () -> net.cpgs.more.client.MoreClient.openStand(stand.get()));
      this.shot(600, "more_stand_settings");
      // The second page: how the claws hold the gun.
      this.step(0, () -> {
         net.minecraft.client.gui.widget.Widget button = (net.minecraft.client.gui.widget.Widget)mc.screen.children().get(0);
         mc.screen.mouseClicked((double)(button.x + 5), (double)(button.y + 5), 0);
         check(mc.screen.children().size() == 12, "the page for the grip should have 12 controls, not " + mc.screen.children().size());
         net.minecraft.nbt.CompoundNBT settings = stand.get().getSettings();
         settings.putFloat("GunRoll", 90.0F);
         settings.putFloat("GunTurn", 30.0F);
         settings.putFloat("GripUp", 2.0F);
         settings.putFloat("Claws", 1.0F);
         net.cpgs.more.MoreNetwork.CHANNEL.sendToServer(new net.cpgs.more.MoreNetwork.EditStand(at[0], settings, false));
      });
      this.shot(1500, "more_stand_grip");
      this.step(0, () -> {
         mc.setScreen(null);
         mc.player.chat("/data merge block " + at[0].getX() + " " + at[0].getY() + " " + at[0].getZ() + " {Look:{Skin:\"" + PHYSICS + "\"},Settings:{Pitch:-35.0f,GunRoll:0.0f,GunTurn:0.0f,Yaw:90.0f,Mode:4}}");
      });
      this.shot(4000, "physics_stand");
      this.step(0, () -> {
         mc.player.chat("/data merge block " + at[0].getX() + " " + at[0].getY() + " " + at[0].getZ() + " {Settings:{Pitch:0.0f,GunRoll:90.0f,GunTurn:30.0f}}");
      });
      this.step(1000, () -> {
      });
      this.step(0, () -> {
         check(stand.get().getSettings().getFloat("GunRoll") == 90.0F, "the server should have changed the grip");
         float[] angles = stand.get().getGunAngles(10.0F, 0.0F);
         check(Math.abs(angles[0] - 40.0F) < 0.1F && Math.abs(angles[1]) < 0.1F && Math.abs(angles[2] - 90.0F) < 0.1F, "the gun should be turned and rolled, not " + java.util.Arrays.toString(angles));
         float[] same = stand.get().getGunAngles(10.0F, 20.0F);
         net.minecraft.util.math.vector.Vector3d ahead = net.minecraft.util.math.vector.Vector3d.directionFromRotation(same[1], same[0]);
         check(ahead.y < -0.2 && ahead.y > -0.4, "a tilted stand should tilt the turned gun, not " + ahead);
         net.minecraft.nbt.CompoundNBT settings = stand.get().getSettings();
         for (String key : new String[]{"GunRoll", "GunTurn", "GripUp", "Claws"}) {
            settings.putFloat(key, 0.0F);
         }

         net.cpgs.more.MoreNetwork.CHANNEL.sendToServer(new net.cpgs.more.MoreNetwork.EditStand(at[0], settings, false));
      });
      this.step(500, () -> {
         mc.setScreen(null);
         check(net.cpgs.more.client.MoreClient.useStand(at[0]), "the stand should be in use");
      });
      this.step(1000, () -> {
         check(stand.get().getGun().isEmpty() && !mc.player.getMainHandItem().isEmpty(), "the gun should be back in the hand");
         check(stand.get().getRise(1.0F) < 6.0F, "the stand should be folding down, not " + stand.get().getRise(1.0F));
         check(mc.level.getBlockState(at[0]).getValue(net.cpgs.more.GunStandBlock.SIGNAL), "the stand should tell that the gun was taken");
         net.cpgs.more.client.MoreClient.toggleLock("glow_test", 0);
      });
      this.step(700, () -> {
         check(net.cpgs.more.client.MoreClient.isLocked(), "the skin should be locked to the gun");
         check(net.cpgs.more.client.ShownGuns.getOwnSkin().equals("glow_test"), "the locked skin should be shown");
      });
      this.shot(0, "more_locked");
      // Every look of the stand: folded, and then with guns.
      this.step(300, () -> {
         check(stand.get().getRise(1.0F) == 0.0F && stand.get().getShownPitch(1.0F) == 0.0F, "the stand should be folded, not " + stand.get().getRise(1.0F));
         String[] looks = {"_dark", "_vintage", "", "_overgrown", "_heavy"};
         for (int i = 0; i < 5; i++) {
            mc.player.chat("/setblock " + (at[0].getX() + 2 * i - 4) + " " + at[0].getY() + " " + (at[0].getZ() + 1) + " customizableportalgunskins:gun_stand" + looks[i]);
         }
         mc.player.chat("/setblock " + at[0].getX() + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:air");
         mc.player.chat("/setblock " + (at[0].getX() + 1) + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:air");
         mc.player.xRot = 12.0F;
      });
      this.shot(1500, "stands_folded");
      this.step(0, () -> {
         ItemStack held = mc.player.getMainHandItem().copy();
         net.cpgs.more.SkinLock.clear(held);
         mc.getSingleplayerServer().execute(() -> {
            for (int i = 0; i < 5; i++) {
               net.cpgs.more.GunStandTile tile = (net.cpgs.more.GunStandTile)mc.getSingleplayerServer().overworld().getBlockEntity(at[0].offset(2 * i - 4, 0, 1));
               net.minecraft.nbt.CompoundNBT settings = tile.getSettings();
               settings.putFloat("Yaw", i * 45.0F - 90.0F);
               settings.putFloat("Pitch", i * 12.0F - 24.0F);
               settings.putFloat("Height", 0.4F + i * 0.15F);
               settings.putFloat("Size", i == 4 ? 1.3F : 1.0F);
               tile.setSettings(settings);
               ItemStack gun = held.copy();
               net.portalmod.common.sorted.portalgun.PortalGun.onDuplicate(gun);
               tile.put(gun, new net.cpgs.more.GunLook(i % 2 == 0 ? "innovations" : FLIPSIDE, 0, 0, ""));
            }
         });
      });
      this.shot(450, "stands_opening");
      this.shot(2200, "stands_raised");
      this.step(0, () -> check(net.cpgs.more.client.ShownGuns.findRaisedGun(5.0) != null, "the raised gun should be found where it is"));
      this.step(0, () -> mc.player.chat("/fill " + (at[0].getX() - 4) + " " + at[0].getY() + " " + (at[0].getZ() + 1) + " " + (at[0].getX() + 4) + " " + at[0].getY() + " " + (at[0].getZ() + 1) + " minecraft:air"));
      this.step(0, () -> mc.setScreen(SkinSelectorScreen.getInstance(null)));
      this.shot(700, "more_lock_button");
      this.step(0, () -> {
         mc.setScreen(null);
         mc.player.chat("/fill " + (at[0].getX() - 1) + " " + at[0].getY() + " " + at[0].getZ() + " " + (at[0].getX() + 1) + " " + at[0].getY() + " " + at[0].getZ() + " minecraft:air");
         mc.player.xRot = 45.0F;
         KeyBinding.click(InputMappings.Type.KEYSYM.getOrCreate(71));
         KeyBinding.set(InputMappings.Type.KEYSYM.getOrCreate(71), true);
      });
      this.shot(900, "more_placing");
      this.step(0, () -> KeyBinding.set(InputMappings.Type.KEYSYM.getOrCreate(71), false));
      this.step(900, () -> {
         List<net.cpgs.more.PlacedGunEntity> guns = mc.level.getEntitiesOfClass(net.cpgs.more.PlacedGunEntity.class, mc.player.getBoundingBox().inflate(8.0));
         check(guns.size() == 1 && mc.player.getMainHandItem().isEmpty(), "the gun should lie on the ground, not " + guns.size());
         net.minecraft.nbt.CompoundNBT settings = guns.get(0).getSettings();
         mc.player.chat("/give @p portalmod:portalgun");
         net.minecraft.util.math.vector.Vector3d center = guns.get(0).getCenter();
         mc.getSingleplayerServer().execute(() -> {
            net.minecraft.world.server.ServerWorld world = mc.getSingleplayerServer().overworld();
            for (int i = 0; i < 3; i++) {
               ItemStack gun = guns.get(0).getGun().copy();
               net.cpgs.more.SkinLock.clear(gun);
               net.portalmod.common.sorted.portalgun.PortalGun.onDuplicate(gun);
               world.addFreshEntity(new net.cpgs.more.PlacedGunEntity(world, gun, new net.cpgs.more.GunLook("innovations", 0, 0, ""), center.add(i - 1.3, 0.7, 1.0), 90.0F, i == 1 ? 35.0F : 0.0F, i == 2 ? 180.0F : 0.0F, i == 1 ? 2.0F : 1.0F));
            }
         });
         net.cpgs.more.client.MoreClient.openPlacedGun(guns.get(0));
      });
      this.shot(1200, "more_placed");
      this.step(0, () -> {
         mc.setScreen(null);
         PlayerEntity player = mc.player;
         for (net.cpgs.more.PlacedGunEntity gun : mc.level.getEntitiesOfClass(net.cpgs.more.PlacedGunEntity.class, player.getBoundingBox().inflate(8.0))) {
            net.cpgs.more.MoreNetwork.CHANNEL.sendToServer(new net.cpgs.more.MoreNetwork.UsePlacedGun(((net.minecraft.entity.Entity)gun).getId()));
         }
      });
      this.step(900, () -> {
         check(mc.level.getEntitiesOfClass(net.cpgs.more.PlacedGunEntity.class, mc.player.getBoundingBox().inflate(8.0)).isEmpty(), "all guns should have been picked up");
         // A lamp on a stand, at midnight and with nothing in the hand.
         mc.player.chat("/clear @p");
         mc.player.chat("/time set midnight");
         mc.player.chat("/setblock " + at[0].getX() + " " + at[0].getY() + " " + at[0].getZ() + " customizableportalgunskins:gun_stand");
         mc.player.xRot = 25.0F;
         ClientSkinManager.getInstance().onSkinSelected(LAMP, 0);
         if (!GunToggles.isOn(LAMP, lamp())) {
            GunToggles.flip(LAMP, lamp());
         }
      });
      this.step(1500, () -> mc.player.chat("/give @p portalmod:portalgun"));
      this.step(1200, () -> check(net.cpgs.more.client.MoreClient.useStand(at[0]), "the stand should be in use"));
      this.shot(2500, "more_stand_light");
      this.step(0, () -> {
         check(mc.player.getMainHandItem().isEmpty() && stand.get().getLook().toggles != 0, "the gun should be on the stand with its toggles");
         check(net.cpgs.light.GunLights.getPainted() > 20, "the stand should light up the blocks, not " + net.cpgs.light.GunLights.getPainted() + " faces");
      });
   }

   private void twoGunsInSinglePlayer(Minecraft mc) {
      // The skin selector is still open, and the game stands still while it is.
      this.step(300, () -> {
         mc.setScreen(null);
         mc.player.chat("/clear @p");
         mc.player.chat("/time set noon");
         mc.player.chat("/give @p portalmod:portalgun");
         mc.player.chat("/give @p portalmod:portalgun");
      });
      this.twoLockedGuns(mc);
      this.shot(300, "two_locked_guns");
   }

   /** A server with PortalMod only. The workflow starts it. */
   private void joinServerWithout(Minecraft mc) {
      // Later in the queue, because leaving a world draws frames, and every frame would run this step again.
      this.step(300, () -> mc.tell(() -> {
         mc.level.disconnect();
         mc.clearLevel(new net.minecraft.client.gui.screen.DirtMessageScreen(new net.minecraft.util.text.StringTextComponent("Leaving")));
         mc.setScreen(new net.minecraft.client.gui.screen.ConnectingScreen(new MainMenuScreen(), mc, "127.0.0.1", 25565));
      }));
      this.steps.add(new Step(0, null) {
         @Override
         boolean run() {
            // The connection of the old world is still there while that is being saved.
            return !mc.hasSingleplayerServer() && mc.getConnection() != null && !mc.getConnection().getConnection().isMemoryConnection();
         }
      });
      this.step(5000, () -> {
         check(!mc.hasSingleplayerServer(), "this should be the server");
         check(!net.cpgs.more.client.MoreClient.isAvailable(), "a server without the mod should turn things off");
         check(!net.cpgs.more.client.MoreClient.useStand(mc.player.blockPosition()), "nothing should be sent to a server without the mod");
         net.minecraft.util.NonNullList<ItemStack> items = net.minecraft.util.NonNullList.create();
         net.portalmod.core.PortalModTab.INSTANCE.fillItemList(items);
         check(items.size() > 20 && items.stream().noneMatch(item -> item.getItem().getDescriptionId().contains("gun_stand")), "the creative menu should leave the stand out");
         mc.gameMode.handleCreativeModeItemAdd(new ItemStack(net.portalmod.core.init.ItemInit.PORTALGUN.get()), 36);
         mc.gameMode.handleCreativeModeItemAdd(new ItemStack(net.portalmod.core.init.ItemInit.PORTALGUN.get()), 37);
      });
      this.twoLockedGuns(mc);
      this.shot(300, "server_without");
   }

   /** Two guns in one hotbar, each with its own skin, whatever is selected. */
   private void twoLockedGuns(Minecraft mc) {
      this.step(1500, () -> {
         ClientSkinManager.getInstance().onSkinSelected(TEMPLATE, 0);
         mc.player.inventory.selected = 0;
      });
      this.step(800, () -> {
         // In the menu, where the game of a single player stands still.
         mc.setScreen(SkinSelectorScreen.getInstance(null));
         net.cpgs.more.client.MoreClient.toggleLock("glow_test", 0);
         check(net.cpgs.more.client.MoreClient.isLocked(), "the lock should show right away");
         mc.setScreen(null);
      });
      this.step(1500, () -> mc.player.inventory.selected = 1);
      this.step(800, () -> {
         check(!net.cpgs.more.client.MoreClient.isLocked(), "the second gun should not be locked");
         net.cpgs.more.client.MoreClient.toggleLock("innovations", 0);
      });
      this.step(7000, () -> {
         check(net.cpgs.more.client.ShownGuns.getOwnSkin().equals("innovations"), "the second gun should have its own skin, not " + net.cpgs.more.client.ShownGuns.getOwnSkin());
         mc.player.inventory.selected = 0;
         check(net.cpgs.more.client.ShownGuns.getOwnSkin().equals("glow_test"), "the first gun should keep its skin, not " + net.cpgs.more.client.ShownGuns.getOwnSkin());
      });
   }

   private void onRender(TickEvent.RenderTickEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (System.currentTimeMillis() > this.deadline) {
         System.out.println("[CPGS LAUNCH TEST] FAILED, stuck in step " + this.next + " on screen " + mc.screen + (mc.screen == null ? "" : " " + mc.screen.getTitle().getString()));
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
         try {
            if (step.run()) {
               this.due = 0L;
               this.next++;
            }
         } catch (Throwable error) {
            System.out.println("[CPGS LAUNCH TEST] FAILED in step " + this.next + ": " + error);
            this.next = this.steps.size();
            error.printStackTrace();
            mc.stop();
         }
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException(message);
      }
   }

   private void step(int delay, Runnable action) {
      this.steps.add(new Step(delay, action));
   }

   /** -1 when the first chain of the physics gun hangs straight down. */
   private static double hanging(UUID owner, boolean firstPerson) {
      double[] direction = net.cpgs.model.PartPhysics.getDirection(PHYSICS, owner, firstPerson, 0);
      return direction == null ? 9.0 : direction[1];
   }

   private static GunToggle lamp() {
      return CustomModelManager.getToggles(LAMP).stream().filter(toggle -> toggle.id.contains("work_light")).findFirst().get();
   }

   /** How bright lamps make the block the player looks at, up to 240. */
   private static int lightAhead() {
      BlockRayTraceResult hit = aim();
      return net.minecraft.client.renderer.WorldRenderer.getLightColor(Minecraft.getInstance().level, hit.getBlockPos().relative(hit.getDirection())) & 65535;
   }

   private static GunState own() {
      return GunStateTracker.get(null);
   }

   private GunState other() {
      return GunStateTracker.get(this.other.getUUID());
   }

   private static boolean isWalking(GunAction ground) {
      return ground == GunAction.WALK || ground == GunAction.WALK_BACK || ground == GunAction.STRAFE_LEFT || ground == GunAction.STRAFE_RIGHT;
   }

   private static BlockRayTraceResult aim() {
      PlayerEntity player = Minecraft.getInstance().player;
      Vector3d eye = player.getEyePosition(1.0F);
      return player.level.clip(new RayTraceContext(eye, eye.add(player.getViewVector(1.0F).scale(100.0)), RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
   }

   /** Sends the other player along, one step per tick. */
   private void move(int millis, double x, double y, boolean onGround) {
      this.steps.add(new Step(0, null) {
         private long begin;
         private int lastTick;

         @Override
         boolean run() {
            PlayerEntity player = LaunchTest.this.other;
            if (this.begin == 0L) {
               this.begin = System.currentTimeMillis();
            }

            if (player.tickCount != this.lastTick) {
               this.lastTick = player.tickCount;
               player.setOnGround(onGround);
               // Ten steps ahead, because a slow computer runs several ticks for every frame.
               player.lerpTo(player.getX() + x * 10.0, player.getY() + y * 10.0, player.getZ(), 90.0F, 0.0F, 10, true);
            }

            // A slow computer can need longer until the walk shows.
            long time = System.currentTimeMillis() - this.begin;
            return time > (long)millis && (!onGround || isWalking(other().getGround()) || time > 5000L);
         }
      });
   }

   private void shot(int delay, String name) {
      this.step(delay, () -> save(name, capture()));
   }

   private static NativeImage capture() {
      Minecraft mc = Minecraft.getInstance();
      return ScreenShotHelper.takeScreenshot(mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getMainRenderTarget());
   }

   private static void save(String name, NativeImage image) {
      File file = new File(Minecraft.getInstance().gameDirectory, "screenshots/" + name + ".png");
      file.getParentFile().mkdirs();

      try {
         image.writeToFile(file);
      } catch (IOException exception) {
         throw new IllegalStateException(exception);
      } finally {
         image.close();
      }
   }

   private static class Step {
      final int delay;
      final Runnable action;

      Step(int delay, Runnable action) {
         this.delay = delay;
         this.action = action;
      }

      /** Returns true when the step is done, otherwise it runs again in the next frame. */
      boolean run() {
         this.action.run();
         return true;
      }
   }
}
