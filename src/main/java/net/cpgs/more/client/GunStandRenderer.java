package net.cpgs.more.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.cpgs.light.GunLights;
import net.cpgs.model.CustomModelManager;
import net.cpgs.more.GunStandBlock;
import net.cpgs.more.GunStandTile;
import net.minecraft.block.BlockState;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;

/** Two pistons that slide out of each other, and on them a head that turns, tilts and holds the gun with two claws. */
public class GunStandRenderer extends TileEntityRenderer<GunStandTile> {
   private static final float FLOOR = -0.99F;

   public GunStandRenderer(TileEntityRendererDispatcher dispatcher) {
      super(dispatcher);
   }

   @Override
   public void render(GunStandTile stand, float partialTicks, MatrixStack matrices, IRenderTypeBuffer buffers, int light, int overlay) {
      BlockState state = stand.getBlockState();
      if (stand.getLevel() == null || !(state.getBlock() instanceof GunStandBlock)) {
         return;
      }

      boolean powered = state.getValue(GunStandBlock.POWERED);
      light = GunLights.brighten(stand.getBlockPos(), light);
      StandModel model = StandModel.get(((GunStandBlock)state.getBlock()).look);
      IVertexBuilder buffer = buffers.getBuffer(RenderType.entityCutout(model.texture));
      float rise = stand.getRise(partialTicks);
      float yaw = stand.getShownYaw(partialTicks);
      model.draw("base", matrices, buffer, light, powered, FLOOR);
      // The lower piston goes first, and the upper one does the rest.
      float lower = Math.min(rise, GunStandTile.LOWER_PISTON);
      matrices.pushPose();
      matrices.translate(0.0, (double)(lower / 16.0F), 0.0);
      model.draw("lower", matrices, buffer, light, powered, FLOOR - lower);
      matrices.popPose();
      matrices.pushPose();
      matrices.translate(0.5, (double)(rise / 16.0F), 0.5);
      matrices.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw));
      matrices.pushPose();
      matrices.translate(-0.5, 0.0, -0.5);
      model.draw("upper", matrices, buffer, light, powered, FLOOR - rise);
      matrices.popPose();
      float pivot = GunStandTile.PIVOT / 16.0F;
      matrices.translate(0.0, (double)pivot, 0.0);
      matrices.mulPose(Vector3f.XP.rotationDegrees(-stand.getShownPitch(partialTicks)));
      // The screen is below the back of the gun, for the person behind it.
      matrices.mulPose(Vector3f.YP.rotationDegrees(180.0F));
      matrices.scale(stand.getSize(), stand.getSize(), stand.getSize());
      matrices.translate(-0.5, (double)(-pivot), -0.5);
      model.draw("top", matrices, buffer, light, powered, -99.0F);
      ShownGun gun = stand.getGun().isEmpty() ? null : ShownGun.of(stand, partialTicks);
      // Claws are 4 pixels from the middle. They come closer to narrow guns.
      float grip = 0.0F;
      if (gun != null) {
         float[] half = CustomModelManager.getHalfSize(gun.skin);
         double[] turn = stand.getTurnInClaws();
         double wide = Double.MAX_VALUE;

         // How wide the gun is where the claws are.
         for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(turn[axis]) > 0.01) {
               wide = Math.min(wide, (double)half[axis] / Math.abs(turn[axis]));
            }
         }

         grip = MathHelper.clamp(MathHelper.clamp((float)wide * ShownGun.SCALE * 16.0F - 4.0F, -2.5F, 1.4F) + stand.getClaws(), -3.5F, 5.0F);
      }

      grip *= stand.getGrip(partialTicks);
      claw(model, "left", -1.0F, grip, stand.getOpening(partialTicks), matrices, buffer, light, powered);
      claw(model, "right", 1.0F, grip, stand.getOpening(partialTicks), matrices, buffer, light, powered);
      matrices.popPose();
      if (gun != null) {
         Vector3d center = gun.center.subtract(Vector3d.atLowerCornerOf(stand.getBlockPos()));
         matrices.pushPose();
         matrices.translate(center.x, center.y, center.z);
         ShownGuns.draw(gun, matrices, buffers, GunLights.brighten(stand.getBlockPos().above(), WorldRenderer.getLightColor(stand.getLevel(), stand.getBlockPos().above())));
         matrices.popPose();
      }
   }

   private static void claw(StandModel model, String part, float side, float slide, float opening, MatrixStack matrices, IVertexBuilder buffer, int light, boolean powered) {
      matrices.pushPose();
      double x = 0.5 + (double)side * 1.5 / 16.0;
      matrices.translate(x + (double)(side * slide) / 16.0, 5.5 / 16.0, 0.5);
      matrices.mulPose(Vector3f.ZP.rotationDegrees(-side * opening));
      matrices.translate(-x, -5.5 / 16.0, -0.5);
      model.draw(part, matrices, buffer, light, powered, -99.0F);
      matrices.popPose();
   }
}
