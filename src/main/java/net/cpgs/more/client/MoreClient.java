package net.cpgs.more.client;

import net.portalmod.common.items.WrenchItem;
import net.minecraft.util.Hand;
import net.portalmod.common.sorted.portalgun.skins.PortalGunSkin;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.util.text.TextFormatting;
import net.cpgs.model.CustomModelManager;
import net.cpgs.anim.GunSliders;
import net.cpgs.anim.GunToggles;
import net.cpgs.more.GunLook;
import net.cpgs.relay.RelaySkinSync;
import java.util.UUID;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.cpgs.more.GunStandBlock;
import net.cpgs.more.GunStandTile;
import net.cpgs.more.MoreContent;
import net.cpgs.more.MoreNetwork;
import net.cpgs.more.PlacedGunEntity;
import net.cpgs.more.SkinLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/** The player's side of what needs the server: clicks on stands and placed guns, and putting a gun down. */
public final class MoreClient {
   /** Half of how thick a gun is when it lies on its side. */
   private static final double THICKNESS = 0.13;
   private static final KeyBinding PLACE_KEY = new KeyBinding("key.customizableportalgunskins.place", 71, "key.category.portalmod");
   private static final Object PREVIEW = new Object();
   private static UUID lockedGun;
   private static int sinceSync;
   private static boolean placing;
   private static float turned;
   private static float tilted;
   private static float rolled;

   private MoreClient() {
   }

   public static void register(IEventBus modBus) {
      modBus.addListener(MoreClient::onSetup);
      MinecraftForge.EVENT_BUS.addListener(MoreClient::onTick);
      MinecraftForge.EVENT_BUS.addListener(MoreClient::onScroll);
      MinecraftForge.EVENT_BUS.addListener(MoreClient::onUse);
      MinecraftForge.EVENT_BUS.addListener(MoreClient::onTooltip);
      MinecraftForge.EVENT_BUS.addListener(MoreClient::onRenderWorld);
   }

   private static void onSetup(FMLClientSetupEvent event) {
      RenderingRegistry.registerEntityRenderingHandler(MoreContent.PLACED_GUN.get(), PlacedGunRenderer::new);
      ClientRegistry.bindTileEntityRenderer(MoreContent.STAND_TILE.get(), GunStandRenderer::new);
      event.enqueueWork(() -> ClientRegistry.registerKeyBinding(PLACE_KEY));
   }

   /** Whether the server has the mod. Without it, everything that is not only on this computer is turned off. */
   public static boolean isAvailable() {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.player != null
         && minecraft.getConnection() != null
         && (minecraft.hasSingleplayerServer() || MoreNetwork.CHANNEL.isRemotePresent(minecraft.getConnection().getConnection()));
   }

   /** Whether the creative menu should leave the stand out. */
   public static boolean isHidden() {
      return Minecraft.getInstance().player != null && !isAvailable();
   }

   private static ItemStack heldGun() {
      Minecraft minecraft = Minecraft.getInstance();
      ItemStack held = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getMainHandItem();
      return held.getItem() instanceof PortalGun ? held : ItemStack.EMPTY;
   }

   private static String ownSkin() {
      String skin = ClientSkinManager.getInstance().getSelectedSkinForPlayer(null);
      return SkinLock.isValid(skin) ? skin : "default";
   }

   private static GunLook ownLook() {
      return look(ownSkin(), ClientSkinManager.getInstance().getTintForPlayerOnSkin(null, ownSkin()));
   }

   /** This skin with the toggles and sliders the player has set for it. */
   private static GunLook look(String skin, int tint) {
      return new GunLook(skin, tint, GunToggles.mask(skin, CustomModelManager.getToggles(skin)), GunSliders.encode(skin, CustomModelManager.getSliders(skin)));
   }

   // ------------------------------------------------------------------ clicks

   /** @return whether the click was meant for a stand or a placed gun, so that no portal is fired */
   public static boolean onRightClickWithGun() {
      RayTraceResult hit = Minecraft.getInstance().hitResult;
      if (!isAvailable() || hit == null) {
         return false;
      }

      GunStandTile raised = ShownGuns.findRaisedGun(getReach());
      if (raised != null) {
         return useStand(raised.getBlockPos());
      }

      if (hit instanceof EntityRayTraceResult) {
         Entity entity = ((EntityRayTraceResult)hit).getEntity();
         if (entity instanceof PlacedGunEntity) {
            MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.UsePlacedGun(entity.getId()));
            return true;
         }
      } else if (hit instanceof BlockRayTraceResult && hit.getType() == RayTraceResult.Type.BLOCK) {
         BlockPos pos = ((BlockRayTraceResult)hit).getBlockPos();
         return Minecraft.getInstance().level.getBlockState(pos).getBlock() instanceof GunStandBlock && useStand(pos);
      }

      return false;
   }

   private static double getReach() {
      return (double)Minecraft.getInstance().gameMode.getPickRange();
   }

   private static void onUse(InputEvent.ClickInputEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (!event.isUseItem() || event.getHand() != Hand.MAIN_HAND || !isAvailable() || minecraft.player.isSpectator()) {
         return;
      }

      GunStandTile raised = ShownGuns.findRaisedGun(getReach());
      if (raised != null) {
         event.setCanceled(true);
         if (WrenchItem.usedWrench(minecraft.player, Hand.MAIN_HAND)) {
            openStand(raised);
         } else {
            useStand(raised.getBlockPos());
         }
      }
   }

   public static boolean useStand(BlockPos pos) {
      if (!isAvailable()) {
         return false;
      }

      MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.UseStand(pos, ownLook()));
      return true;
   }

   public static void openStand(GunStandTile stand) {
      Minecraft.getInstance().setScreen(new GunSettingsScreen(stand));
   }

   public static void openPlacedGun(PlacedGunEntity gun) {
      Minecraft.getInstance().setScreen(new GunSettingsScreen(gun));
   }

   // ------------------------------------------------------------------ locking a skin

   public static boolean canLock() {
      return PortalGun.getUUID(heldGun()).isPresent();
   }

   /** Whether a skin is locked to the gun in the hand. */
   public static boolean isLocked() {
      return GunLocks.get(heldGun()) != null;
   }

   /** Locks this skin to the gun in the hand, or takes the lock off. */
   public static void toggleLock(String skin, int tint) {
      if (canLock() && SkinLock.isValid(skin)) {
         GunLocks.set(heldGun(), isLocked() ? GunLook.NONE : look(skin, tint));
      }
   }

   /**
    * A locked gun carries its own toggles and sliders. Whoever takes it in the hand gets them, and it
    * remembers when they change them.
    */
   private static void syncLock() {
      ItemStack gun = heldGun();
      GunLocks.tick(gun);
      GunLook shown = ShownGuns.getLockedLook(ShownGuns.heldGun(Minecraft.getInstance().player));
      RelaySkinSync.setLocalLock(shown == null ? null : shown.skin, shown == null ? 0 : shown.tint);
      GunLook look = ShownGuns.getLockedLook(gun);
      UUID id = look == null ? null : PortalGun.getUUID(gun).orElse(null);
      if (id == null) {
         lockedGun = null;
      } else if (!id.equals(lockedGun)) {
         lockedGun = id;
         GunToggles.setMask(look.skin, CustomModelManager.getToggles(look.skin), look.toggles);
         GunSliders.decode(look.skin, CustomModelManager.getSliders(look.skin), look.sliders);
      } else if (++sinceSync >= 5) {
         sinceSync = 0;
         GunLook now = look(look.skin, look.tint);
         if (!now.isSame(look)) {
            GunLocks.set(gun, now);
         }
      }
   }

   private static void onTooltip(ItemTooltipEvent event) {
      GunLook look = event.getItemStack().getItem() instanceof PortalGun ? GunLocks.get(event.getItemStack()) : null;
      if (look != null) {
         String locked = look.skin;
         PortalGunSkin skin = ClientSkinManager.getInstance().getSkinDefinition(locked);
         event.getToolTip().add(new TranslationTextComponent("tooltip.customizableportalgunskins.locked", skin == null ? locked : skin.name).withStyle(TextFormatting.GRAY));
      }
   }

   // ------------------------------------------------------------------ putting a gun down: hold the key, turn, let go

   private static void onTick(TickEvent.ClientTickEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (event.phase != TickEvent.Phase.END || minecraft.player == null) {
         return;
      }

      syncLock();
      boolean possible = minecraft.screen == null && !heldGun().isEmpty() && !minecraft.player.isSpectator();
      if (!possible) {
         placing = false;
      } else if (placing && !PLACE_KEY.isDown()) {
         placing = false;
         Target target = findTarget(minecraft.player, 1.0F);
         MoreNetwork.CHANNEL.sendToServer(new MoreNetwork.PlaceGun(target.center, target.yaw, target.pitch, target.roll, ownLook()));
      } else if (!placing && PLACE_KEY.consumeClick()) {
         if (isAvailable()) {
            placing = true;
            turned = 0.0F;
            tilted = 0.0F;
            rolled = 0.0F;
         } else {
            minecraft.player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.server_without"), true);
         }
      }

      if (placing) {
         minecraft.player.displayClientMessage(new TranslationTextComponent("message.customizableportalgunskins.placing"), true);
      }

      while (PLACE_KEY.consumeClick()) {
         // Holding the key down counts as many clicks.
      }
   }

   private static void onScroll(InputEvent.MouseScrollEvent event) {
      if (!placing || event.getScrollDelta() == 0.0) {
         return;
      }

      float step = event.getScrollDelta() > 0.0 ? 7.5F : -7.5F;
      if (net.minecraft.client.gui.screen.Screen.hasControlDown()) {
         tilted += step;
      } else if (net.minecraft.client.gui.screen.Screen.hasShiftDown()) {
         rolled += step;
      } else {
         turned += step;
      }

      event.setCanceled(true);
   }

   private static void onRenderWorld(RenderWorldLastEvent event) {
      Minecraft minecraft = Minecraft.getInstance();
      ItemStack gun = heldGun();
      if (!placing || gun.isEmpty()) {
         return;
      }

      Target target = findTarget(minecraft.player, event.getPartialTicks());
      Vector3d camera = minecraft.gameRenderer.getMainCamera().getPosition();
      MatrixStack matrices = event.getMatrixStack();
      IRenderTypeBuffer.Impl buffers = minecraft.renderBuffers().bufferSource();
      matrices.pushPose();
      matrices.translate(target.center.x - camera.x, target.center.y - camera.y, target.center.z - camera.z);
      int light = WorldRenderer.getLightColor(minecraft.level, new BlockPos(target.center));
      ShownGuns.draw(ShownGun.preview(PREVIEW, gun, ownLook(), target.center, target.yaw, target.pitch, target.roll), matrices, buffers, light);
      matrices.popPose();
      buffers.endBatch();
   }

   /** Flat on its side on floors and ceilings, flat against walls, and in the air when there is nothing in reach. */
   private static Target findTarget(PlayerEntity player, float partialTicks) {
      Minecraft minecraft = Minecraft.getInstance();
      RayTraceResult hit = player.pick((double)minecraft.gameMode.getPickRange(), partialTicks, false);
      float yaw = player.getViewYRot(partialTicks);
      if (!(hit instanceof BlockRayTraceResult) || hit.getType() != RayTraceResult.Type.BLOCK) {
         Vector3d center = player.getEyePosition(partialTicks).add(player.getViewVector(partialTicks).scale(2.0));
         return new Target(center, yaw + turned, tilted, rolled);
      }

      Direction side = ((BlockRayTraceResult)hit).getDirection();
      Vector3d center = hit.getLocation().add((double)side.getStepX() * THICKNESS, (double)side.getStepY() * THICKNESS, (double)side.getStepZ() * THICKNESS);
      return side.getAxis() == Direction.Axis.Y
         ? new Target(center, yaw + turned, tilted, 90.0F + rolled)
         : new Target(center, side.toYRot() + 90.0F + turned, tilted, rolled);
   }

   private static final class Target {
      final Vector3d center;
      final float yaw;
      final float pitch;
      final float roll;

      Target(Vector3d center, float yaw, float pitch, float roll) {
         this.center = center;
         this.yaw = yaw;
         this.pitch = Math.max(-90.0F, Math.min(90.0F, pitch));
         this.roll = roll;
      }
   }
}
