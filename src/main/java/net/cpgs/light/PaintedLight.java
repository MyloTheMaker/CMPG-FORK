package net.cpgs.light;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3i;
import net.minecraft.world.LightType;
import net.minecraftforge.client.model.data.EmptyModelData;

/**
 * The faces of all blocks that a lamp can reach. They are drawn once more on top of the world, with their own texture,
 * in the colour of the lamp. The chunks themselves are never touched. This list only has to be made again when the lamp
 * is in another block or when something was built.
 */
final class PaintedLight {
   private static final Direction[] SIDES = Direction.values();
   /** x, y, z, u and v for each of the four corners. */
   static final int CORNER = 5;
   static final int FACE = CORNER * 4;
   private static final int MOST_FACES = 3000;

   final BlockPos middle;
   final double reach;
   long built;
   int faces;
   /** The corners, measured from {@link #middle}. */
   float[] corners = new float[256 * FACE];
   /** For every face: red, green and blue of the block, and which way it looks. No direction at all for plants. */
   float[] looks = new float[256 * 6];

   PaintedLight(ClientWorld level, BlockPos middle, double reach, long now) {
      this.middle = middle;
      this.reach = reach;
      this.built = now;
      this.fill(level);
   }

   /** Walks through the air from the lamp, so that light does not come through walls. */
   private void fill(ClientWorld level) {
      int size = MathHelper.ceil(this.reach) + 1;
      int width = size * 2 + 1;
      byte[] steps = new byte[width * width * width];
      Arrays.fill(steps, (byte)-1);
      ArrayDeque<BlockPos> open = new ArrayDeque<>();
      steps[(size * width + size) * width + size] = 0;
      open.add(this.middle);
      float sky = level.getSkyDarken(1.0F);
      BlockPos.Mutable next = new BlockPos.Mutable();
      // Blocks with a shape of their own can be reached from many sides.
      Set<BlockPos> drawn = new HashSet<>();

      while (!open.isEmpty() && this.faces < MOST_FACES) {
         BlockPos pos = open.poll();
         int dx = pos.getX() - this.middle.getX();
         int dy = pos.getY() - this.middle.getY();
         int dz = pos.getZ() - this.middle.getZ();
         int walked = steps[((dy + size) * width + dz + size) * width + dx + size];
         // Going around a corner makes it darker.
         float left = 1.0F / (1.0F + 0.35F * (float)(walked - Math.abs(dx) - Math.abs(dy) - Math.abs(dz)));
         // Where it is bright already, a lamp hardly makes a difference.
         float bright = Math.max((float)level.getBrightness(LightType.BLOCK, pos), (float)level.getBrightness(LightType.SKY, pos) * sky) / 15.0F;
         left *= 1.0F - 0.7F * bright * bright;
         BlockState here = level.getBlockState(pos);
         if (!here.isAir() && drawn.add(pos)) {
            this.add(level, here, pos, null, left);

            for (Direction side : SIDES) {
               if (Block.shouldRenderFace(here, level, pos, side)) {
                  this.add(level, here, pos, side, left);
               }
            }
         }

         for (Direction side : SIDES) {
            next.setWithOffset(pos, side);
            int x = next.getX() - this.middle.getX();
            int y = next.getY() - this.middle.getY();
            int z = next.getZ() - this.middle.getZ();
            if ((double)(x * x + y * y + z * z) > (this.reach + 0.9) * (this.reach + 0.9) || next.getY() < 0 || next.getY() > 255) {
               continue;
            }

            BlockState state = level.getBlockState(next);
            if (state.isSolidRender(level, next)) {
               this.add(level, state, next.immutable(), side.getOpposite(), left);
            } else {
               int index = ((y + size) * width + z + size) * width + x + size;
               if (steps[index] < 0) {
                  steps[index] = (byte)Math.min(127, walked + 1);
                  open.add(next.immutable());
               }
            }
         }
      }
   }

   private void add(ClientWorld level, BlockState state, BlockPos pos, Direction side, float left) {
      if (state.getRenderShape() != BlockRenderType.MODEL) {
         return;
      }

      Minecraft minecraft = Minecraft.getInstance();
      IBakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
      List<BakedQuad> quads = model.getQuads(state, side, new Random(state.getSeed(pos)), EmptyModelData.INSTANCE);
      if (quads.isEmpty()) {
         return;
      }

      Vector3d offset = state.getOffset(level, pos);

      for (BakedQuad quad : quads) {
         if ((this.faces + 1) * FACE > this.corners.length) {
            this.corners = Arrays.copyOf(this.corners, this.corners.length * 2);
            this.looks = Arrays.copyOf(this.looks, this.looks.length * 2);
         }

         int[] vertices = quad.getVertices();
         int size = vertices.length / 4;

         for (int corner = 0; corner < 4; corner++) {
            int from = corner * size;
            int to = this.faces * FACE + corner * CORNER;
            this.corners[to] = Float.intBitsToFloat(vertices[from]) + (float)offset.x + (float)(pos.getX() - this.middle.getX());
            this.corners[to + 1] = Float.intBitsToFloat(vertices[from + 1]) + (float)offset.y + (float)(pos.getY() - this.middle.getY());
            this.corners[to + 2] = Float.intBitsToFloat(vertices[from + 2]) + (float)offset.z + (float)(pos.getZ() - this.middle.getZ());
            this.corners[to + 3] = Float.intBitsToFloat(vertices[from + 4]);
            this.corners[to + 4] = Float.intBitsToFloat(vertices[from + 5]);
         }

         int tint = quad.isTinted() ? minecraft.getBlockColors().getColor(state, level, pos, quad.getTintIndex()) : -1;
         Vector3i normal = quad.isShade() ? quad.getDirection().getNormal() : Vector3i.ZERO;
         int look = this.faces * 6;
         this.looks[look] = (float)(tint >> 16 & 255) / 255.0F * left;
         this.looks[look + 1] = (float)(tint >> 8 & 255) / 255.0F * left;
         this.looks[look + 2] = (float)(tint & 255) / 255.0F * left;
         this.looks[look + 3] = (float)normal.getX();
         this.looks[look + 4] = (float)normal.getY();
         this.looks[look + 5] = (float)normal.getZ();
         this.faces++;
      }
   }
}
