package net.cpgs.mixin;

import net.portalmod.client.animation.PortalGunAnimatedTexture;
import net.portalmod.core.util.Colour;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Unique;
import net.cpgs.more.client.ShownGuns;
import com.mojang.blaze3d.matrix.MatrixStack;
import java.util.UUID;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunRenderContext;
import net.cpgs.anim.GunStateTracker;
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
@Mixin(value = {PortalGunISTER.class}, remap = false, priority = 900)
public abstract class PortalGunAnimationMixin {
   /** A skin that is not the owner's: locked to the gun, or of a gun on a stand or on the ground. */
   @Unique
   private static String cpgs$skin;
   @Unique
   private static int cpgs$tint;

   // Not at the calls that look up the skin and the tint, because ApertureProps replaces those. This is after both.
   @ModifyArg(
      method = {"func_239207_a_"},
      at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/portalgun/PortalGunISTER;renderGun(Lcom/mojang/blaze3d/matrix/MatrixStack;Ljava/util/UUID;Lnet/portalmod/common/sorted/portalgun/PortalGunModel;Lnet/minecraft/client/renderer/IRenderTypeBuffer;Lnet/portalmod/client/animation/PortalGunAnimatedTexture;Lnet/portalmod/core/util/Colour;Lnet/portalmod/core/util/Colour;Lnet/portalmod/core/util/Colour;ZZII)V"),
      index = 4
   )
   private PortalGunAnimatedTexture cpgs$useOtherSkin(PortalGunAnimatedTexture texture) {
      return cpgs$skin != null ? ClientSkinManager.getInstance().getSkinTexture(cpgs$skin) : texture;
   }

   @ModifyArg(
      method = {"func_239207_a_"},
      at = @At(value = "INVOKE", target = "Lnet/portalmod/common/sorted/portalgun/PortalGunISTER;renderGun(Lcom/mojang/blaze3d/matrix/MatrixStack;Ljava/util/UUID;Lnet/portalmod/common/sorted/portalgun/PortalGunModel;Lnet/minecraft/client/renderer/IRenderTypeBuffer;Lnet/portalmod/client/animation/PortalGunAnimatedTexture;Lnet/portalmod/core/util/Colour;Lnet/portalmod/core/util/Colour;Lnet/portalmod/core/util/Colour;ZZII)V"),
      index = 7
   )
   private Colour cpgs$useOtherTint(Colour color) {
      return cpgs$skin == null ? color : cpgs$tint == 0 ? Colour.WHITE : new Colour(cpgs$tint).opaque();
   }

   @Inject(method = {"startShootAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startShoot(UUID gun, CallbackInfo info) {
      GunStateTracker.onLocalAction(GunAction.SHOOT, gun);
   }

   @Inject(method = {"startFizzleAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startFizzle(CallbackInfo info) {
      GunStateTracker.onLocalAction(GunAction.FIZZLE, null);
   }

   @Inject(method = {"startLiftAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startLift(UUID gun, CallbackInfo info) {
      GunStateTracker.onLocalAction(GunAction.LIFT, gun);
   }

   @Inject(method = {"stopLiftAnimation"}, at = {@At("HEAD")})
   private static void cpgs$startDrop(UUID gun, CallbackInfo info) {
      GunStateTracker.onLocalAction(GunAction.DROP, gun);
   }

   @Inject(method = {"func_239207_a_"}, at = {@At("HEAD")})
   private void cpgs$beginGun(ItemStack stack, TransformType type, MatrixStack matrix, IRenderTypeBuffer buffer, int light, int overlay, CallbackInfo info) {
      cpgs$skin = ShownGuns.getSkinInstead(stack);
      cpgs$tint = cpgs$skin == null ? 0 : ShownGuns.getTintInstead(stack, cpgs$skin);
      String skin = cpgs$skin != null ? cpgs$skin : ClientSkinManager.getInstance().getSelectedSkinForPlayer(PortalGunISTER.renderingPortalGunOwner);
      GunRenderContext.begin(stack, type, CustomModelManager.getAnimations(skin));
   }

   @Inject(method = {"func_239207_a_"}, at = {@At("RETURN")})
   private void cpgs$endGun(ItemStack stack, TransformType type, MatrixStack matrix, IRenderTypeBuffer buffer, int light, int overlay, CallbackInfo info) {
      GunRenderContext.end();
   }

   @Redirect(
      require = 0,
      method = {"func_239207_a_"},
      at = @At(value = "INVOKE", target = "Lnet/portalmod/client/animation/Animation;compute(J)D")
   )
   private double cpgs$computeBodyMotion(Animation animation, long time) {
      return GunRenderContext.computeBodyMotion(animation, time);
   }
}
