package net.cpgs.more.client;

import net.cpgs.anim.GunSliders;
import net.cpgs.anim.GunToggles;
import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunEffectPlayer;
import net.cpgs.more.GunLook;
import net.cpgs.more.GunStandBlock;
import net.cpgs.more.GunStandTile;
import net.cpgs.more.PlacedGunEntity;
import net.cpgs.more.SkinLock;
import net.cpgs.relay.RelaySkinSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3f;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/** Decides which skin a gun shows, and draws guns that nobody holds. Render thread only. */
public final class ShownGuns {
   private static final double VISIBLE = 72.0;
   private static List<ShownGun> near = Collections.emptyList();
   private static long lastTick;
   private static ShownGun drawn;

   private ShownGuns() {
   }

   // ------------------------------------------------------------------ skins

   /** The skin a player's gun shows: the one locked to the gun, or else the one the player selected. */
   public static String getSkin(PlayerEntity player, boolean local) {
      GunLook locked = player == null ? null : getLockedLook(heldGun(player));
      return locked != null ? locked.skin : ClientSkinManager.getInstance().getSelectedSkinForPlayer(local ? null : player.getUUID());
   }

   public static String getOwnSkin() {
      return getSkin(Minecraft.getInstance().player, true);
   }

   private static ItemStack heldGun(PlayerEntity player) {
      ItemStack main = player.getMainHandItem();
      return main.getItem() instanceof PortalGun ? main : player.getOffhandItem();
   }

   /** Null when there is none, or when this computer does not have that skin. */
   public static GunLook getLockedLook(ItemStack gun) {
      GunLook locked = SkinLock.getLook(gun);
      return locked != null && canShow(locked.skin) ? locked : null;
   }

   static boolean canShow(String id) {
      return ClientSkinManager.getInstance().getSkinDefinition(id) != null || RelaySkinSync.canRenderSkin(id, true);
   }

   /** The skin to draw instead of the one PortalMod would pick, or null. */
   public static String getSkinInstead(ItemStack gun) {
      if (drawn != null) {
         return drawn.skin;
      }

      GunLook locked = getLockedLook(gun);
      return locked == null ? null : locked.skin;
   }

   public static int getTintInstead(ItemStack gun, String used) {
      if (!ClientSkinManager.getInstance().isSkinTintable(used)) {
         return 0;
      }

      GunLook locked = drawn != null ? null : SkinLock.getLook(gun);
      return drawn != null ? drawn.tint : locked == null ? 0 : locked.tint;
   }

   // ------------------------------------------------------------------ guns nobody holds

   /** The gun that is being drawn, or null for guns that somebody holds. */
   public static ShownGun getDrawn() {
      return drawn;
   }

   /** All guns on stands and on the ground that are close enough to be seen. */
   public static List<ShownGun> getNear() {
      return near;
   }

   public static void tick(Minecraft minecraft, long now) {
      List<ShownGun> found = new ArrayList<>();
      if (minecraft.level != null && minecraft.player != null) {
         for (TileEntity tile : minecraft.level.blockEntityList) {
            if (tile instanceof GunStandTile && !tile.isRemoved() && !((GunStandTile)tile).getGun().isEmpty() && ((GunStandTile)tile).getGunPosition().distanceTo(minecraft.player.position()) < VISIBLE) {
               found.add(ShownGun.of((GunStandTile)tile, 1.0F));
            }
         }

         for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof PlacedGunEntity && !((PlacedGunEntity)entity).getGun().isEmpty() && entity.distanceTo(minecraft.player) < (float)VISIBLE) {
               found.add(ShownGun.of((PlacedGunEntity)entity));
            }
         }

         for (PlayerEntity player : minecraft.level.players()) {
            GunLook locked = player == minecraft.player ? null : getLockedLook(heldGun(player));
            if (locked != null) {
               GunToggles.onRemote(player.getUUID(), locked.skin, locked.toggles);
               GunSliders.onRemote(player.getUUID(), locked.skin, locked.sliders);
            }
         }

         if (lastTick != 0L) {
            for (ShownGun gun : found) {
               GunEffectPlayer.tick(gun, minecraft.level, lastTick, now);
            }
         }
      }

      near = found;
      lastTick = now;
   }

   public static void shoot(Object place, ItemStack gun, boolean left) {
      ShownGun.stateOf(place).start(left ? GunAction.SHOOT_PRIMARY : GunAction.SHOOT_SECONDARY, PortalGun.getUUID(gun).orElse(null), System.currentTimeMillis());
   }

   /** Players nearby did not fire the shots of a stand. */
   public static boolean isStand(double x, double y, double z) {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.level != null && minecraft.level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof GunStandBlock;
   }

   /** Draws a gun with its middle at the current place. */
   public static void draw(ShownGun gun, MatrixStack matrices, IRenderTypeBuffer buffers, int light) {
      if (!(gun.gun.getItem() instanceof PortalGun)) {
         return;
      }

      UUID ownerBefore = PortalGunISTER.renderingPortalGunOwner;
      matrices.pushPose();

      try {
         PortalGunISTER.renderingPortalGunOwner = gun.id;
         drawn = gun;
         // The barrel of a gun points north when nothing is turned.
         matrices.mulPose(Vector3f.YP.rotationDegrees(180.0F - gun.yaw));
         matrices.mulPose(Vector3f.XP.rotationDegrees(-gun.pitch));
         matrices.mulPose(Vector3f.ZP.rotationDegrees(gun.roll));
         matrices.scale(ShownGun.SCALE * gun.size, ShownGun.SCALE * gun.size, ShownGun.SCALE * gun.size);
         matrices.translate(0.0, -ShownGun.MIDDLE, 0.0);
         gun.gun.getItem().getItemStackTileEntityRenderer().renderByItem(gun.gun, TransformType.NONE, matrices, buffers, light, OverlayTexture.NO_OVERLAY);
      } finally {
         PortalGunISTER.renderingPortalGunOwner = ownerBefore;
         drawn = null;
         matrices.popPose();
      }
   }
}
