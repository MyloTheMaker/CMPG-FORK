package net.cpgs.more.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunState;
import net.cpgs.more.GunStandBlock;
import net.cpgs.more.SkinLock;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3f;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/** Decides which skin a gun shows, and draws guns that nobody holds. Render thread only. */
public final class ShownGuns {
   /** Owner of guns on stands and on the ground, whose toggles and colors are nobody's. */
   public static final UUID NOBODY = new UUID(0L, 0L);
   private static final float SIZE = 0.75F;
   private static final Map<Object, GunState> STATES = new WeakHashMap<>();
   private static GunState state;
   private static String skin;
   private static int tint;

   private ShownGuns() {
   }

   // ------------------------------------------------------------------ skins

   /** The skin a player's gun shows: the one locked to the gun, or else the one the player selected. */
   public static String getSkin(PlayerEntity player, boolean local) {
      String locked = player == null ? null : getLockedSkin(heldGun(player));
      return locked != null ? locked : ClientSkinManager.getInstance().getSelectedSkinForPlayer(local ? null : player.getUUID());
   }

   public static String getOwnSkin() {
      return getSkin(Minecraft.getInstance().player, true);
   }

   private static ItemStack heldGun(PlayerEntity player) {
      ItemStack main = player.getMainHandItem();
      return main.getItem() instanceof PortalGun ? main : player.getOffhandItem();
   }

   /** Null when there is none, or when this computer does not have it. */
   private static String getLockedSkin(ItemStack gun) {
      String locked = SkinLock.get(gun);
      return locked != null && canShow(locked) ? locked : null;
   }

   private static boolean canShow(String id) {
      return ClientSkinManager.getInstance().getSkinDefinition(id) != null || RelaySkinSync.canRenderSkin(id, true);
   }

   /** The skin to draw instead of the one PortalMod would pick, or null. */
   public static String getSkinInstead(ItemStack gun) {
      String locked = getLockedSkin(gun);
      return locked != null ? locked : skin;
   }

   public static int getTintInstead(ItemStack gun, String used) {
      return !ClientSkinManager.getInstance().isSkinTintable(used) ? 0 : used.equals(SkinLock.get(gun)) ? SkinLock.getTint(gun) : tint;
   }

   /** What the gun that is being drawn is doing, or null for guns that somebody holds. */
   public static GunState getState() {
      return state;
   }

   // ------------------------------------------------------------------ guns nobody holds

   private static GunState stateOf(Object place) {
      return STATES.computeIfAbsent(place, key -> new GunState());
   }

   public static void shoot(Object place, ItemStack gun, boolean left) {
      stateOf(place).start(left ? GunAction.SHOOT_PRIMARY : GunAction.SHOOT_SECONDARY, PortalGun.getUUID(gun).orElse(null), System.currentTimeMillis());
   }

   /** Players nearby did not fire the shots of a stand. */
   public static boolean isStand(double x, double y, double z) {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.level != null && minecraft.level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof GunStandBlock;
   }

   /**
    * Draws a gun with its middle at the current place.
    *
    * @param place what the gun belongs to, so that every gun has its own animations
    */
   public static void draw(Object place, ItemStack gun, String skinId, int color, float yaw, float pitch, float roll, float size, MatrixStack matrices, IRenderTypeBuffer buffers, int light) {
      if (!(gun.getItem() instanceof PortalGun)) {
         return;
      }

      UUID ownerBefore = PortalGunISTER.renderingPortalGunOwner;
      matrices.pushPose();

      try {
         PortalGunISTER.renderingPortalGunOwner = NOBODY;
         state = stateOf(place);
         skin = SkinLock.isValid(skinId) && canShow(skinId) ? skinId : "default";
         tint = color;
         // The barrel of a gun points north when nothing is turned.
         matrices.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw));
         matrices.mulPose(Vector3f.XP.rotationDegrees(-pitch));
         matrices.mulPose(Vector3f.ZP.rotationDegrees(roll));
         matrices.scale(SIZE * size, SIZE * size, SIZE * size);
         matrices.translate(0.0, -0.15, 0.0);
         gun.getItem().getItemStackTileEntityRenderer().renderByItem(gun, TransformType.NONE, matrices, buffers, light, OverlayTexture.NO_OVERLAY);
      } finally {
         PortalGunISTER.renderingPortalGunOwner = ownerBefore;
         state = null;
         skin = null;
         tint = 0;
         matrices.popPose();
      }
   }
}
