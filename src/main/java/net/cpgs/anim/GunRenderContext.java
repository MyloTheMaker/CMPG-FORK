package net.cpgs.anim;

import net.cpgs.more.client.ShownGuns;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.cpgs.light.GunLights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.portalmod.client.animation.Animation;
import net.portalmod.common.sorted.portalgun.PortalGun;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.core.init.AnimationInit;
import net.portalmod.core.util.Colour;

/** Knows which gun PortalMod is drawing at the moment, and whose it is. Render thread only. */
public final class GunRenderContext {
   private static GunState state;
   private static UUID gun;
   /** Whose toggles to show, null for the player at this computer. */
   private static UUID owner;
   private static int lastPortal;
   private static boolean firstPerson;
   /** Set while a gun is drawn in first person, to leave out PortalMod's own motions the gun replaces. */
   private static Map<GunAction, GunAnimation> firstPersonAnimations;

   private GunRenderContext() {
   }

   public static void begin(ItemStack stack, TransformType type, Map<GunAction, GunAnimation> animations) {
      end();
      gun = PortalGun.getUUID(stack).orElse(null);
      lastPortal = stack.hasTag() ? stack.getTag().getInt("LastPortal") : 0;
      if (ShownGuns.getDrawn() != null) {
         state = ShownGuns.getDrawn().state;
         owner = ShownGuns.getDrawn().id;
         return;
      }

      switch (type) {
         case FIRST_PERSON_LEFT_HAND:
         case FIRST_PERSON_RIGHT_HAND:
            firstPerson = true;
            firstPersonAnimations = animations;
         case THIRD_PERSON_LEFT_HAND:
         case THIRD_PERSON_RIGHT_HAND:
            // No owner in third person means that a mob or an armor stand holds the gun.
            if (firstPerson || PortalGunISTER.renderingPortalGunOwner != null) {
               state = GunStateTracker.get(PortalGunISTER.renderingPortalGunOwner);
               PlayerEntity local = Minecraft.getInstance().player;
               if (!firstPerson && (local == null || !local.getUUID().equals(PortalGunISTER.renderingPortalGunOwner))) {
                  owner = PortalGunISTER.renderingPortalGunOwner;
               }
            }

            break;
         default:
      }
   }

   public static void end() {
      state = null;
      gun = null;
      owner = null;
      lastPortal = 0;
      firstPerson = false;
      firstPersonAnimations = null;
   }

   /** Whether somebody holds the gun, or it is on a stand or on the ground. Not for pictures of guns in menus. */
   public static boolean isInUse() {
      return state != null;
   }

   /** Null for the player at this computer. */
   public static UUID getOwner() {
      return owner;
   }

   public static boolean isFirstPerson() {
      return firstPerson;
   }

   /** The light of a gun has the colour of its portal. */
   public static void showPortalColor(Colour color) {
      if (state != null && color != null) {
         GunLights.setPortalColor(owner, color);
      }
   }

   public static GunPose getPose(Map<GunAction, GunAnimation> animations, List<GunToggle> toggles, String skin) {
      if (animations.isEmpty() && toggles.isEmpty()) {
         return null;
      }

      long now = System.currentTimeMillis();
      GunPose pose = new GunPose();
      GunInputs.show(state == null ? null : GunStateTracker.getInputs(owner), Minecraft.getInstance().getFrameTime(), firstPerson, toggles, skin, owner, now);
      GunState.addOverlays(pose, animations, lastPortal, now);
      if (state != null) {
         state.addTo(pose, animations, gun, firstPerson, now);
      }

      GunToggles.addTo(pose, toggles, skin, owner, now);
      return pose;
   }

   /** PortalMod shakes the whole gun in first person. That is left out for actions the custom gun animates itself. */
   public static double computeBodyMotion(Animation animation, long time) {
      if (firstPersonAnimations != null) {
         boolean replaced = false;
         if (animation == AnimationInit.RECOIL_X || animation == AnimationInit.RECOIL_Y) {
            GunAction shot = state != null && state.getAction() != null && state.getAction().isShot() ? state.getAction() : GunAction.SHOOT;
            replaced = shot.in(firstPersonAnimations) != null;
         } else if (animation == AnimationInit.FIZZLE_BODY) {
            replaced = firstPersonAnimations.containsKey(GunAction.FIZZLE);
         } else if (animation == AnimationInit.LIFT) {
            replaced = firstPersonAnimations.containsKey(GunAction.LIFT) || firstPersonAnimations.containsKey(GunAction.HOLD);
         }

         if (replaced) {
            return 0.0;
         }
      }

      return animation.compute(time);
   }
}
