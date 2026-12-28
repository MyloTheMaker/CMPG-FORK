package net.cpgs.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.cpgs.anim.GunPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.PlayerRenderer;
import net.minecraft.client.renderer.entity.model.PlayerModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector4f;
import net.portalmod.core.util.Colour;

/** Draws what {@link SpecialPart} describes: halos, beams and the player's hands. */
final class SpecialRenderer {
   private static final int SIZE = 64;
   private static final int BEAM_STEPS = 8;
   /** Blockbench pixels for one pixel of the player's skin. */
   private static final float HAND_SCALE = 1.25F;
   private static ResourceLocation halo;
   private static ResourceLocation beam;

   private SpecialRenderer() {
   }

   /** Puts a point of the model where it is drawn, in blocks. */
   interface Placer {
      float[] place(float[] point);
   }

   // ------------------------------------------------------------------ light you can see

   static void renderHalo(SpecialPart part, GunPose pose, Placer placer, MatrixStack stack, IRenderTypeBuffer buffers, Colour portal, boolean preview) {
      float strength = part.getStrength(pose);
      if (strength < 0.01F || part.amount == 0) {
         return;
      }

      Matrix4f matrix = stack.last().pose();
      float[] middle = part.getPosition(pose);
      Vector4f at = view(matrix, placer.place(middle));
      float radius = distance(at, view(matrix, placer.place(new float[]{middle[0], middle[1] + (float)part.amount * 0.5F, middle[2]}))) * strength;
      // A bit closer to the viewer, so that the part it surrounds does not cut it in half.
      float z = at.z() + radius * 0.6F;
      int[] color = color(part, portal, pose);
      int alpha = (int)(200.0F * strength);
      IVertexBuilder builder = buffers.getBuffer(GlowRenderType.additive(halo()));
      vertex(builder, at.x() - radius, at.y() - radius, z, color, alpha, 0.0F, 1.0F);
      vertex(builder, at.x() + radius, at.y() - radius, z, color, alpha, 1.0F, 1.0F);
      vertex(builder, at.x() + radius, at.y() + radius, z, color, alpha, 1.0F, 0.0F);
      vertex(builder, at.x() - radius, at.y() + radius, z, color, alpha, 0.0F, 0.0F);
   }

   static void renderBeam(SpecialPart part, GunPose pose, Placer placer, MatrixStack stack, IRenderTypeBuffer buffers, Colour portal) {
      float strength = part.getStrength(pose);
      if (strength < 0.01F || part.amount == 0) {
         return;
      }

      Matrix4f matrix = stack.last().pose();
      float[] end = new float[]{part.origin[0], part.origin[1], part.origin[2] - (float)part.amount};
      Vector4f from = view(matrix, placer.place(part.getPosition(pose)));
      Vector4f to = view(matrix, placer.place(CustomPortalGunModel.applyGroupTransforms(end, part.chain, pose)));
      float[] axis = new float[]{to.x() - from.x(), to.y() - from.y(), to.z() - from.z()};
      float length = (float)Math.sqrt((double)(axis[0] * axis[0] + axis[1] * axis[1] + axis[2] * axis[2]));
      // One flat strip that turns around the beam towards the viewer looks like a cone from everywhere.
      float[] eye = new float[]{from.x() + axis[0] * 0.3F, from.y() + axis[1] * 0.3F, from.z() + axis[2] * 0.3F};
      float[] side = new float[]{axis[1] * eye[2] - axis[2] * eye[1], axis[2] * eye[0] - axis[0] * eye[2], axis[0] * eye[1] - axis[1] * eye[0]};
      float size = (float)Math.sqrt((double)(side[0] * side[0] + side[1] * side[1] + side[2] * side[2]));
      if (length < 1.0E-4F || size < 1.0E-6F) {
         return;
      }

      int[] color = color(part, portal, pose);
      int alpha = (int)(150.0F * strength);
      IVertexBuilder builder = buffers.getBuffer(GlowRenderType.additive(beam()));

      for (int step = 0; step < BEAM_STEPS; step++) {
         float a = (float)step / (float)BEAM_STEPS;
         float b = (float)(step + 1) / (float)BEAM_STEPS;
         float wide = length * (0.03F + 0.2F * a) / size;
         float wider = length * (0.03F + 0.2F * b) / size;
         vertex(builder, from.x() + axis[0] * a - side[0] * wide, from.y() + axis[1] * a - side[1] * wide, from.z() + axis[2] * a - side[2] * wide, color, alpha, 0.0F, along(a));
         vertex(builder, from.x() + axis[0] * a + side[0] * wide, from.y() + axis[1] * a + side[1] * wide, from.z() + axis[2] * a + side[2] * wide, color, alpha, 1.0F, along(a));
         vertex(builder, from.x() + axis[0] * b + side[0] * wider, from.y() + axis[1] * b + side[1] * wider, from.z() + axis[2] * b + side[2] * wider, color, alpha, 1.0F, along(b));
         vertex(builder, from.x() + axis[0] * b - side[0] * wider, from.y() + axis[1] * b - side[1] * wider, from.z() + axis[2] * b - side[2] * wider, color, alpha, 0.0F, along(b));
      }
   }

   /** Stays inside the texture, which would otherwise start again at its bright end. */
   private static float along(float step) {
      return 0.012F + step * 0.976F;
   }

   private static void vertex(IVertexBuilder builder, float x, float y, float z, int[] color, int alpha, float u, float v) {
      builder.vertex((double)x, (double)y, (double)z)
         .color(color[0], color[1], color[2], alpha)
         .uv(u, v)
         .overlayCoords(OverlayTexture.NO_OVERLAY)
         .uv2(LightTexture.pack(15, 15))
         .normal(0.0F, 1.0F, 0.0F)
         .endVertex();
   }

   private static int[] color(SpecialPart part, Colour portal, GunPose pose) {
      int color = part.color >= 0 ? part.color : portal == null ? 16777215 : portal.getIntR() << 16 | portal.getIntG() << 8 | portal.getIntB();
      color = part.paint(color, pose);
      return new int[]{color >> 16 & 255, color >> 8 & 255, color & 255};
   }

   private static Vector4f view(Matrix4f matrix, float[] point) {
      Vector4f result = new Vector4f(point[0], point[1], point[2], 1.0F);
      result.transform(matrix);
      return result;
   }

   private static float distance(Vector4f a, Vector4f b) {
      float x = a.x() - b.x();
      float y = a.y() - b.y();
      float z = a.z() - b.z();
      return (float)Math.sqrt((double)(x * x + y * y + z * z));
   }

   private static ResourceLocation halo() {
      if (halo == null) {
         halo = texture("halo", (x, y) -> {
            double left = Math.max(0.0, 1.0 - Math.hypot(x, y));
            return left * left * 0.65 + Math.pow(left, 6.0) * 0.35;
         });
      }

      return halo;
   }

   private static ResourceLocation beam() {
      if (beam == null) {
         beam = texture("beam", (x, y) -> Math.pow(Math.max(0.0, 1.0 - Math.abs(x)), 1.6) * Math.pow((1.0 - y) * 0.5, 1.4));
      }

      return beam;
   }

   private interface Shape {
      /** @return how bright the texture is there. Both coordinates go from -1 to 1. */
      double at(double x, double y);
   }

   private static ResourceLocation texture(String name, Shape shape) {
      NativeImage image = new NativeImage(SIZE, SIZE, true);

      for (int y = 0; y < SIZE; y++) {
         for (int x = 0; x < SIZE; x++) {
            double bright = shape.at(((double)x + 0.5) / 32.0 - 1.0, ((double)y + 0.5) / 32.0 - 1.0);
            image.setPixelRGBA(x, y, (int)(Math.max(0.0, Math.min(1.0, bright)) * 255.0) << 24 | 16777215);
         }
      }

      DynamicTexture texture = new DynamicTexture(image);
      texture.setFilter(true, false);
      ResourceLocation location = new ResourceLocation("customizableportalgunskins", "special/" + name);
      Minecraft.getInstance().getTextureManager().register(location, texture);
      return location;
   }

   // ------------------------------------------------------------------ hands

   /** The arm points along the group's -Z with the thumb side up, and the pivot is the middle of the fist. */
   static void renderHand(SpecialPart part, GunPose pose, Placer placer, MatrixStack stack, IRenderTypeBuffer buffers, int light) {
      GunPose.Bone bone = pose == null ? null : pose.get(part.getUuid());
      AbstractClientPlayerEntity player = Minecraft.getInstance().player;
      float strength = part.getStrength(pose);
      if (bone == null || bone.presence < 0.02F || strength < 0.02F || player == null || player.isInvisible()) {
         return;
      }

      boolean right = part.kind == SpecialPart.Kind.HAND_RIGHT;
      PlayerRenderer renderer = (PlayerRenderer)(Object)Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
      PlayerModel<AbstractClientPlayerEntity> model = renderer.getModel();
      ModelRenderer arm = right ? model.rightArm : model.leftArm;
      ModelRenderer sleeve = right ? model.rightSleeve : model.leftSleeve;
      boolean slim = "slim".equals(player.getModelName());
      float middle = right ? (slim ? -0.5F : -1.0F) : slim ? 0.5F : 1.0F;
      // Slides out of view while the game fades to an animation without hands.
      float away = 1.0F - Math.min(1.0F, bone.presence);
      float[] zero = corner(part, pose, placer, 0.0F, 0.0F, 0.0F, away);
      float[] x = corner(part, pose, placer, -HAND_SCALE, 0.0F, 0.0F, away);
      float[] y = corner(part, pose, placer, 0.0F, 0.0F, -HAND_SCALE, away);
      float[] z = corner(part, pose, placer, 0.0F, -HAND_SCALE, 0.0F, away);
      float[] m = new float[16];

      for (int row = 0; row < 3; row++) {
         // The game's models are measured in blocks, of 16 pixels.
         m[row * 4] = (x[row] - zero[row]) * 16.0F;
         m[row * 4 + 1] = (y[row] - zero[row]) * 16.0F;
         m[row * 4 + 2] = (z[row] - zero[row]) * 16.0F;
         m[row * 4 + 3] = zero[row];
      }

      m[15] = 1.0F;
      float size = (float)Math.sqrt((double)(m[0] * m[0] + m[4] * m[4] + m[8] * m[8]));
      if (size < 1.0E-4F) {
         return;
      }

      stack.pushPose();
      stack.last().pose().multiply(new Matrix4f(m));
      float[] turn = m.clone();

      for (int i = 0; i < 11; i++) {
         turn[i] = i % 4 == 3 ? 0.0F : turn[i] / size;
      }

      turn[3] = turn[7] = turn[11] = 0.0F;
      stack.last().normal().mul(new net.minecraft.util.math.vector.Matrix3f(new Matrix4f(turn)));
      stack.translate((double)(-middle / 16.0F), -8.0 / 16.0, 0.0);
      draw(arm, stack, buffers.getBuffer(RenderType.entityCutoutNoCull(player.getSkinTextureLocation())), light);
      if (player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
         draw(sleeve, stack, buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())), light);
      }

      stack.popPose();
   }

   private static float[] corner(SpecialPart part, GunPose pose, Placer placer, float x, float y, float z, float away) {
      float[] point = CustomPortalGunModel.applyGroupTransforms(new float[]{part.origin[0] + x, part.origin[1] + y, part.origin[2] + z}, part.chain, pose);
      point[1] -= away * 14.0F;
      point[2] += away * 16.0F;
      return placer.place(point);
   }

   /** The arm of the model that also draws the player in the world, so everything is put back afterwards. */
   private static void draw(ModelRenderer part, MatrixStack stack, IVertexBuilder builder, int light) {
      float[] old = new float[]{part.x, part.y, part.z, part.xRot, part.yRot, part.zRot};
      boolean visible = part.visible;
      part.x = part.y = part.z = part.xRot = part.yRot = part.zRot = 0.0F;
      part.visible = true;
      part.render(stack, builder, light, OverlayTexture.NO_OVERLAY);
      part.x = old[0];
      part.y = old[1];
      part.z = old[2];
      part.xRot = old[3];
      part.yRot = old[4];
      part.zRot = old[5];
      part.visible = visible;
   }
}
