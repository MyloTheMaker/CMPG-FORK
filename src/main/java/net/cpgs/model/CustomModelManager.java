package net.cpgs.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunAnimation;
import net.cpgs.anim.GunPose;
import net.cpgs.anim.GunRenderContext;
import net.cpgs.anim.GunToggle;
import net.cpgs.config.GunOptions;
import net.cpgs.more.client.ShownGuns;
import net.cpgs.config.ExtraModelTransformSettings;
import net.cpgs.config.FirstPersonScaleSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.IRenderTypeBuffer.Impl;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Vector3f;
import net.portalmod.common.sorted.portalgun.skins.ClientSkinManager;
import net.portalmod.core.util.Colour;

public final class CustomModelManager {
   private static final Map<String, CustomModelManager.ModelRecord> MODEL_CACHE = new HashMap<>();
   private static final Map<String, CustomModelManager.TextureRecord> TEXTURE_CACHE = new HashMap<>();
   private static final Set<String> WARNED = new HashSet<>();
   private static Map<String, CustomModelEntry> entries = Collections.emptyMap();
   private static String catalogRoot = "";
   private static long catalogStamp = Long.MIN_VALUE;
   /** In milliseconds. Asking the disk is slow, and all of this is needed for every gun in every frame. */
   private static final long LOOK_AGAIN = 500L;
   private static long nextCatalogLook;

   private CustomModelManager() {
   }

   /** The gun animations of a skin, empty for skins without a custom model or without animations. */
   public static Map<GunAction, GunAnimation> getAnimations(String skinId) {
      if (!isBlank(skinId)) {
         try {
            CustomModelEntry entry = getEntry(skinId);
            if (entry != null) {
               return getModel(entry).getAnimations();
            }
         } catch (IOException | RuntimeException exception) {
            warnOnce("animations:" + skinId, "Could not load animations for skin '" + skinId + "'", exception);
         }
      }

      return Collections.emptyMap();
   }

   /** What can be switched on this skin, empty for most of them. */
   public static List<GunToggle> getToggles(String skinId) {
      if (!isBlank(skinId)) {
         try {
            CustomModelEntry entry = getEntry(skinId);
            if (entry != null) {
               return getModel(entry).getToggles();
            }
         } catch (IOException | RuntimeException exception) {
            warnOnce("animations:" + skinId, "Could not load animations for skin '" + skinId + "'", exception);
         }
      }

      return Collections.emptyList();
   }

   /** What can be adjusted next to the toggle wheel, empty for most guns. */
   public static List<String> getSliders(String skinId) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? Collections.emptyList() : model.getSliders();
   }

   /** Lamps, halos, hands and so on, empty for most guns. */
   public static List<SpecialPart> getSpecialParts(String skinId) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? Collections.emptyList() : model.getSpecialParts();
   }

   public static boolean render(
      String var0,
      MatrixStack var1,
      IRenderTypeBuffer var2,
      Colour var3,
      Colour var4,
      boolean var5,
      boolean var6,
      boolean var7,
      int var8,
      int var9
   ) {
      if (!isBlank(var0) && var1 != null && var2 != null) {
         try {
            CustomModelEntry var10 = getEntry(var0);
            if (var10 == null) {
               return false;
            } else {
               CustomPortalGunModel var11 = getModel(var10);
               ResourceLocation var12 = getTextureLocation(var10, var11);
               if (var12 == null) {
                  return false;
               } else {
                  long started = System.nanoTime();
                  var11.findSolid(pixels(var12), glow -> glow.image == null ? pixels(var12) : pixels(getGlowLocation(var10, glow, var12)));
                  var11.startCounting(!var7 && GunStats.isInWorld() && !GunOptions.isFullDetail());
                  flush(var2);
                  IVertexBuilder var13 = var2.getBuffer(RenderType.entityCutoutNoCull(var12));
                  var1.pushPose();

                  try {
                     var1.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
                     var1.translate(0.0, -1.5, 0.0);
                     applyCatalogTransform(var10, var1);
                     ThirdPersonModelFit.apply(var11, var1, var6, var7);
                     ExtraModelTransformSettings.apply(var10.skinId, var1, var6, var7);
                     float var14 = var6 ? FirstPersonScaleSettings.getScale(var10.skinId) * var10.firstPersonScale : 1.0F;
                     float[] var15 = var6 ? FirstPersonScaleSettings.getTranslation(var10.skinId) : new float[]{0.0F, 0.0F, 0.0F};
                     GunPose pose = GunRenderContext.getPose(var11.getAnimations(), var11.getToggles(), var10.skinId);
                     pose = swing(var11, pose, var10.skinId);
                     var11.renderWithAccent(var1, var13, var8, var9, var3 == null ? Colour.WHITE : var3, var4, var5, var6, var7, var14, var15, pose);

                     for (GlowTexture glow : var11.getGlowTextures()) {
                        ResourceLocation location = getGlowLocation(var10, glow, var12);
                        if (location != null) {
                           flush(var2);
                           var11.renderGlow(
                              glow, var1, var2.getBuffer(GlowRenderType.of(location)), var9, var3 == null ? Colour.WHITE : var3, var4, var6, var7, var14, var15, pose
                           );
                        }
                     }

                     if (var11.hasGlass() || !var11.getSpecialParts().isEmpty()) {
                        GunRenderContext.showPortalColor(var3);
                        flush(var2);
                        var11.renderSpecialParts(var1, var2, var12, var8, var9, var3 == null ? Colour.WHITE : var3, var6, var7, var14, var15, pose);
                     }
                  } finally {
                     var1.popPose();
                  }

                  flush(var2);
                  GunStats.add(var10.skinId, var11.getCubes(), var11.getGroups(), var11.getSides(), var11.getDrawn(), System.nanoTime() - started);
                  return true;
               }
            }
         } catch (Throwable var201) {
            warnOnce("render:" + var0, "Could not render custom portal gun model for skin '" + var0 + "'", var201);
            return false;
         }
      } else {
         return false;
      }
   }

   private static void flush(IRenderTypeBuffer var0) {
      try {
         if (var0 instanceof Impl) {
            ((Impl)var0).endBatch();
         } else {
            Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
         }
      } catch (Throwable var2) {
      }
   }

   static File resolveFile(File var0, String var1) throws IOException {
      if (isBlank(var1)) {
         return null;
      } else {
         File var2 = var0.getCanonicalFile();
         String var3 = var1.trim().replace('\\', '/');

         while (var3.startsWith("/")) {
            var3 = var3.substring(1);
         }

         File var4 = new File(var2, var3).getCanonicalFile();
         String var5 = var2.getPath();
         String var6 = var4.getPath();
         if (!var6.equals(var5) && !var6.startsWith(var5 + File.separator)) {
            throw new IOException("Custom portal gun model path leaves the skins folder: " + var1);
         } else {
            return var4;
         }
      }
   }

   public static synchronized boolean hasCustomModel(String var0) {
      if (isBlank(var0)) {
         return false;
      } else {
         refreshCatalog();
         return entries.containsKey(var0);
      }
   }

   private static void applyCatalogTransform(CustomModelEntry var0, MatrixStack var1) {
      if (var0.translateX != 0.0F || var0.translateY != 0.0F || var0.translateZ != 0.0F) {
         var1.translate((double)var0.translateX, (double)var0.translateY, (double)var0.translateZ);
      }

      if (var0.rotateX != 0.0F) {
         var1.mulPose(Vector3f.XP.rotationDegrees(var0.rotateX));
      }

      if (var0.rotateY != 0.0F) {
         var1.mulPose(Vector3f.YP.rotationDegrees(var0.rotateY));
      }

      if (var0.rotateZ != 0.0F) {
         var1.mulPose(Vector3f.ZP.rotationDegrees(var0.rotateZ));
      }

      if (var0.scaleX != 1.0F || var0.scaleY != 1.0F || var0.scaleZ != 1.0F) {
         var1.scale(var0.scaleX, var0.scaleY, var0.scaleZ);
      }
   }

   private static synchronized CustomModelEntry getEntry(String var0) {
      refreshCatalog();
      return entries.get(var0);
   }

   private static long now() {
      return System.nanoTime() / 1000000L;
   }

   private static synchronized CustomPortalGunModel getModel(CustomModelEntry entry) throws IOException {
      if (entry.model == null || now() >= entry.nextModelLook) {
         entry.model = findModel(entry);
         entry.nextModelLook = now() + LOOK_AGAIN;
      }

      return entry.model;
   }

   private static synchronized ResourceLocation getTextureLocation(CustomModelEntry entry, CustomPortalGunModel model) throws IOException {
      if (entry.texture == null || now() >= entry.nextTextureLook) {
         entry.texture = findTexture(entry, model);
         entry.nextTextureLook = now() + LOOK_AGAIN;
      }

      return entry.texture;
   }

   private static CustomPortalGunModel findModel(CustomModelEntry var0) throws IOException {
      String var1 = var0.modelFile.getCanonicalPath();
      long var2 = stamp(var0.modelFile) * 31L + (var0.animationsFile == null ? 0L : stamp(var0.animationsFile));
      CustomModelManager.ModelRecord var4 = MODEL_CACHE.get(var1);
      if (var4 != null && var4.stamp == var2) {
         return var4.model;
      } else {
         CustomPortalGunModel var5 = CustomPortalGunModel.load(var0.modelFile, var0.animationsFile);
         if (var4 != null) {
            releaseGlow(var4.model);
         }

         MODEL_CACHE.put(var1, new CustomModelManager.ModelRecord(var2, var5));
         return var5;
      }
   }

   private static ResourceLocation findTexture(CustomModelEntry var0, CustomPortalGunModel var1) throws IOException {
      File var2 = var0.resolveTextureFile(var1.getSuggestedTexturePath());
      if (var2 != null && var2.exists()) {
         String var3 = var2.getCanonicalPath();
         long var4 = stamp(var2);
         CustomModelManager.TextureRecord var6 = TEXTURE_CACHE.get(var3);
         if (var6 != null && var6.stamp == var4) {
            return var6.location;
         } else {
            InputStream var8 = Files.newInputStream(var2.toPath());

            NativeImage var7;
            try {
               var7 = NativeImage.read(var8);
            } catch (Throwable var12) {
               if (var8 != null) {
                  try {
                     var8.close();
                  } catch (Throwable var11) {
                     var12.addSuppressed(var11);
                  }
               }

               throw var12;
            }

            if (var8 != null) {
               var8.close();
            }

            ResourceLocation var13 = new ResourceLocation(
               "customizableportalgunskins",
               "custom_model/" + sanitize(var0.skinId) + "/" + Integer.toHexString(var3.hashCode()) + "_" + Long.toHexString(var4)
            );
            Minecraft.getInstance().getTextureManager().register(var13, new DynamicTexture(var7));
            TEXTURE_CACHE.put(var3, new CustomModelManager.TextureRecord(var4, var13));
            return var13;
         }
      } else {
         warnOnce("missing-texture:" + var0.skinId, "Missing custom portal gun texture for skin '" + var0.skinId + "'", null);
         return null;
      }
   }

   private static ResourceLocation getGlowLocation(CustomModelEntry entry, GlowTexture glow, ResourceLocation main) {
      if (glow.image == null) {
         return main;
      }

      if (glow.location == null && !glow.failed) {
         try (InputStream input = new java.io.ByteArrayInputStream(glow.image)) {
            ResourceLocation location = new ResourceLocation(
               "customizableportalgunskins", "custom_model/" + sanitize(entry.skinId) + "/glow_" + Integer.toHexString(System.identityHashCode(glow))
            );
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(NativeImage.read(input)));
            glow.location = location;
         } catch (IOException | RuntimeException exception) {
            glow.failed = true;
            warnOnce("glow:" + entry.skinId, "Could not read the glowing texture of skin '" + entry.skinId + "'", exception);
         }
      }

      return glow.location;
   }

   /** Only for guns in the world. Without anybody to move them, parts stay as they are in the model. */
   private static GunPose swing(CustomPortalGunModel model, GunPose pose, String skin) {
      if (model.getPhysics().isEmpty() || !GunRenderContext.isInUse()) {
         return pose;
      }

      GunPose result = pose == null ? new GunPose() : pose;
      long now = System.currentTimeMillis();
      if (ShownGuns.getDrawn() != null) {
         PartPhysics.applyShown(model.getPhysics(), result, ShownGuns.getDrawn(), now);
      } else {
         PartPhysics.applyHeld(model.getPhysics(), result, skin, GunRenderContext.getOwner(), GunRenderContext.isFirstPerson(), now);
      }

      return result;
   }

   static List<PartPhysics> getPhysics(String skinId) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? Collections.emptyList() : model.getPhysics();
   }

   /** The picture of a texture that this class has loaded, or null. */
   private static NativeImage pixels(ResourceLocation location) {
      net.minecraft.client.renderer.texture.Texture texture = location == null ? null : Minecraft.getInstance().getTextureManager().getTexture(location);
      return texture instanceof DynamicTexture ? ((DynamicTexture)texture).getPixels() : null;
   }

   private static void releaseGlow(CustomPortalGunModel model) {
      for (GlowTexture glow : model.getGlowTextures()) {
         if (glow.location != null) {
            Minecraft.getInstance().getTextureManager().release(glow.location);
            GlowRenderType.forget(glow.location);
            glow.location = null;
         }
      }
   }

   /** The key of a sound that is packed inside a gun, or null. */
   public static String getSound(String skinId, String name) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? null : model.getSound(name);
   }

   /** The pivot of one of the gun's groups, or null. */
   public static float[] getPartOrigin(String skinId, String name) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? null : model.getPartOrigin(name);
   }

   /** Half the width and half the height of a gun, in blocks. */
   public static float[] getHalfSize(String skinId) {
      CustomPortalGunModel model = loadedModel(skinId);
      return model == null ? new float[]{0.2F, 0.2F, 0.4F} : ThirdPersonModelFit.getHalfSize(model);
   }

   /** Where a point of a gun is, in blocks from where PortalMod draws the gun. Null is the front of the gun. */
   public static double[] getPlaceOnGround(String skinId, float[] point) {
      CustomPortalGunModel model = point == null ? null : loadedModel(skinId);
      return model == null ? new double[]{0.08, 0.17, -0.5} : ThirdPersonModelFit.place(model, point);
   }

   private static CustomPortalGunModel loadedModel(String skinId) {
      try {
         CustomModelEntry entry = isBlank(skinId) ? null : getEntry(skinId);
         return entry == null ? null : getModel(entry);
      } catch (IOException | RuntimeException exception) {
         return null;
      }
   }

   private static void refreshCatalog() {
      if (catalogStamp != Long.MIN_VALUE && now() < nextCatalogLook) {
         return;
      }

      nextCatalogLook = now() + LOOK_AGAIN;
      File var0 = ClientSkinManager.getInstance().getSkinsFolder();
      File var1 = new File(var0, "skin_catalog.json");
      long var2 = var1.exists() ? stamp(var1) : -1L;
      String var4 = var0.getAbsolutePath();
      if (catalogStamp != var2 || !catalogRoot.equals(var4)) {
         catalogStamp = var2;
         catalogRoot = var4;
         if (!var1.exists()) {
            entries = Collections.emptyMap();
         } else {
            try {
               entries = readCatalog(var0, var1);
            } catch (Throwable var6) {
               entries = Collections.emptyMap();
               warnOnce("catalog:" + var1.getAbsolutePath() + ":" + var2, "Could not read custom portal gun model fields from skin_catalog.json", var6);
            }
         }
      }
   }

   private static Map<String, CustomModelEntry> readCatalog(File var0, File var1) throws IOException {
      FileReader var3 = new FileReader(var1);

      JsonElement var2;
      try {
         var2 = new JsonParser().parse(var3);
      } catch (Throwable var9) {
         try {
            var3.close();
         } catch (Throwable var8) {
            var9.addSuppressed(var8);
         }

         throw var9;
      }

      var3.close();
      if (var2 != null && var2.isJsonArray()) {
         LinkedHashMap var10 = new LinkedHashMap();

         for (JsonElement var6 : var2.getAsJsonArray()) {
            if (var6 != null && var6.isJsonObject()) {
               CustomModelEntry var7 = readEntry(var0, var6.getAsJsonObject());
               if (var7 != null) {
                  var10.put(var7.skinId, var7);
               }
            }
         }

         return var10;
      } else {
         return Collections.emptyMap();
      }
   }

   private static CustomModelEntry readEntry(File var0, JsonObject var1) throws IOException {
      String var2 = string(var1, "skin_id", null);
      String var3 = string(var1, "model", null);
      if (!isBlank(var2) && !isBlank(var3)) {
         File var4 = resolveFile(var0, var3);
         String var5 = string(var1, "texture", null);
         JsonObject var6 = object(var1, "model_transform");
         float[] var7 = vector(var6, "translate", new float[]{0.0F, 0.0F, 0.0F});
         float[] var8 = vector(var6, "rotate", new float[]{0.0F, 0.0F, 0.0F});
         float[] var9 = scale(var6);
         String animations = string(var1, "animations", null);
         File animationsFile = isBlank(animations) ? null : resolveFile(var0, animations);
         return new CustomModelEntry(var2, var0, var4, animationsFile, var5, var7[0], var7[1], var7[2], var9[0], var9[1], var9[2], var8[0], var8[1], var8[2], firstPersonScale(var1));
      } else {
         return null;
      }
   }

   /** Custom guns are drawn at two thirds of their size in first person, so 1.5 shows them as big as PortalMod's gun. */
   private static float firstPersonScale(JsonObject skin) {
      JsonElement scale = skin.get("first_person_scale");
      return scale != null && scale.isJsonPrimitive() ? Math.max(0.05F, Math.min(10.0F, scale.getAsFloat())) : 1.0F;
   }

   private static float[] scale(JsonObject var0) {
      if (var0 != null && var0.has("scale")) {
         JsonElement var1 = var0.get("scale");
         if (var1.isJsonPrimitive()) {
            float var3 = var1.getAsFloat();
            return new float[]{var3, var3, var3};
         } else if (var1.isJsonArray() && var1.getAsJsonArray().size() >= 3) {
            JsonArray var2 = var1.getAsJsonArray();
            return new float[]{var2.get(0).getAsFloat(), var2.get(1).getAsFloat(), var2.get(2).getAsFloat()};
         } else {
            return new float[]{1.0F, 1.0F, 1.0F};
         }
      } else {
         return new float[]{1.0F, 1.0F, 1.0F};
      }
   }

   private static float[] vector(JsonObject var0, String var1, float[] var2) {
      if (var0 != null && var0.has(var1) && var0.get(var1).isJsonArray()) {
         JsonArray var3 = var0.get(var1).getAsJsonArray();
         return var3.size() < 3 ? var2 : new float[]{var3.get(0).getAsFloat(), var3.get(1).getAsFloat(), var3.get(2).getAsFloat()};
      } else {
         return var2;
      }
   }

   private static JsonObject object(JsonObject var0, String var1) {
      if (var0 == null) {
         return null;
      } else {
         JsonElement var2 = var0.get(var1);
         return var2 != null && var2.isJsonObject() ? var2.getAsJsonObject() : null;
      }
   }

   private static String string(JsonObject var0, String var1, String var2) {
      JsonElement var3 = var0.get(var1);
      return var3 != null && var3.isJsonPrimitive() ? var3.getAsString() : var2;
   }

   private static long stamp(File var0) {
      return var0.lastModified() * 31L + var0.length();
   }

   private static String sanitize(String var0) {
      String var1 = var0.toLowerCase(Locale.ROOT);
      StringBuilder var2 = new StringBuilder();

      for (int var3 = 0; var3 < var1.length(); var3++) {
         char var4 = var1.charAt(var3);
         if ((var4 < 'a' || var4 > 'z') && (var4 < '0' || var4 > '9') && var4 != '_' && var4 != '-' && var4 != '/' && var4 != '.') {
            var2.append('_');
         } else {
            var2.append(var4);
         }
      }

      return var2.length() == 0 ? "skin" : var2.toString();
   }

   private static boolean isBlank(String var0) {
      return var0 == null || var0.trim().isEmpty();
   }

   private static synchronized void warnOnce(String var0, String var1, Throwable var2) {
      if (WARNED.add(var0)) {
         System.err.println("[CPGS] " + var1);
         if (var2 != null) {
            var2.printStackTrace();
         }
      }
   }

   public static boolean render(
      String var0, MatrixStack var1, IRenderTypeBuffer var2, Colour var3, boolean var4, boolean var5, boolean var6, int var7, int var8
   ) {
      return render(var0, var1, var2, var3, null, var4, var5, var6, var7, var8);
   }

   private static final class ModelRecord {
      final long stamp;
      final CustomPortalGunModel model;

      ModelRecord(long var1, CustomPortalGunModel var3) {
         this.stamp = var1;
         this.model = var3;
      }
   }

   private static final class TextureRecord {
      final long stamp;
      final ResourceLocation location;

      TextureRecord(long var1, ResourceLocation var3) {
         this.stamp = var1;
         this.location = var3;
      }
   }
}
