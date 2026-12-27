package net.cpgs.mixin;

import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.UUID;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunAnimationState;
import net.cpgs.model.CustomModelManager;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.ItemStack;
import net.portalmod.client.animation.Animation;
import net.portalmod.common.sorted.portalgun.PortalGunISTER;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells custom guns when PortalMod starts one of its portal gun animations. */
@Mixin(value = {PortalGunISTER.class}, remap = false)
public abstract class PortalGunAnimationMixin {
   @Inject(method = {"startShootAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startShoot(UUID gun, CallbackInfo info) {
      GunAnimationState.start(gun, GunAction.SHOOT);
   }

   @Inject(method = {"startFizzleAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startFizzle(CallbackInfo info) {
      GunAnimationState.start(null, GunAction.FIZZLE);
   }

   @Inject(method = {"startLiftAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startLift(UUID gun, CallbackInfo info) {
      GunAnimationState.start(gun, GunAction.LIFT);
   }

   @Inject(method = {"stopLiftAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startDrop(UUID gun, CallbackInfo info) {
      GunAnimationState.start(gun, GunAction.DROP);
   }

   @Inject(method = {"func_239207_a_"}, at = {@At("HEAD")})
   private void cpgs$beginGun(ItemStack stack, TransformType type, MatrixStack matrix, IRenderTypeBuffer buffer, int light, int overlay, CallbackInfo info) {
      if (type == TransformType.FIRST_PERSON_LEFT_HAND || type == TransformType.FIRST_PERSON_RIGHT_HAND) {
         String skin = ClientSkinManager.getInstance().getSelectedSkinForPlayer(PortalGunISTER.renderingPortalGunOwner);
         GunAnimationState.beginFirstPerson(CustomModelManager.getAnimations(skin));
      }
   }

   @Inject(method = {"func_239207_a_"}, at = {@At("RETURN")})
   private void cpgs$endGun(ItemStack stack, TransformType type, MatrixStack matrix, IRenderTypeBuffer buffer, int light, int overlay, CallbackInfo info) {
      GunAnimationState.endFirstPerson();
   }

   @Redirect(
      method = {"func_239207_a_"},
      at = @At(value = "INVOKE", target = "Lnet/portalmod/client/animation/Animation;compute(J)D")
   )
   private double cpgs$computeBodyMotion(Animation animation, long time) {
      return GunAnimationState.computeBodyMotion(animation, time);
   }
}
