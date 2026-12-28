package net.cpgs.model;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/** Like the normal entity render type, but without light and shading, so it is as bright at night as at noon. */
final class GlowRenderType extends RenderState {
   private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();

   private static final Map<ResourceLocation, RenderType> ADDITIVE = new HashMap<>();

   private GlowRenderType() {
      super("cpgs_glow", () -> {}, () -> {});
   }

   static RenderType of(ResourceLocation texture) {
      return TYPES.computeIfAbsent(texture, GlowRenderType::make);
   }

   static void forget(ResourceLocation texture) {
      TYPES.remove(texture);
   }

   /** Light on top of what is behind it. It hides nothing. */
   static RenderType additive(ResourceLocation texture) {
      return ADDITIVE.computeIfAbsent(texture, key -> RenderType.create("cpgs_additive", DefaultVertexFormats.NEW_ENTITY, 7, 256, RenderType.State.builder()
         .setTextureState(new RenderState.TextureState(key, true, false))
         .setTransparencyState(LIGHTNING_TRANSPARENCY)
         .setAlphaState(NO_ALPHA)
         .setCullState(NO_CULL)
         .setWriteMaskState(COLOR_WRITE)
         .createCompositeState(false)));
   }

   private static RenderType make(ResourceLocation texture) {
      RenderType.State state = RenderType.State.builder()
         .setTextureState(new RenderState.TextureState(texture, false, false))
         .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
         .setAlphaState(DEFAULT_ALPHA)
         .setCullState(NO_CULL)
         .createCompositeState(false);
      return RenderType.create("cpgs_glow", DefaultVertexFormats.NEW_ENTITY, 7, 256, state);
   }
}
