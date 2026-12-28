package net.cpgs.more.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.cpgs.more.GunStandTile;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;

public class GunStandRenderer extends TileEntityRenderer<GunStandTile> {
   public GunStandRenderer(TileEntityRendererDispatcher dispatcher) {
      super(dispatcher);
   }

   @Override
   public void render(GunStandTile stand, float partialTicks, MatrixStack matrices, IRenderTypeBuffer buffers, int light, int overlay) {
      if (stand.getGun().isEmpty() || stand.getLevel() == null) {
         return;
      }

      matrices.pushPose();
      matrices.translate(0.5, 1.0 + (double)stand.getHeight(), 0.5);
      int above = WorldRenderer.getLightColor(stand.getLevel(), stand.getBlockPos().above());
      ShownGuns.draw(stand, stand.getGun(), stand.getSkin(), stand.getTint(), stand.getShownYaw(partialTicks), stand.getPitch(), 0.0F, stand.getSize(), matrices, buffers, above);
      matrices.popPose();
   }
}
