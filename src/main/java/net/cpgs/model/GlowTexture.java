package net.cpgs.model;

import net.minecraft.util.ResourceLocation;

/**
 * A texture inside the .bbmodel with Blockbench's render mode "Emissive". Faces that use it are always fully bright.
 * If no face uses it, it is drawn over the whole gun with the normal UVs, like a glow map.
 */
public final class GlowTexture {
   final int index;
   /** The PNG, or null for the gun's main texture, which is a file of its own. */
   final byte[] image;
   final boolean overlay;
   final float uvWidth;
   final float uvHeight;
   ResourceLocation location;
   boolean failed;

   GlowTexture(int index, byte[] image, boolean overlay, float uvWidth, float uvHeight) {
      this.index = index;
      this.image = image;
      this.overlay = overlay;
      this.uvWidth = uvWidth;
      this.uvHeight = uvHeight;
   }
}
