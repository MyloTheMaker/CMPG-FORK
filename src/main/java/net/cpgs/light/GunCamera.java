package net.cpgs.light;

import java.util.List;
import net.cpgs.anim.GunPose;
import net.cpgs.anim.GunStateTracker;
import net.cpgs.model.CustomModelManager;
import net.cpgs.model.SpecialPart;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;

/** Lets a group called "camera" shake or tilt the view of the player who holds the gun. Aiming is not affected. */
@Mod.EventBusSubscriber(modid = "customizableportalgunskins", value = Dist.CLIENT)
public final class GunCamera {
   private static final float LIMIT = 20.0F;

   private GunCamera() {
   }

   @SubscribeEvent
   public static void onCamera(EntityViewRenderEvent.CameraSetup event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null
         || minecraft.getCameraEntity() != minecraft.player
         || !minecraft.options.getCameraType().isFirstPerson()
         || !GunStateTracker.isHoldingGun(minecraft.player)) {
         return;
      }

      String skin = ClientSkinManager.getInstance().getSelectedSkinForPlayer(null);
      List<SpecialPart> parts = CustomModelManager.getSpecialParts(skin);

      for (SpecialPart part : parts) {
         if (part.kind == SpecialPart.Kind.CAMERA) {
            GunPose.Bone bone = GunStateTracker.getPose(minecraft.player, true, skin, System.currentTimeMillis()).get(part.getUuid());
            if (bone != null) {
               // Follows the game's own setting for people who get sick from distorted views.
               float amount = minecraft.options.screenEffectScale;
               event.setPitch(event.getPitch() - limit(bone.rotation[0]) * amount);
               event.setYaw(event.getYaw() - limit(bone.rotation[1]) * amount);
               event.setRoll(event.getRoll() - limit(bone.rotation[2]) * amount);
            }

            return;
         }
      }
   }

   private static float limit(float degrees) {
      return MathHelper.clamp(degrees, -LIMIT, LIMIT);
   }
}
