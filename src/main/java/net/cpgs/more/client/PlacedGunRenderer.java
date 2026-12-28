package net.cpgs.more.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.cpgs.more.PlacedGunEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.util.ResourceLocation;

public class PlacedGunRenderer extends EntityRenderer<PlacedGunEntity> {
   public PlacedGunRenderer(EntityRendererManager manager) {
      super(manager);
   }

   @Override
   public void render(PlacedGunEntity gun, float yaw, float partialTicks, MatrixStack matrices, IRenderTypeBuffer buffers, int light) {
      matrices.pushPose();
      matrices.translate(0.0, (double)(PlacedGunEntity.HEIGHT * gun.getSize() / 2.0F), 0.0);
      ShownGuns.draw(gun, gun.getGun(), gun.getSkin(), gun.getTint(), gun.getYaw(), gun.getPitch(), gun.getRoll(), gun.getSize(), matrices, buffers, light);
      matrices.popPose();
      super.render(gun, yaw, partialTicks, matrices, buffers, light);
   }

   @Override
   public ResourceLocation getTextureLocation(PlacedGunEntity gun) {
      return AtlasTexture.LOCATION_BLOCKS;
   }
}
