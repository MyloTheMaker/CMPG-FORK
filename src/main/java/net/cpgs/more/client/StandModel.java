package net.cpgs.more.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.cpgs.CustomizablePortalGunSkins;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Matrix3f;
import net.minecraft.util.math.vector.Matrix4f;

/** One look of the gun stand, in the parts that move on their own. */
final class StandModel {
   private static final Map<String, StandModel> MODELS = new HashMap<>();
   private static final int BRIGHT = 15728880;
   /** Four corners of x, y, z, u and v, then the normal, and 1 for a face that glows. */
   private static final int SIZE = 24;
   final ResourceLocation texture;
   private final Map<String, float[][]> parts = new HashMap<>();

   private StandModel(String name) {
      this.texture = new ResourceLocation(CustomizablePortalGunSkins.MOD_ID, "textures/block/" + name + ".png");
      String file = "/assets/" + CustomizablePortalGunSkins.MOD_ID + "/stands/" + name + ".json";

      try (InputStream input = StandModel.class.getResourceAsStream(file); Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
         JsonObject json = new JsonParser().parse(reader).getAsJsonObject();

         for (Map.Entry<String, JsonElement> part : json.entrySet()) {
            JsonArray faces = part.getValue().getAsJsonArray();
            float[][] read = new float[faces.size()][SIZE];

            for (int i = 0; i < read.length; i++) {
               JsonArray face = faces.get(i).getAsJsonArray();

               for (int k = 0; k < SIZE; k++) {
                  read[i][k] = face.get(k).getAsFloat();
               }
            }

            this.parts.put(part.getKey(), read);
         }
      } catch (IOException | RuntimeException exception) {
         CustomizablePortalGunSkins.LOGGER.error("Could not read {}", file, exception);
      }
   }

   static StandModel get(String name) {
      return MODELS.computeIfAbsent(name, StandModel::new);
   }

   /**
    * @param powered glowing faces take their other color, which is in the lower half of the texture
    * @param floor in pixels. Pistons reach into the block below, so what is deeper is left out
    */
   void draw(String part, MatrixStack matrices, IVertexBuilder buffer, int light, boolean powered, float floor) {
      Matrix4f place = matrices.last().pose();
      Matrix3f turn = matrices.last().normal();

      for (float[] face : this.parts.getOrDefault(part, new float[0][])) {
         boolean glows = face[23] > 0.0F;
         float shift = glows && powered ? 0.5F : 0.0F;
         float top = Math.max(Math.max(face[1], face[6]), Math.max(face[11], face[16]));
         if (top <= floor) {
            continue;
         }

         for (int i = 0; i < 20; i += 5) {
            float y = face[i + 1];
            float u = face[i + 3];
            float v = face[i + 4];
            if (y < floor) {
               // The corner above it in the same face.
               for (int k = 0; k < 20; k += 5) {
                  if (face[k + 1] > floor && Math.abs(face[k] - face[i]) + Math.abs(face[k + 2] - face[i + 2]) < 0.001F) {
                     float amount = (floor - y) / (face[k + 1] - y);
                     u += (face[k + 3] - u) * amount;
                     v += (face[k + 4] - v) * amount;
                     y = floor;
                     break;
                  }
               }
            }

            buffer.vertex(place, face[i] / 16.0F, y / 16.0F, face[i + 2] / 16.0F)
               .color(255, 255, 255, 255)
               .uv(u, v + shift)
               .overlayCoords(OverlayTexture.NO_OVERLAY)
               .uv2(glows ? BRIGHT : light)
               .normal(turn, glows ? 0.0F : face[20], glows ? 1.0F : face[21], glows ? 0.0F : face[22])
               .endVertex();
         }
      }
   }
}
