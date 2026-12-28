package net.cpgs.light;

import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.RenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;

/** Draws the faces of a {@link PaintedLight}, each corner as bright as the lamp makes it at this very moment. */
final class LightPainter extends RenderState {
   /** Adds its colour to what is there. Pulled a bit towards the viewer, because the block is in exactly the same place. */
   static final RenderType TYPE = RenderType.create("cpgs_painted_light", DefaultVertexFormats.POSITION_COLOR_TEX, 7, 65536, RenderType.State.builder()
      .setTextureState(new RenderState.TextureState(AtlasTexture.LOCATION_BLOCKS, false, true))
      .setTransparencyState(LIGHTNING_TRANSPARENCY)
      .setAlphaState(NO_ALPHA)
      .setShadeModelState(SMOOTH_SHADE)
      .setLayeringState(POLYGON_OFFSET_LAYERING)
      .setFogState(NO_FOG)
      .setWriteMaskState(COLOR_WRITE)
      .createCompositeState(false));

   private LightPainter() {
      super("cpgs_light", () -> {}, () -> {});
   }

   /**
    * @param eye the viewer
    * @param lamp where the light comes from
    * @param ray for a spotlight the direction it points in, otherwise null
    * @param radius how wide the spot is
    * @param cuts into how many pieces a face is cut, for a rounder light
    * @return how many faces were lit
    */
   static int draw(
      IVertexBuilder builder, Matrix4f matrix, PaintedLight mesh, Vector3d eye, Vector3d lamp, double reach, float strength, int color, Vector3d ray, double radius, int cuts
   ) {
      float red = (float)(color >> 16 & 255) * strength;
      float green = (float)(color >> 8 & 255) * strength;
      float blue = (float)(color & 255) * strength;
      float lampX = (float)(lamp.x - (double)mesh.middle.getX());
      float lampY = (float)(lamp.y - (double)mesh.middle.getY());
      float lampZ = (float)(lamp.z - (double)mesh.middle.getZ());
      float eyeX = (float)((double)mesh.middle.getX() - eye.x);
      float eyeY = (float)((double)mesh.middle.getY() - eye.y);
      float eyeZ = (float)((double)mesh.middle.getZ() - eye.z);
      int row = cuts + 1;
      float[] points = new float[row * row * 6];
      float[] corners = mesh.corners;
      float[] looks = mesh.looks;
      int lit = 0;

      for (int face = 0; face < mesh.faces; face++) {
         int at = face * PaintedLight.FACE;
         int look = face * 6;
         float nx = looks[look + 3];
         float ny = looks[look + 4];
         float nz = looks[look + 5];
         boolean plant = nx == 0.0F && ny == 0.0F && nz == 0.0F;
         if (!plant) {
            float ahead = (corners[at] + eyeX) * nx + (corners[at + 1] + eyeY) * ny + (corners[at + 2] + eyeZ) * nz;
            if (ahead > 0.0F) {
               // Seen from behind.
               continue;
            }
         }

         float most = 0.0F;

         for (int i = 0; i < row * row; i++) {
            float s = (float)(i % row) / (float)cuts;
            float t = (float)(i / row) / (float)cuts;
            float a = (1.0F - s) * (1.0F - t);
            float b = s * (1.0F - t);
            float c = s * t;
            float d = (1.0F - s) * t;

            for (int k = 0; k < PaintedLight.CORNER; k++) {
               points[i * 6 + k] = corners[at + k] * a + corners[at + 5 + k] * b + corners[at + 10 + k] * c + corners[at + 15 + k] * d;
            }

            float dx = lampX - points[i * 6];
            float dy = lampY - points[i * 6 + 1];
            float dz = lampZ - points[i * 6 + 2];
            float distance = (float)Math.sqrt((double)(dx * dx + dy * dy + dz * dz));
            float light = Math.max(0.0F, 1.0F - distance / (float)reach);
            if (ray != null) {
               float along = (float)((double)dx * ray.x + (double)dy * ray.y + (double)dz * ray.z);
               float aside = (float)(Math.max(0.0F, distance * distance - along * along) / (radius * radius));
               light = (float)Math.pow((double)light, 0.35) * Math.max(0.0F, 1.0F - aside) * Math.max(0.0F, 1.0F - aside);
            } else {
               light *= 0.45F + 0.55F * light;
            }

            if (!plant) {
               float facing = distance < 0.05F ? 1.0F : (dx * nx + dy * ny + dz * nz) / distance;
               light *= facing <= 0.0F ? 0.0F : Math.min(1.0F, 0.3F + 0.9F * facing);
            }

            points[i * 6 + 5] = light;
            most = Math.max(most, light);
         }

         if (most < 0.012F) {
            continue;
         }

         lit++;
         float r = red * looks[look];
         float g = green * looks[look + 1];
         float bl = blue * looks[look + 2];

         for (int y = 0; y < cuts; y++) {
            for (int x = 0; x < cuts; x++) {
               int i = y * row + x;
               point(builder, matrix, points, i, eyeX, eyeY, eyeZ, r, g, bl);
               point(builder, matrix, points, i + 1, eyeX, eyeY, eyeZ, r, g, bl);
               point(builder, matrix, points, i + row + 1, eyeX, eyeY, eyeZ, r, g, bl);
               point(builder, matrix, points, i + row, eyeX, eyeY, eyeZ, r, g, bl);
            }
         }
      }

      return lit;
   }

   private static void point(IVertexBuilder builder, Matrix4f matrix, float[] points, int i, float x, float y, float z, float red, float green, float blue) {
      int at = i * 6;
      float light = points[at + 5];
      builder.vertex(matrix, points[at] + x, points[at + 1] + y, points[at + 2] + z)
         .color(Math.min(255, (int)(red * light)), Math.min(255, (int)(green * light)), Math.min(255, (int)(blue * light)), 255)
         .uv(points[at + 3], points[at + 4])
         .endVertex();
   }
}
