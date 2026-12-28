package net.cpgs.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.matrix.MatrixStack.Entry;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.cpgs.anim.GunAction;
import net.cpgs.anim.GunAnimation;
import net.cpgs.anim.GunInputs;
import net.cpgs.anim.GunPose;
import net.cpgs.anim.GunToggle;
import net.cpgs.sound.GunSounds;
import net.minecraft.client.renderer.FaceDirection;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.FaceDirection.VertexInformation;
import net.minecraft.client.renderer.model.BlockFaceUV;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.portalmod.core.util.Colour;

public final class CustomPortalGunModel {
   private static final String[] FACE_NAMES = new String[]{"north", "south", "east", "west", "up", "down"};
   private static final float BLOCKBENCH_FACE_BIAS = 4.5E-4F;
   private static final float PORTAL_GUN_TOP_Y = 18.5F;
   private static final float DEFAULT_BLOCKBENCH_Y_ANCHOR = 24.0F;
   private static final float FIRST_PERSON_PORTALMOD_SCALE_COMPENSATION = 0.6666667F;
   private static final float PREVIEW_TARGET_MAX_SIZE = 1.15F;
   private static final float PREVIEW_TARGET_CENTER_Y = 1.35F;
   private static final float PREVIEW_CENTER_Y_TOLERANCE = 0.16F;
   private static final float[] BLOCKBENCH_DISPLAY_ORIGIN = new float[]{8.0F, 8.0F, 8.0F};
   private final List<CustomPortalGunModel.Element> elements;
   private final int uvWidth;
   private final int uvHeight;
   private final String suggestedTexturePath;
   private final boolean blockbenchModel;
   private final float blockbenchYAnchor;
   private final float blockbenchPreviewXAnchor;
   private final float blockbenchPreviewZAnchor;
   private final float blockbenchPreviewFitScale;
   private final float[] blockbenchPreviewFitOrigin;
   private final float blockbenchPreviewCenterYOffset;
   private final CustomPortalGunModel.DisplayTransform firstPersonDisplayTransform;
   private final Map<GunAction, GunAnimation> animations;
   private final List<GunToggle> toggles = new ArrayList<>();
   private final List<SpecialPart> specialParts = new ArrayList<>();
   private List<String> sliders = Collections.emptyList();
   private boolean glass;
   /**
    * The original mod draws models mirrored, with left and right swapped, so writing is backwards. Guns with animations of
    * their own were made for this fork and look like in Blockbench. All others stay the way their makers know them.
    */
   private boolean sameAsBlockbench;
   private final List<GlowTexture> glowTextures = new ArrayList<>();
   private final List<PartPhysics> physics = new ArrayList<>();
   /** Leaves out what the player can not see, or would be smaller than a pixel. */
   private boolean leaveOut;
   private boolean skipHidden;
   private float smallest;
   private final float[] eye = new float[3];
   private float middleX;
   private float middleY;
   private float middleZ;
   private int sides;
   private int drawn;
   private net.minecraft.client.renderer.texture.NativeImage solidFor;
   /** Name in the animations to the key in {@link GunSounds}. */
   private final Map<String, String> sounds = new LinkedHashMap<>();
   private final Map<String, float[]> partOrigins = new LinkedHashMap<>();
   /** The groups with cubes in them, outer ones first. Only used while drawing, like everything below. */
   private Node[] nodes;
   private GunPose placedPose;
   private boolean placedFirstPerson;
   private boolean placedPreview;
   private final float[] screen = new float[12];
   private final float[] view = new float[12];
   private final float[] viewNormal = new float[9];
   private final float[] points = new float[12];

   private CustomPortalGunModel(
      List<CustomPortalGunModel.Element> var1,
      int var2,
      int var3,
      String var4,
      boolean var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float[] var10,
      float var11,
      CustomPortalGunModel.DisplayTransform var12,
      Map<GunAction, GunAnimation> animations
   ) {
      this.elements = var1;
      this.uvWidth = var2;
      this.uvHeight = var3;
      this.suggestedTexturePath = var4;
      this.blockbenchModel = var5;
      this.blockbenchYAnchor = var6;
      this.blockbenchPreviewXAnchor = var7;
      this.blockbenchPreviewZAnchor = var8;
      this.blockbenchPreviewFitScale = var9;
      this.blockbenchPreviewFitOrigin = var10;
      this.blockbenchPreviewCenterYOffset = var11;
      this.firstPersonDisplayTransform = var12;
      this.animations = animations;
   }

   public List<String> getSliders() {
      return this.sliders;
   }

   public List<GunToggle> getToggles() {
      return this.toggles;
   }

   public Map<GunAction, GunAnimation> getAnimations() {
      return this.animations;
   }

   /**
    * Animations saved inside the .bbmodel win, so saving the project in Blockbench is enough. The separate
    * animations file of the skin pack format is used when the project itself has no gun animations.
    */
   private static Map<GunAction, GunAnimation> readAnimations(JsonObject model, File animationsFile, List<GunToggle> toggles) {
      Map<String, String> bones = new LinkedHashMap<>();
      collectBones(array(model, "groups"), bones);
      collectBones(array(model, "outliner"), bones);
      GunAnimation.BoneResolver resolver = (uuid, name) -> {
         if (bones.containsKey(uuid)) {
            return uuid;
         }

         for (java.util.Map.Entry<String, String> bone : bones.entrySet()) {
            if (name != null && name.equalsIgnoreCase(bone.getValue())) {
               return bone.getKey();
            }
         }

         return null;
      };
      JsonObject meta = object(model, "meta");
      boolean legacyAxes = meta == null || number(meta, "format_version", 0.0F) < 5.0F;

      try {
         Map<GunAction, GunAnimation> embedded = GunAnimation.readAll(model.get("animations"), legacyAxes, resolver);
         toggles.addAll(GunToggle.readAll(model.get("animations"), legacyAxes, resolver));
         if (!embedded.isEmpty() || !toggles.isEmpty() || animationsFile == null || !animationsFile.isFile()) {
            return embedded;
         }

         try (java.io.Reader reader = new java.io.InputStreamReader(
               new java.io.FileInputStream(animationsFile), java.nio.charset.StandardCharsets.UTF_8
            )) {
            JsonElement separate = new JsonParser().parse(reader);
            toggles.addAll(GunToggle.readAll(separate, legacyAxes, resolver));
            return GunAnimation.readAll(separate, legacyAxes, resolver);
         }
      } catch (IOException | RuntimeException exception) {
         System.err.println("[CPGS] Could not read portal gun animations: " + exception);
         toggles.clear();
         return Collections.emptyMap();
      }
   }

   /** Groups that swing have to be known for every cube, also on guns without animations. */
   private static boolean hasPhysics(JsonArray groups) {
      if (groups != null) {
         for (JsonElement element : groups) {
            if (element.isJsonObject()
               && (PartPhysics.read(string(element.getAsJsonObject(), "name", ""), Collections.emptyList()) != null || hasPhysics(array(element.getAsJsonObject(), "children")))) {
               return true;
            }
         }
      }

      return false;
   }

   private static void collectBones(JsonArray groups, Map<String, String> bones) {
      if (groups != null) {
         for (JsonElement element : groups) {
            if (element.isJsonObject()) {
               JsonObject group = element.getAsJsonObject();
               String uuid = string(group, "uuid", null);
               if (uuid != null) {
                  bones.putIfAbsent(uuid, string(group, "name", ""));
               }

               collectBones(array(group, "children"), bones);
            }
         }
      }
   }

   public static CustomPortalGunModel load(File var0, File animationsFile) throws IOException {
      java.io.Reader var2 = new java.io.InputStreamReader(new java.io.FileInputStream(var0), java.nio.charset.StandardCharsets.UTF_8);

      JsonObject var1;
      try {
         var1 = new JsonParser().parse(var2).getAsJsonObject();
      } catch (Throwable var151) {
         try {
            var2.close();
         } catch (Throwable var14) {
            var151.addSuppressed(var14);
         }

         throw var151;
      }

      var2.close();
      boolean var15 = isBlockbenchModel(var1, var0);
      int[] var3 = var15 ? readBlockbenchTextureSize(var1) : new int[]{16, 16};
      String var4 = readSuggestedTexturePath(var1);
      CustomPortalGunModel.DisplayTransform var5 = var15 ? readFirstPersonDisplayTransform(var1) : CustomPortalGunModel.DisplayTransform.NONE;
      List<GunToggle> toggles = new ArrayList<>();
      GunInputs.takeSliders();
      Map<GunAction, GunAnimation> animations = var15 ? readAnimations(var1, animationsFile, toggles) : Collections.emptyMap();
      Map var6 = var15 ? readGroups(var1, !animations.isEmpty() || !toggles.isEmpty() || hasPhysics(array(var1, "groups")) || hasPhysics(array(var1, "outliner"))) : Collections.emptyMap();
      ArrayList var7 = new ArrayList();
      JsonArray var8 = array(var1, "elements");
      if (var8 != null) {
         int var9 = 0;

         for (JsonElement var11 : var8) {
            if (var11 != null && var11.isJsonObject()) {
               CustomPortalGunModel.Element var12 = var15
                  ? readBlockbenchElement(var11.getAsJsonObject(), (List<CustomPortalGunModel.GroupTransform>)var6.get(var9), var9)
                  : readElement(var11.getAsJsonObject(), (List<CustomPortalGunModel.GroupTransform>)var6.get(var9), var9);
               if (var12 != null) {
                  var7.add(var12);
               }
            }

            var9++;
         }
      }

      float var16 = var15 ? calculateBlockbenchYAnchor(var7) : 24.0F;
      float[] var17 = var15 ? calculateBlockbenchPreviewAnchors(var7) : new float[]{8.0F, 4.0F};
      float[] var18 = var15 ? calculateBlockbenchPreviewFit(var7, var16, var17) : new float[]{1.0F, 0.0F, 0.0F, 0.0F, 0.0F};
      CustomPortalGunModel model = new CustomPortalGunModel(
         var7, var3[0], var3[1], var4, var15, var16, var17[0], var17[1], var18[0], new float[]{var18[1], var18[2], var18[3]}, var18[4], var5, animations
      );
      model.toggles.addAll(toggles);
      model.sliders = GunInputs.takeSliders();
      if (var15) {
         JsonArray own = array(var1, "animations");
         model.sameAsBlockbench = own != null && own.size() > 0;
         model.readGlowTextures(var1);
         model.readSpecialParts(var1);
         model.weighPhysics();
         model.readSounds(var1);
         model.readPartOrigins(array(var1, "groups"));
         model.readPartOrigins(array(var1, "outliner"));
      }

      return model;
   }

   public List<GlowTexture> getGlowTextures() {
      return this.glowTextures;
   }

   /** The key of a sound that is packed inside the gun, or null. */
   public String getSound(String name) {
      return this.sounds.get(name);
   }

   /** The same place in a model that is built around 8, 8, 8. */
   float[] aroundTheMiddle(float[] point) {
      return new float[]{point[0] + 8.0F - this.getCenter(), point[1], point[2]};
   }

   float getYAnchor() {
      return this.blockbenchYAnchor;
   }

   /** The pivot of a group, as if the model was built around 8, 8, 8, or null. */
   public float[] getPartOrigin(String name) {
      float[] origin = this.partOrigins.get(name);
      return origin == null ? null : this.aroundTheMiddle(origin);
   }

   private void readGlowTextures(JsonObject model) {
      JsonArray textures = array(model, "textures");
      if (textures == null) {
         return;
      }

      for (int index = 0; index < textures.size(); index++) {
         if (!textures.get(index).isJsonObject()) {
            continue;
         }

         JsonObject texture = textures.get(index).getAsJsonObject();
         byte[] image = index == 0 ? null : dataUrl(string(texture, "source", ""));
         if (!"emissive".equals(string(texture, "render_mode", "")) || index > 0 && image == null) {
            continue;
         }

         List<Face> faces = new ArrayList<>();

         for (Element element : this.elements) {
            for (Face face : element.faces.values()) {
               if (face.texture == index) {
                  faces.add(face);
               }
            }
         }

         float width = number(texture, "uv_width", 0.0F);
         float height = number(texture, "uv_height", 0.0F);
         GlowTexture glow = new GlowTexture(
            index, image, faces.isEmpty(), index > 0 && width > 0.0F ? width : (float)this.uvWidth, index > 0 && height > 0.0F ? height : (float)this.uvHeight
         );
         faces.forEach(face -> face.glow = glow);
         this.glowTextures.add(glow);
      }
   }

   private void readSounds(JsonObject model) {
      JsonObject packed = object(model, "gun_sounds");
      if (packed != null) {
         for (java.util.Map.Entry<String, JsonElement> sound : packed.entrySet()) {
            byte[] file = sound.getValue().isJsonPrimitive() && this.sounds.size() < 32 ? dataUrl(sound.getValue().getAsString()) : null;
            String key = file == null || file.length > 2097152 ? null : GunSounds.add(file);
            if (key != null) {
               this.sounds.put(sound.getKey(), key);
            }
         }
      }
   }

   private void readPartOrigins(JsonArray groups) {
      if (groups != null) {
         for (JsonElement element : groups) {
            if (element.isJsonObject()) {
               JsonObject group = element.getAsJsonObject();
               float[] origin = readVector(group, "origin", null);
               if (origin != null && !string(group, "name", "").isEmpty()) {
                  this.partOrigins.putIfAbsent(string(group, "name", ""), origin);
               }

               this.readPartOrigins(array(group, "children"));
            }
         }
      }
   }

   private static byte[] dataUrl(String url) {
      int comma = url.indexOf(";base64,");
      if (!url.startsWith("data:") || comma < 0) {
         return null;
      }

      try {
         return java.util.Base64.getMimeDecoder().decode(url.substring(comma + 8));
      } catch (IllegalArgumentException exception) {
         return null;
      }
   }

   public String getSuggestedTexturePath() {
      return this.suggestedTexturePath;
   }

   /** From Blockbench's pixels to where it is drawn, in blocks. */
   private float[] toScreenSpace(float[] point, boolean firstPerson, boolean preview, float scale, float[] translation) {
      if (this.sameAsBlockbench) {
         // What follows turns left and right around, like the original mod always did.
         point = new float[]{2.0F * this.getCenter() - point[0], point[1], point[2]};
      }

      if (this.blockbenchModel && firstPerson) {
         point = this.firstPersonDisplayTransform.applyToModelSpace(point);
      }

      if (firstPerson && scale != 1.0F) {
         point = scaleAround(point, this.blockbenchModel ? this.firstPersonDisplayTransform.getScaleOrigin() : BLOCKBENCH_DISPLAY_ORIGIN, scale);
      }

      float[] result = toRenderVertex(
         point, this.blockbenchModel, this.blockbenchYAnchor, preview ? this.blockbenchPreviewXAnchor : 8.0F, preview ? this.blockbenchPreviewZAnchor : 4.0F
      );
      if (preview && this.blockbenchModel && this.blockbenchPreviewFitScale != 1.0F) {
         result = scaleAround(result, this.blockbenchPreviewFitOrigin, this.blockbenchPreviewFitScale);
      }

      if (preview && this.blockbenchModel && this.blockbenchPreviewCenterYOffset != 0.0F) {
         result[1] += this.blockbenchPreviewCenterYOffset;
      }

      return firstPerson ? translateRenderVertex(result, translation) : result;
   }

   /** The middle of the gun from left to right. Models are built around 0 or around 8. */
   float getCenter() {
      float middle = this.blockbenchPreviewXAnchor;
      return Math.abs(middle) < 4.0F ? 0.0F : Math.abs(middle - 8.0F) < 4.0F ? 8.0F : middle;
   }

   boolean isSameAsBlockbench() {
      return this.sameAsBlockbench;
   }

   /** Groups that swing. */
   List<PartPhysics> getPhysics() {
      return this.physics;
   }

   private void weighPhysics() {
      if (!this.physics.isEmpty()) {
         List<float[]> middles = new ArrayList<>();
         List<List<GroupTransform>> chains = new ArrayList<>();

         for (Element element : this.elements) {
            middles.add(rotateElementVertex(
               new float[]{(element.from[0] + element.to[0]) / 2.0F, (element.from[1] + element.to[1]) / 2.0F, (element.from[2] + element.to[2]) / 2.0F}, element
            ));
            chains.add(element.groupTransforms);
         }

         PartPhysics.weigh(this.physics, middles, chains);
         // The other way of drawing swaps left and right, and then things would swing the wrong way.
         this.sameAsBlockbench = true;
      }
   }

   public List<SpecialPart> getSpecialParts() {
      return this.specialParts;
   }

   public boolean hasGlass() {
      return this.glass;
   }

   /** Everything see-through, after the solid parts of the gun: glass, light and then the player's hands. */
   void renderSpecialParts(
      MatrixStack stack, IRenderTypeBuffer buffers, ResourceLocation texture, int light, int overlay, Colour portal, boolean firstPerson, boolean preview, float scale, float[] translation, GunPose pose
   ) {
      SpecialRenderer.Placer placer = point -> this.toScreenSpace(point, firstPerson, preview, scale, translation);
      if (firstPerson) {
         for (SpecialPart part : this.specialParts) {
            if (part.kind == SpecialPart.Kind.HAND_RIGHT || part.kind == SpecialPart.Kind.HAND_LEFT) {
               SpecialRenderer.renderHand(part, pose, placer, stack, buffers, light);
            }
         }
      }

      if (this.glass) {
         IVertexBuilder builder = buffers.getBuffer(RenderType.entityTranslucent(texture));
         this.place(firstPerson, preview, scale, translation, pose);
         this.read(stack.last());

         for (Element element : this.elements) {
            if (element.glass && this.show(element)) {
               Colour colour = paint(element, Colour.WHITE, pose);

               for (Quad quad : element.quads) {
                  if (quad.face.glow == null) {
                     this.draw(element, quad, builder, light, overlay, colour);
                  }
               }
            }
         }
      }

      for (SpecialPart part : this.specialParts) {
         if (part.kind == SpecialPart.Kind.BEAM) {
            SpecialRenderer.renderBeam(part, pose, placer, stack, buffers, portal);
         } else if (part.kind == SpecialPart.Kind.HALO) {
            SpecialRenderer.renderHalo(part, pose, placer, stack, buffers, portal, preview);
         }
      }
   }

   private void readSpecialParts(JsonObject model) {
      Map<String, JsonObject> groups = new LinkedHashMap<>();
      JsonArray list = array(model, "groups");
      if (list != null) {
         for (JsonElement group : list) {
            if (group.isJsonObject() && string(group.getAsJsonObject(), "uuid", null) != null) {
               groups.put(string(group.getAsJsonObject(), "uuid", null), group.getAsJsonObject());
            }
         }
      }

      this.readSpecialParts(array(model, "outliner"), Collections.emptyList(), groups);

      for (Element element : this.elements) {
         this.glass |= element.glass;
      }

      // A colour changer is for everything inside it, and for what has the same name.
      for (SpecialPart changer : this.specialParts) {
         if (changer.kind != SpecialPart.Kind.COLOR) {
            continue;
         }

         for (SpecialPart part : this.specialParts) {
            if (part.kind != SpecialPart.Kind.COLOR && (part.name.equals(changer.name) || contains(part.chain, changer))) {
               part.changers = with(part.changers, changer);
            }
         }

         for (Element element : this.elements) {
            if (contains(element.groupTransforms, changer)) {
               element.changers = with(element.changers, changer);
            }
         }
      }
   }

   private static boolean contains(List<GroupTransform> chain, SpecialPart changer) {
      for (GroupTransform group : chain) {
         if (group.uuid != null && group.uuid.equals(changer.getUuid())) {
            return true;
         }
      }

      return false;
   }

   private static List<SpecialPart> with(List<SpecialPart> list, SpecialPart added) {
      List<SpecialPart> result = new ArrayList<>(list);
      result.add(added);
      return result;
   }

   private static Colour paint(Element element, Colour colour, GunPose pose) {
      if (element.changers.isEmpty() || pose == null) {
         return colour;
      }

      int color = SpecialPart.paint(colour.getIntR() << 16 | colour.getIntG() << 8 | colour.getIntB(), element.changers, pose);
      return new Colour(color >> 16 & 255, color >> 8 & 255, color & 255, colour.getIntA());
   }

   private void readSpecialParts(JsonArray nodes, List<GroupTransform> parents, Map<String, JsonObject> groups) {
      if (nodes == null) {
         return;
      }

      for (JsonElement node : nodes) {
         if (node.isJsonObject() && this.specialParts.size() < 64) {
            JsonObject group = groups.getOrDefault(string(node.getAsJsonObject(), "uuid", ""), node.getAsJsonObject());
            List<GroupTransform> chain = new ArrayList<>(parents);
            chain.add(readGroupTransform(group, true));
            PartPhysics swinging = this.physics.size() < PartPhysics.MOST ? PartPhysics.read(string(group, "name", ""), chain) : null;
            if (swinging != null) {
               swinging.model = this;
               this.physics.add(swinging);
            }

            SpecialPart part = SpecialPart.read(string(group, "name", ""), readVector(group, "origin", new float[]{0.0F, 0.0F, 0.0F}), chain);
            if (part != null) {
               part.model = this;
               if (part.kind == SpecialPart.Kind.HAND_RIGHT || part.kind == SpecialPart.Kind.HAND_LEFT) {
                  for (GunToggle toggle : this.toggles) {
                     toggle.setHand(part.getUuid());
                  }
               }

               this.specialParts.add(part);
            }

            this.readSpecialParts(array(node.getAsJsonObject(), "children"), chain, groups);
         }
      }
   }

   // ------------------------------------------------------------------ drawing

   /**
    * Works out once where every group is, instead of once for every corner of every cube. All passes that draw the same
    * gun in the same frame share it.
    */
   private void place(boolean firstPerson, boolean preview, float scale, float[] translation, GunPose pose) {
      if (this.nodes == null) {
         this.prepare();
      }

      if (pose != null && pose == this.placedPose && firstPerson == this.placedFirstPerson && preview == this.placedPreview) {
         return;
      }

      this.placedPose = pose;
      this.placedFirstPerson = firstPerson;
      this.placedPreview = preview;
      // Only moves, turns and scales, so four points are enough to know what it does to all others.
      float[] zero = this.toScreenSpace(new float[]{0.0F, 0.0F, 0.0F}, firstPerson, preview, scale, translation);

      for (int axis = 0; axis < 3; axis++) {
         float[] unit = new float[3];
         unit[axis] = 16.0F;
         unit = this.toScreenSpace(unit, firstPerson, preview, scale, translation);

         for (int row = 0; row < 3; row++) {
            this.screen[row * 4 + axis] = (unit[row] - zero[row]) / 16.0F;
         }
      }

      for (int row = 0; row < 3; row++) {
         this.screen[row * 4 + 3] = zero[row];
      }

      for (Node node : this.nodes) {
         GunPose.Bone bone = pose == null || node.group.changesColor ? null : pose.get(node.group.uuid);
         node.place(node.parent == null ? this.screen : node.parent.matrix, bone);
      }
   }

   /** What never changes: which group is inside which, and where the corners of the cubes are before anything moves. */
   private void prepare() {
      Map<GroupTransform, Node> known = new java.util.IdentityHashMap<>();
      List<Node> list = new ArrayList<>();

      for (Element element : this.elements) {
         Node node = null;

         for (GroupTransform group : element.groupTransforms) {
            Node inside = known.get(group);
            if (inside == null) {
               inside = new Node(group, node);
               known.put(group, inside);
               list.add(inside);
            }

            node = inside;
         }

         element.node = node;
         float[] map = buildCoordinateMap(element.from, element.to);
         List<Quad> quads = new ArrayList<>();

         for (java.util.Map.Entry<String, Face> entry : element.faces.entrySet()) {
            Direction side = direction(entry.getKey());
            if (side == null) {
               continue;
            }

            Face face = entry.getValue();
            Quad quad = new Quad(face, this.blockbenchModel ? 4.5E-4F + (float)(element.ordinal % 40) * 3.5E-5F + (float)side.get3DDataValue() * 6.0E-6F : 0.0F);
            BlockFaceUV uv = new BlockFaceUV(face.uv, face.rotationDegrees);

            for (int corner = 0; corner < 4; corner++) {
               VertexInformation vertex = FaceDirection.fromFacing(side).getVertexInfo(corner);
               float[] point = rotateElementVertex(new float[]{map[vertex.xFace], map[vertex.yFace], map[vertex.zFace]}, element);
               System.arraycopy(point, 0, quad.corners, corner * 3, 3);
               quad.uv[corner * 2] = uv.getU(corner) / (face.glow == null ? (float)this.uvWidth : face.glow.uvWidth);
               quad.uv[corner * 2 + 1] = uv.getV(corner) / (face.glow == null ? (float)this.uvHeight : face.glow.uvHeight);
            }

            quads.add(quad);
         }

         element.quads = quads.toArray(new Quad[0]);
         float[] first = rotateElementVertex(element.from.clone(), element);
         float[] last = rotateElementVertex(element.to.clone(), element);

         for (int axis = 0; axis < 3; axis++) {
            element.middle[axis] = (first[axis] + last[axis]) / 2.0F;
            element.across[axis] = last[axis] - first[axis];
         }
      }

      this.nodes = list.toArray(new Node[0]);
   }

   /**
    * Finds the cubes nobody can look through: six sides without a see-through pixel. Their sides that point away from the
    * player are always hidden.
    */
   void findSolid(net.minecraft.client.renderer.texture.NativeImage main, java.util.function.Function<GlowTexture, net.minecraft.client.renderer.texture.NativeImage> glowing) {
      if (main == this.solidFor) {
         return;
      }

      this.solidFor = main;

      for (Element element : this.elements) {
         boolean solid = !element.glass && element.faces.size() == 6;

         for (int axis = 0; axis < 3; axis++) {
            solid &= Math.abs(element.to[axis] - element.from[axis]) > 0.001F;
         }

         for (Face face : element.faces.values()) {
            if (solid) {
               GlowTexture glow = face.glow;
               solid = isSolid(
                  glow == null ? main : glowing.apply(glow), face.uv, glow == null ? (float)this.uvWidth : glow.uvWidth, glow == null ? (float)this.uvHeight : glow.uvHeight
               );
            }
         }

         element.solid = solid;
      }
   }

   private static boolean isSolid(net.minecraft.client.renderer.texture.NativeImage image, float[] uv, float width, float height) {
      if (image == null) {
         return false;
      }

      float x = (float)image.getWidth() / width;
      float y = (float)image.getHeight() / height;
      int left = (int)Math.floor((double)(Math.min(uv[0], uv[2]) * x + 0.01F));
      int top = (int)Math.floor((double)(Math.min(uv[1], uv[3]) * y + 0.01F));
      int right = Math.max(left + 1, (int)Math.ceil((double)(Math.max(uv[0], uv[2]) * x - 0.01F)));
      int bottom = Math.max(top + 1, (int)Math.ceil((double)(Math.max(uv[1], uv[3]) * y - 0.01F)));
      if (left < 0 || top < 0 || right > image.getWidth() || bottom > image.getHeight()) {
         return false;
      }

      for (int row = top; row < bottom; row++) {
         for (int column = left; column < right; column++) {
            // The game leaves out pixels below a tenth.
            if ((image.getPixelRGBA(column, row) >>> 24) < 26) {
               return false;
            }
         }
      }

      return true;
   }

   /** Whether a cube is worth drawing. Also gets ready to leave out its hidden sides. Needs {@link #place} and {@link #read} first. */
   private boolean show(Element element) {
      this.sides += element.quads.length;
      this.skipHidden = false;
      if (!this.leaveOut) {
         return true;
      }

      float[] m = element.node == null ? this.screen : element.node.matrix;
      float[] c = element.middle;
      float[] d = element.across;
      this.middleX = m[0] * c[0] + m[1] * c[1] + m[2] * c[2] + m[3];
      this.middleY = m[4] * c[0] + m[5] * c[1] + m[6] * c[2] + m[7];
      this.middleZ = m[8] * c[0] + m[9] * c[1] + m[10] * c[2] + m[11];
      float x = m[0] * d[0] + m[1] * d[1] + m[2] * d[2];
      float y = m[4] * d[0] + m[5] * d[1] + m[6] * d[2];
      float z = m[8] * d[0] + m[9] * d[1] + m[10] * d[2];
      float ex = this.middleX - this.eye[0];
      float ey = this.middleY - this.eye[1];
      float ez = this.middleZ - this.eye[2];
      this.skipHidden = element.solid;
      return x * x + y * y + z * z >= (ex * ex + ey * ey + ez * ez) * this.smallest;
   }

   /** @param allowed false for guns on the screen itself, which are not seen from one point */
   void startCounting(boolean allowed) {
      this.sides = 0;
      this.drawn = 0;
      this.leaveOut = allowed;
      if (allowed) {
         net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
         // How big a pixel of the screen is, one block away.
         double pixel = 2.0 * Math.tan(Math.toRadians(minecraft.options.fov) / 2.0) / (double)Math.max(1, minecraft.getWindow().getHeight());
         this.smallest = (float)(pixel * pixel);
      }
   }

   int getSides() {
      return this.sides;
   }

   int getDrawn() {
      return this.drawn;
   }

   int getCubes() {
      return this.elements.size();
   }

   int getGroups() {
      return this.nodes == null ? 0 : this.nodes.length;
   }

   /** Where the player looks from, in the same space as {@link #screen}. */
   private void findEye() {
      float[] v = this.view;
      float a = v[5] * v[10] - v[6] * v[9];
      float b = v[6] * v[8] - v[4] * v[10];
      float c = v[4] * v[9] - v[5] * v[8];
      float size = v[0] * a + v[1] * b + v[2] * c;
      if (Math.abs(size) < 1.0E-12F) {
         this.leaveOut = false;
         return;
      }

      float x = -v[3];
      float y = -v[7];
      float z = -v[11];
      this.eye[0] = (a * x + (v[2] * v[9] - v[1] * v[10]) * y + (v[1] * v[6] - v[2] * v[5]) * z) / size;
      this.eye[1] = (b * x + (v[0] * v[10] - v[2] * v[8]) * y + (v[2] * v[4] - v[0] * v[6]) * z) / size;
      this.eye[2] = (c * x + (v[1] * v[8] - v[0] * v[9]) * y + (v[0] * v[5] - v[1] * v[4]) * z) / size;
   }

   /** Copies the matrices of the game, so that no objects have to be made for every corner. */
   private void read(Entry entry) {
      for (int column = 0; column < 4; column++) {
         net.minecraft.util.math.vector.Vector4f point = new net.minecraft.util.math.vector.Vector4f(
            column == 0 ? 1.0F : 0.0F, column == 1 ? 1.0F : 0.0F, column == 2 ? 1.0F : 0.0F, column == 3 ? 1.0F : 0.0F
         );
         point.transform(entry.pose());
         this.view[column] = point.x();
         this.view[4 + column] = point.y();
         this.view[8 + column] = point.z();
         if (column < 3) {
            net.minecraft.util.math.vector.Vector3f normal = new net.minecraft.util.math.vector.Vector3f(
               column == 0 ? 1.0F : 0.0F, column == 1 ? 1.0F : 0.0F, column == 2 ? 1.0F : 0.0F
            );
            normal.transform(entry.normal());
            this.viewNormal[column] = normal.x();
            this.viewNormal[3 + column] = normal.y();
            this.viewNormal[6 + column] = normal.z();
         }
      }

      this.findEye();
   }

   /** Needs {@link #place} and {@link #read} first. */
   private void draw(Element element, Quad quad, IVertexBuilder builder, int light, int overlay, Colour colour) {
      float[] m = element.node == null ? this.screen : element.node.matrix;
      float[] p = this.points;

      for (int corner = 0; corner < 12; corner += 3) {
         float x = quad.corners[corner];
         float y = quad.corners[corner + 1];
         float z = quad.corners[corner + 2];
         p[corner] = m[0] * x + m[1] * y + m[2] * z + m[3];
         p[corner + 1] = m[4] * x + m[5] * y + m[6] * z + m[7];
         p[corner + 2] = m[8] * x + m[9] * y + m[10] * z + m[11];
      }

      float ax = p[3] - p[0];
      float ay = p[4] - p[1];
      float az = p[5] - p[2];
      float bx = p[6] - p[3];
      float by = p[7] - p[4];
      float bz = p[8] - p[5];
      float nx = ay * bz - az * by;
      float ny = az * bx - ax * bz;
      float nz = ax * by - ay * bx;
      float squared = nx * nx + ny * ny + nz * nz;
      // Parts that are scaled away or flat.
      if (squared < 1.0E-10F) {
         return;
      }

      float length = (float)Math.sqrt((double)squared);
      nx /= length;
      ny /= length;
      nz /= length;
      if (this.skipHidden) {
         float outside = nx * (p[0] - this.middleX) + ny * (p[1] - this.middleY) + nz * (p[2] - this.middleZ);
         float away = nx * (p[0] - this.eye[0]) + ny * (p[1] - this.eye[1]) + nz * (p[2] - this.eye[2]);
         if (outside >= 0.0F ? away > 0.0F : away < 0.0F) {
            return;
         }
      }

      this.drawn++;
      float[] v = this.view;
      float[] n = this.viewNormal;
      float normalX = n[0] * nx + n[1] * ny + n[2] * nz;
      float normalY = n[3] * nx + n[4] * ny + n[5] * nz;
      float normalZ = n[6] * nx + n[7] * ny + n[8] * nz;
      // The builder rounds down.
      float red = ((float)colour.getIntR() + 0.5F) / 255.0F;
      float green = ((float)colour.getIntG() + 0.5F) / 255.0F;
      float blue = ((float)colour.getIntB() + 0.5F) / 255.0F;
      float alpha = ((float)colour.getIntA() + 0.5F) / 255.0F;

      for (int corner = 0; corner < 4; corner++) {
         // Every face moves out by a hair, a different amount for each cube, so that faces in the same place do not
         // flicker. The amounts repeat after 40 cubes. Growing with every cube pulled big models visibly apart.
         float x = p[corner * 3] + nx * quad.bias;
         float y = p[corner * 3 + 1] + ny * quad.bias;
         float z = p[corner * 3 + 2] + nz * quad.bias;
         builder.vertex(
            v[0] * x + v[1] * y + v[2] * z + v[3],
            v[4] * x + v[5] * y + v[6] * z + v[7],
            v[8] * x + v[9] * y + v[10] * z + v[11],
            red, green, blue, alpha, quad.uv[corner * 2], quad.uv[corner * 2 + 1], overlay, light, normalX, normalY, normalZ
         );
      }
   }

   private static CustomPortalGunModel.Element readElement(JsonObject var0, List<CustomPortalGunModel.GroupTransform> var1, int var2) {
      float[] var3 = readVector(var0, "from", null);
      float[] var4 = readVector(var0, "to", null);
      if (var3 != null && var4 != null) {
         CustomPortalGunModel.ElementRotation var5 = CustomPortalGunModel.ElementRotation.NONE;
         JsonObject var6 = object(var0, "rotation");
         if (var6 != null) {
            float var7 = number(var6, "angle", 0.0F);
            String var8 = string(var6, "axis", "y").toLowerCase(Locale.ROOT);
            float[] var9 = readVector(var6, "origin", new float[]{8.0F, 8.0F, 8.0F});
            var5 = new CustomPortalGunModel.ElementRotation(var8, var7, var9);
         }

         LinkedHashMap var16 = new LinkedHashMap();
         JsonObject var17 = object(var0, "faces");
         if (var17 != null) {
            for (String var12 : FACE_NAMES) {
               JsonObject var13 = object(var17, var12);
               if (var13 != null) {
                  float[] var14 = readVector4(var13, "uv");
                  if (var14 != null) {
                     int var15 = (int)number(var13, "rotation", 0.0F);
                     var16.put(var12, new CustomPortalGunModel.Face(var14, var15));
                  }
               }
            }
         }

         return var16.isEmpty() ? null : new CustomPortalGunModel.Element(var3, var4, var5, var16, var2, false, var1 == null ? Collections.emptyList() : var1);
      } else {
         return null;
      }
   }

   private static CustomPortalGunModel.Element readBlockbenchElement(JsonObject var0, List<CustomPortalGunModel.GroupTransform> var1, int var2) {
      if (var0.has("export") && var0.get("export").isJsonPrimitive() && !var0.get("export").getAsBoolean()) {
         return null;
      } else if (var0.has("type") && var0.get("type").isJsonPrimitive() && !"cube".equals(var0.get("type").getAsString())) {
         return null;
      } else {
         float[] var3 = readVector(var0, "from", null);
         float[] var4 = readVector(var0, "to", null);
         if (var3 != null && var4 != null) {
            String var5 = string(var0, "name", "");
            float[] var6 = readVector(var0, "origin", new float[]{8.0F, 8.0F, 8.0F});
            float[] var7 = readVector(var0, "rotation", new float[]{0.0F, 0.0F, 0.0F});
            CustomPortalGunModel.ElementRotation var8 = new CustomPortalGunModel.ElementRotation(var7, var6);
            LinkedHashMap var9 = new LinkedHashMap();
            JsonObject var10 = object(var0, "faces");
            if (var10 != null) {
               for (String var14 : FACE_NAMES) {
                  JsonObject var15 = object(var10, var14);
                  if (var15 != null && !isNullTexture(var15)) {
                     float[] var16 = readVector4(var15, "uv");
                     if (var16 != null) {
                        int var17 = (int)number(var15, "rotation", 0.0F);
                        CustomPortalGunModel.Face face = new CustomPortalGunModel.Face(var16, var17);
                        face.texture = (int)number(var15, "texture", 0.0F);
                        var9.put(var14, face);
                     }
                  }
               }
            }

            if (var9.isEmpty()) {
               return null;
            }

            CustomPortalGunModel.Element element = new CustomPortalGunModel.Element(
               var3, var4, var8, var9, var2, isPortalColorElement(var5), "accent".equals(var5), var1 == null ? Collections.emptyList() : var1
            );
            element.glass = "glass".equalsIgnoreCase(var5.trim());
            return element;
         } else {
            return null;
         }
      }
   }

   private static boolean isNullTexture(JsonObject var0) {
      JsonElement var1 = var0.get("texture");
      return var1 != null && var1.isJsonNull();
   }

   private static boolean isBlockbenchModel(JsonObject var0, File var1) {
      String var2 = var1.getName().toLowerCase(Locale.ROOT);
      if (var2.endsWith(".bbmodel")) {
         return true;
      } else {
         JsonObject var3 = object(var0, "meta");
         return var3 != null && "java_block".equals(string(var3, "model_format", ""));
      }
   }

   /**
    * @param animated keep every group as a movable bone, nested exactly like in Blockbench. Models without animations
    *                 keep the original behaviour, where groups do not turn cubes that have a rotation of their own.
    */
   private static Map<Integer, List<CustomPortalGunModel.GroupTransform>> readGroups(JsonObject var0, boolean animated) {
      JsonArray var1 = array(var0, "groups");
      if (var1 == null && animated) {
         var1 = new JsonArray();
      }

      if (var1 == null) {
         return Collections.emptyMap();
      } else {
         LinkedHashMap var2 = new LinkedHashMap();
         LinkedHashMap var3 = new LinkedHashMap();

         for (JsonElement var5 : var1) {
            if (var5 != null && var5.isJsonObject()) {
               JsonObject var6 = var5.getAsJsonObject();
               String var7 = string(var6, "uuid", null);
               if (var7 != null && var7.length() > 0) {
                  var3.put(var7, var6);
               }

               if (!animated) {
                  collectGroupTransforms(var6, Collections.emptyList(), var2);
               }
            }
         }

         JsonArray var9 = array(var0, "outliner");
         if (var9 != null) {
            Map var10 = readElementUuidMap(var0);
            Map var11 = readElementRotationMap(var0);

            for (JsonElement var8 : var9) {
               collectOutlinerGroupTransforms(var8, Collections.emptyList(), var3, var10, var11, var2, animated);
            }
         }

         return var2;
      }
   }

   private static Map<String, Integer> readElementUuidMap(JsonObject var0) {
      JsonArray var1 = array(var0, "elements");
      if (var1 == null) {
         return Collections.emptyMap();
      } else {
         LinkedHashMap var2 = new LinkedHashMap();
         int var3 = 0;

         for (JsonElement var5 : var1) {
            if (var5 != null && var5.isJsonObject()) {
               String var6 = string(var5.getAsJsonObject(), "uuid", null);
               if (var6 != null && var6.length() > 0) {
                  var2.put(var6, Integer.valueOf(var3));
               }
            }

            var3++;
         }

         return var2;
      }
   }

   private static Map<String, Boolean> readElementRotationMap(JsonObject var0) {
      JsonArray var1 = array(var0, "elements");
      if (var1 == null) {
         return Collections.emptyMap();
      } else {
         LinkedHashMap var2 = new LinkedHashMap();

         for (JsonElement var4 : var1) {
            if (var4 != null && var4.isJsonObject()) {
               JsonObject var5 = var4.getAsJsonObject();
               String var6 = string(var5, "uuid", null);
               if (var6 != null && var6.length() > 0) {
                  var2.put(var6, Boolean.valueOf(hasElementRotation(var5)));
               }
            }
         }

         return var2;
      }
   }

   private static void collectOutlinerGroupTransforms(
      JsonElement var0,
      List<CustomPortalGunModel.GroupTransform> var1,
      Map<String, JsonObject> var2,
      Map<String, Integer> var3,
      Map<String, Boolean> var4,
      Map<Integer, List<CustomPortalGunModel.GroupTransform>> var5,
      boolean animated
   ) {
      if (var0 != null && !var0.isJsonNull()) {
         if (var0.isJsonPrimitive()) {
            String var13 = var0.getAsString();
            Integer var14 = var3.get(var13);
            boolean var15 = Boolean.TRUE.equals(var4.get(var13));
            if (var14 != null && !var1.isEmpty() && (animated || !var15)) {
               var5.put(var14, var1);
            }
         } else if (var0.isJsonObject()) {
            JsonObject var6 = var0.getAsJsonObject();
            String var7 = string(var6, "uuid", null);
            JsonObject var8 = var7 == null ? null : var2.get(var7);
            if (var8 == null && animated) {
               var8 = var6;
            }

            List<CustomPortalGunModel.GroupTransform> var9 = var1;
            if (var8 != null) {
               CustomPortalGunModel.GroupTransform var10 = readGroupTransform(var8, animated);
               if (var10 != null) {
                  var9 = new ArrayList<>(var1);
                  var9.add(var10);
               }
            }

            JsonArray var16 = array(var6, "children");
            if (var16 != null) {
               for (JsonElement var12 : var16) {
                  collectOutlinerGroupTransforms(var12, var9, var2, var3, var4, var5, animated);
               }
            }
         }
      }
   }

   private static boolean hasElementRotation(JsonObject var0) {
      float[] var1 = readVector(var0, "rotation", new float[]{0.0F, 0.0F, 0.0F});
      return var1[0] != 0.0F || var1[1] != 0.0F || var1[2] != 0.0F;
   }

   private static void collectGroupTransforms(
      JsonObject var0, List<CustomPortalGunModel.GroupTransform> var1, Map<Integer, List<CustomPortalGunModel.GroupTransform>> var2
   ) {
      List<CustomPortalGunModel.GroupTransform> var3 = var1;
      CustomPortalGunModel.GroupTransform var4 = readGroupTransform(var0, false);
      if (var4 != null) {
         var3 = new ArrayList<>(var1);
         var3.add(var4);
      }

      JsonArray var5 = array(var0, "children");
      if (var5 != null) {
         for (JsonElement var7 : var5) {
            if (var7 != null) {
               if (var7.isJsonPrimitive() && var7.getAsJsonPrimitive().isNumber()) {
                  var2.put(var7.getAsInt(), var3);
               } else if (var7.isJsonObject()) {
                  collectGroupTransforms(var7.getAsJsonObject(), var3, var2);
               }
            }
         }
      }
   }

   private static CustomPortalGunModel.GroupTransform readGroupTransform(JsonObject var0, boolean animated) {
      float[] var1 = readVector(var0, "rotation", new float[]{0.0F, 0.0F, 0.0F});
      if (!animated && var1[0] == 0.0F && var1[1] == 0.0F && var1[2] == 0.0F) {
         return null;
      } else {
         float[] var2 = readVector(var0, "origin", animated ? new float[]{0.0F, 0.0F, 0.0F} : new float[]{8.0F, 8.0F, 8.0F});
         CustomPortalGunModel.GroupTransform group = new CustomPortalGunModel.GroupTransform(string(var0, "uuid", null), var2, var1);
         group.changesColor = SpecialPart.changesColor(string(var0, "name", ""));
         return group;
      }
   }

   private static int[] readTextureSize(JsonObject var0) {
      JsonArray var1 = array(var0, "texture_size");
      if (var1 != null && var1.size() >= 2) {
         int var2 = Math.max(1, var1.get(0).getAsInt());
         int var3 = Math.max(1, var1.get(1).getAsInt());
         return new int[]{var2, var3};
      } else {
         return new int[]{16, 16};
      }
   }

   private static int[] readBlockbenchTextureSize(JsonObject var0) {
      JsonObject var1 = object(var0, "resolution");
      if (var1 != null) {
         int var2 = Math.max(1, (int)number(var1, "width", 16.0F));
         int var3 = Math.max(1, (int)number(var1, "height", 16.0F));
         return new int[]{var2, var3};
      } else {
         return readTextureSize(var0);
      }
   }

   private static CustomPortalGunModel.DisplayTransform readFirstPersonDisplayTransform(JsonObject var0) {
      JsonObject var1 = object(var0, "display");
      if (var1 == null) {
         return CustomPortalGunModel.DisplayTransform.NONE;
      } else {
         JsonObject var2 = object(var1, "firstperson_righthand");
         if (var2 == null) {
            var2 = object(var1, "firstperson_lefthand");
         }

         if (var2 == null) {
            return CustomPortalGunModel.DisplayTransform.NONE;
         } else {
            float[] var3 = readVector(var2, "rotation", new float[]{0.0F, 0.0F, 0.0F});
            float[] var4 = readVector(var2, "translation", new float[]{0.0F, 0.0F, 0.0F});
            float[] var5 = readVector(var2, "scale", new float[]{1.0F, 1.0F, 1.0F});
            return new CustomPortalGunModel.DisplayTransform(var3, var4, var5);
         }
      }
   }

   private static String readSuggestedTexturePath(JsonObject var0) {
      JsonElement var1 = var0.get("textures");
      if (var1 == null || var1.isJsonNull()) {
         return null;
      } else if (var1.isJsonArray()) {
         JsonArray var6 = var1.getAsJsonArray();
         if (var6.size() != 0 && var6.get(0).isJsonObject()) {
            JsonObject var7 = var6.get(0).getAsJsonObject();
            String var8 = string(var7, "name", null);
            return var8 != null && !var8.trim().isEmpty() ? textureReferenceToFile(var8) : null;
         } else {
            return null;
         }
      } else if (!var1.isJsonObject()) {
         return null;
      } else {
         JsonObject var2 = var1.getAsJsonObject();
         String var3 = null;
         if (var2.has("0")) {
            var3 = var2.get("0").getAsString();
         } else {
            for (java.util.Map.Entry var5 : var2.entrySet()) {
               if (!"particle".equals(var5.getKey()) && ((JsonElement)var5.getValue()).isJsonPrimitive()) {
                  var3 = ((JsonElement)var5.getValue()).getAsString();
                  break;
               }
            }
         }

         return textureReferenceToFile(var3);
      }
   }

   private static String textureReferenceToFile(String var0) {
      if (var0 != null && !var0.trim().isEmpty() && !var0.startsWith("#")) {
         String var1 = var0.trim().replace('\\', '/');
         int var2 = var1.indexOf(58);
         if (var2 >= 0) {
            var1 = var1.substring(var2 + 1);
         }

         if (var1.endsWith(".png")) {
            return var1.indexOf(47) >= 0 ? var1 : "textures/" + var1;
         } else if (var1.startsWith("textures/")) {
            return var1 + ".png";
         } else {
            int var3 = var1.lastIndexOf(47);
            String var4 = var3 >= 0 ? var1.substring(var3 + 1) : var1;
            return "textures/" + var4 + ".png";
         }
      } else {
         return null;
      }
   }

   private static boolean isPortalColorElement(String var0) {
      return "color".equals(var0);
   }

   private static float[] buildCoordinateMap(float[] var0, float[] var1) {
      float[] var2 = new float[Direction.values().length];
      var2[Direction.WEST.get3DDataValue()] = var0[0];
      var2[Direction.DOWN.get3DDataValue()] = var0[1];
      var2[Direction.NORTH.get3DDataValue()] = var0[2];
      var2[Direction.EAST.get3DDataValue()] = var1[0];
      var2[Direction.UP.get3DDataValue()] = var1[1];
      var2[Direction.SOUTH.get3DDataValue()] = var1[2];
      return var2;
   }

   private static Direction direction(String var0) {
      if ("north".equals(var0)) {
         return Direction.NORTH;
      } else if ("south".equals(var0)) {
         return Direction.SOUTH;
      } else if ("east".equals(var0)) {
         return Direction.EAST;
      } else if ("west".equals(var0)) {
         return Direction.WEST;
      } else if ("up".equals(var0)) {
         return Direction.UP;
      } else {
         return "down".equals(var0) ? Direction.DOWN : null;
      }
   }

   private static float[] rotateElementVertex(float[] var0, CustomPortalGunModel.Element var1) {
      CustomPortalGunModel.ElementRotation var2 = var1.rotation;
      if (var2 != CustomPortalGunModel.ElementRotation.NONE && !var2.isNone()) {
         float[] var3 = var0;
         if (var2.rotation[0] != 0.0F) {
            var3 = rotateAroundAxis(var0, var2.origin, "x", var2.rotation[0]);
         }

         if (var2.rotation[1] != 0.0F) {
            var3 = rotateAroundAxis(var3, var2.origin, "y", var2.rotation[1]);
         }

         if (var2.rotation[2] != 0.0F) {
            var3 = rotateAroundAxis(var3, var2.origin, "z", var2.rotation[2]);
         }

         return var3;
      } else {
         return var0;
      }
   }

   private static float[] applyGroupTransforms(float[] var0, List<CustomPortalGunModel.GroupTransform> var1) {
      if (var1.isEmpty()) {
         return var0;
      } else {
         float[] var2 = var0;

         for (int var3 = var1.size() - 1; var3 >= 0; var3--) {
            var2 = rotateAround(var2, var1.get(var3));
         }

         return var2;
      }
   }

   static float[] applyGroupTransforms(float[] vertex, List<CustomPortalGunModel.GroupTransform> groups, GunPose pose) {
      if (pose == null) {
         return applyGroupTransforms(vertex, groups);
      }

      for (int i = groups.size() - 1; i >= 0; i--) {
         CustomPortalGunModel.GroupTransform group = groups.get(i);
         GunPose.Bone bone = group.changesColor ? null : pose.get(group.uuid);
         if (bone == null) {
            vertex = rotateAround(vertex, group);
         } else {
            float[] origin = group.origin;
            float[] scaled = new float[3];
            float[] rotation = new float[3];

            for (int axis = 0; axis < 3; axis++) {
               scaled[axis] = origin[axis] + (vertex[axis] - origin[axis]) * bone.scale[axis];
               rotation[axis] = group.rotation[axis] + bone.rotation[axis];
            }

            vertex = rotateAround(scaled, new CustomPortalGunModel.GroupTransform(group.uuid, origin, rotation));
            vertex = new float[]{vertex[0] + bone.position[0], vertex[1] + bone.position[1], vertex[2] + bone.position[2]};
         }
      }

      return vertex;
   }

   private static float[] rotateAround(float[] var0, CustomPortalGunModel.GroupTransform var1) {
      float[] var2 = var0;
      if (var1.rotation[0] != 0.0F) {
         var2 = rotateAroundAxis(var0, var1.origin, "x", var1.rotation[0]);
      }

      if (var1.rotation[1] != 0.0F) {
         var2 = rotateAroundAxis(var2, var1.origin, "y", var1.rotation[1]);
      }

      if (var1.rotation[2] != 0.0F) {
         var2 = rotateAroundAxis(var2, var1.origin, "z", var1.rotation[2]);
      }

      return var2;
   }

   private static float[] scaleAround(float[] var0, float[] var1, float var2) {
      return new float[]{var1[0] + (var0[0] - var1[0]) * var2, var1[1] + (var0[1] - var1[1]) * var2, var1[2] + (var0[2] - var1[2]) * var2};
   }

   private static float[] translateRenderVertex(float[] var0, float[] var1) {
      if (var1 != null && var1.length >= 3) {
         return var1[0] == 0.0F && var1[1] == 0.0F && var1[2] == 0.0F
            ? var0
            : new float[]{var0[0] + var1[0] / 16.0F, var0[1] + var1[1] / 16.0F, var0[2] + var1[2] / 16.0F};
      } else {
         return var0;
      }
   }

   private static float[] rotateAroundAxis(float[] var0, float[] var1, String var2, float var3) {
      double var4 = Math.toRadians((double)var3);
      double var6 = Math.sin(var4);
      double var8 = Math.cos(var4);
      float var10 = var0[0] - var1[0];
      float var11 = var0[1] - var1[1];
      float var12 = var0[2] - var1[2];
      float var13 = var10;
      float var14 = var11;
      float var15 = var12;
      if ("x".equals(var2)) {
         var14 = (float)((double)var11 * var8 - (double)var12 * var6);
         var15 = (float)((double)var11 * var6 + (double)var12 * var8);
      } else if ("y".equals(var2)) {
         var13 = (float)((double)var10 * var8 + (double)var12 * var6);
         var15 = (float)((double)(-var10) * var6 + (double)var12 * var8);
      } else if ("z".equals(var2)) {
         var13 = (float)((double)var10 * var8 - (double)var11 * var6);
         var14 = (float)((double)var10 * var6 + (double)var11 * var8);
      }

      return new float[]{var13 + var1[0], var14 + var1[1], var15 + var1[2]};
   }

   private static float calculateBlockbenchYAnchor(List<CustomPortalGunModel.Element> var0) {
      float var1 = Float.NEGATIVE_INFINITY;

      for (CustomPortalGunModel.Element var3 : var0) {
         float[] var4 = buildCoordinateMap(var3.from, var3.to);

         for (int var5 = 0; var5 < 2; var5++) {
            for (int var6 = 0; var6 < 2; var6++) {
               for (int var7 = 0; var7 < 2; var7++) {
                  float[] var8 = new float[]{
                     var4[var5 == 0 ? Direction.WEST.get3DDataValue() : Direction.EAST.get3DDataValue()],
                     var4[var6 == 0 ? Direction.DOWN.get3DDataValue() : Direction.UP.get3DDataValue()],
                     var4[var7 == 0 ? Direction.NORTH.get3DDataValue() : Direction.SOUTH.get3DDataValue()]
                  };
                  float[] var9 = rotateElementVertex(var8, var3);
                  var9 = applyGroupTransforms(var9, var3.groupTransforms);
                  var1 = Math.max(var1, var9[1]);
               }
            }
         }
      }

      return var1 == Float.NEGATIVE_INFINITY ? 24.0F : 18.5F + var1;
   }

   private static float[] calculateBlockbenchPreviewAnchors(List<CustomPortalGunModel.Element> var0) {
      float var1 = Float.POSITIVE_INFINITY;
      float var2 = Float.NEGATIVE_INFINITY;
      float var3 = Float.POSITIVE_INFINITY;
      float var4 = Float.NEGATIVE_INFINITY;

      for (CustomPortalGunModel.Element var6 : var0) {
         float[] var7 = buildCoordinateMap(var6.from, var6.to);

         for (int var8 = 0; var8 < 2; var8++) {
            for (int var9 = 0; var9 < 2; var9++) {
               for (int var10 = 0; var10 < 2; var10++) {
                  float[] var11 = new float[]{
                     var7[var8 == 0 ? Direction.WEST.get3DDataValue() : Direction.EAST.get3DDataValue()],
                     var7[var9 == 0 ? Direction.DOWN.get3DDataValue() : Direction.UP.get3DDataValue()],
                     var7[var10 == 0 ? Direction.NORTH.get3DDataValue() : Direction.SOUTH.get3DDataValue()]
                  };
                  float[] var12 = rotateElementVertex(var11, var6);
                  var12 = applyGroupTransforms(var12, var6.groupTransforms);
                  var1 = Math.min(var1, var12[0]);
                  var2 = Math.max(var2, var12[0]);
                  var3 = Math.min(var3, var12[2]);
                  var4 = Math.max(var4, var12[2]);
               }
            }
         }
      }

      return var1 != Float.POSITIVE_INFINITY && var3 != Float.POSITIVE_INFINITY
         ? new float[]{(var1 + var2) * 0.5F, (var3 + var4) * 0.5F}
         : new float[]{8.0F, 4.0F};
   }

   private static float[] calculateBlockbenchPreviewFit(List<CustomPortalGunModel.Element> var0, float var1, float[] var2) {
      float var3 = Float.POSITIVE_INFINITY;
      float var4 = Float.POSITIVE_INFINITY;
      float var5 = Float.POSITIVE_INFINITY;
      float var6 = Float.NEGATIVE_INFINITY;
      float var7 = Float.NEGATIVE_INFINITY;
      float var8 = Float.NEGATIVE_INFINITY;

      for (CustomPortalGunModel.Element var10 : var0) {
         float[] var11 = buildCoordinateMap(var10.from, var10.to);

         for (int var12 = 0; var12 < 2; var12++) {
            for (int var13 = 0; var13 < 2; var13++) {
               for (int var14 = 0; var14 < 2; var14++) {
                  float[] var15 = new float[]{
                     var11[var12 == 0 ? Direction.WEST.get3DDataValue() : Direction.EAST.get3DDataValue()],
                     var11[var13 == 0 ? Direction.DOWN.get3DDataValue() : Direction.UP.get3DDataValue()],
                     var11[var14 == 0 ? Direction.NORTH.get3DDataValue() : Direction.SOUTH.get3DDataValue()]
                  };
                  float[] var16 = rotateElementVertex(var15, var10);
                  var16 = applyGroupTransforms(var16, var10.groupTransforms);
                  float[] var17 = toRenderVertex(var16, true, var1, var2[0], var2[1]);
                  var3 = Math.min(var3, var17[0]);
                  var4 = Math.min(var4, var17[1]);
                  var5 = Math.min(var5, var17[2]);
                  var6 = Math.max(var6, var17[0]);
                  var7 = Math.max(var7, var17[1]);
                  var8 = Math.max(var8, var17[2]);
               }
            }
         }
      }

      if (var3 != Float.POSITIVE_INFINITY && var4 != Float.POSITIVE_INFINITY && var5 != Float.POSITIVE_INFINITY) {
         float var18 = Math.max(var6 - var3, Math.max(var7 - var4, var8 - var5));
         float var19 = var18 <= 1.15F ? 1.0F : 1.15F / var18;
         float var20 = (var4 + var7) * 0.5F;
         float var21 = Math.abs(var20 - 1.35F) > 0.16F ? 1.35F - var20 : 0.0F;
         return new float[]{var19, (var3 + var6) * 0.5F, var20, (var5 + var8) * 0.5F, var21};
      } else {
         return new float[]{1.0F, 0.0F, 0.0F, 0.0F, 0.0F};
      }
   }

   static float[] toRenderVertex(float[] var0, boolean var1, float var2, float var3, float var4) {
      return new float[]{(var0[0] - var3) / 16.0F, (var1 ? var2 - var0[1] : var0[1] + 16.0F) / 16.0F, (var0[2] - var4) / 16.0F};
   }

   private static float[] readVector(JsonObject var0, String var1, float[] var2) {
      JsonArray var3 = array(var0, var1);
      return var3 != null && var3.size() >= 3 ? new float[]{var3.get(0).getAsFloat(), var3.get(1).getAsFloat(), var3.get(2).getAsFloat()} : var2;
   }

   private static float[] readVector4(JsonObject var0, String var1) {
      JsonArray var2 = array(var0, var1);
      return var2 != null && var2.size() >= 4
         ? new float[]{var2.get(0).getAsFloat(), var2.get(1).getAsFloat(), var2.get(2).getAsFloat(), var2.get(3).getAsFloat()}
         : null;
   }

   private static JsonObject object(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonObject() ? var2.getAsJsonObject() : null;
   }

   private static JsonArray array(JsonObject var0, String var1) {
      JsonElement var2 = var0.get(var1);
      return var2 != null && var2.isJsonArray() ? var2.getAsJsonArray() : null;
   }

   private static String string(JsonObject var0, String var1, String var2) {
      JsonElement var3 = var0.get(var1);
      return var3 != null && var3.isJsonPrimitive() ? var3.getAsString() : var2;
   }

   private static float number(JsonObject var0, String var1, float var2) {
      JsonElement var3 = var0.get(var1);
      return var3 != null && var3.isJsonPrimitive() ? var3.getAsFloat() : var2;
   }

   public void renderWithAccent(
      MatrixStack var1, IVertexBuilder var2, int var3, int var4, Colour var5, Colour var6, boolean var7, boolean var8, boolean var9, float var10, float[] var11, GunPose pose
   ) {
      this.place(var8, var9, var10, var11, pose);
      this.read(var1.last());

      for (CustomPortalGunModel.Element var16 : this.elements) {
         if (var16.glass || !this.show(var16)) {
            continue;
         }

         Colour var10000;
         label28: {
            if (var16.accentColored) {
               if (var6 != null) {
                  var10000 = var6;
                  break label28;
               }
            } else if (var16.portalColored && var5 != null) {
               var10000 = var5;
               break label28;
            }

            var10000 = Colour.WHITE;
         }

         Colour var17 = paint(var16, var10000, pose);
         int var18 = var16.portalColored && var7 ? LightTexture.pack(15, 15) : var3;

         for (Quad quad : var16.quads) {
            if (!var16.glass && quad.face.glow == null) {
               this.draw(var16, quad, var2, var18, var4, var17);
            }
         }
      }
   }

   /** Draws what a glowing texture is on: its own faces, or the whole gun if it is a glow map. */
   public void renderGlow(
      GlowTexture glow, MatrixStack stack, IVertexBuilder builder, int overlay, Colour portal, Colour accent, boolean firstPerson, boolean preview, float scale, float[] translation, GunPose pose
   ) {
      this.place(firstPerson, preview, scale, translation, pose);
      this.read(stack.last());

      for (Element element : this.elements) {
         if (!glow.overlay && !element.hasGlow(glow)) {
            continue;
         }

         int before = this.sides;
         boolean visible = this.show(element);
         // Its sides have been counted already.
         this.sides = before;
         if (!visible) {
            continue;
         }

         Colour colour = element.accentColored ? accent : element.portalColored ? portal : null;
         colour = paint(element, colour == null ? Colour.WHITE : colour, pose);

         for (Quad quad : element.quads) {
            if (glow.overlay ? quad.face.glow == null : quad.face.glow == glow) {
               this.draw(element, quad, builder, LightTexture.pack(15, 15), overlay, colour);
            }
         }
      }
   }

   private static final class DisplayTransform {
      static final CustomPortalGunModel.DisplayTransform NONE = new CustomPortalGunModel.DisplayTransform(
         new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}
      );
      private final float[] rotation;
      private final float[] translation;
      private final float[] scale;

      DisplayTransform(float[] var1, float[] var2, float[] var3) {
         this.rotation = var1;
         this.translation = var2;
         this.scale = var3;
      }

      float[] applyToModelSpace(float[] var1) {
         float[] var2 = new float[]{
            (var1[0] - CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[0]) * this.scale[0] * 0.6666667F,
            (var1[1] - CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[1]) * this.scale[1] * 0.6666667F,
            (var1[2] - CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[2]) * this.scale[2] * 0.6666667F
         };
         if (this.rotation[2] != 0.0F) {
            var2 = rotateLocalAroundAxis(var2, "z", this.rotation[2]);
         }

         if (this.rotation[1] != 0.0F) {
            var2 = rotateLocalAroundAxis(var2, "y", this.rotation[1]);
         }

         if (this.rotation[0] != 0.0F) {
            var2 = rotateLocalAroundAxis(var2, "x", this.rotation[0]);
         }

         return new float[]{
            var2[0] + CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[0] + this.translation[0],
            var2[1] + CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[1] + this.translation[1],
            var2[2] + CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[2] + this.translation[2]
         };
      }

      float[] getScaleOrigin() {
         return new float[]{
            CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[0] + this.translation[0],
            CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[1] + this.translation[1],
            CustomPortalGunModel.BLOCKBENCH_DISPLAY_ORIGIN[2] + this.translation[2]
         };
      }

      private static float[] rotateLocalAroundAxis(float[] var0, String var1, float var2) {
         double var3 = Math.toRadians((double)var2);
         double var5 = Math.sin(var3);
         double var7 = Math.cos(var3);
         float var9 = var0[0];
         float var10 = var0[1];
         float var11 = var0[2];
         float var12 = var9;
         float var13 = var10;
         float var14 = var11;
         if ("x".equals(var1)) {
            var13 = (float)((double)var10 * var7 - (double)var11 * var5);
            var14 = (float)((double)var10 * var5 + (double)var11 * var7);
         } else if ("y".equals(var1)) {
            var12 = (float)((double)var9 * var7 + (double)var11 * var5);
            var14 = (float)((double)(-var9) * var5 + (double)var11 * var7);
         } else if ("z".equals(var1)) {
            var12 = (float)((double)var9 * var7 - (double)var10 * var5);
            var13 = (float)((double)var9 * var5 + (double)var10 * var7);
         }

         return new float[]{var12, var13, var14};
      }
   }

   private static final class Element {
      final float[] from;
      final float[] to;
      final CustomPortalGunModel.ElementRotation rotation;
      final Map<String, CustomPortalGunModel.Face> faces;
      final int ordinal;
      final boolean portalColored;
      final List<CustomPortalGunModel.GroupTransform> groupTransforms;
      final boolean accentColored;
      /** Drawn after the rest, so that half see-through pixels really show what is behind them. */
      boolean glass;
      Node node;
      Quad[] quads;
      List<SpecialPart> changers = Collections.emptyList();
      /** Nothing behind it can be seen through it, see {@link #findSolid}. */
      boolean solid;
      final float[] middle = new float[3];
      /** From one corner to the opposite one. */
      final float[] across = new float[3];

      boolean hasGlow(GlowTexture glow) {
         for (Quad quad : this.quads) {
            if (quad.face.glow == glow) {
               return true;
            }
         }

         return false;
      }

      Element(
         float[] var1,
         float[] var2,
         CustomPortalGunModel.ElementRotation var3,
         Map<String, CustomPortalGunModel.Face> var4,
         int var5,
         boolean var6,
         List<CustomPortalGunModel.GroupTransform> var7
      ) {
         this(var1, var2, var3, var4, var5, var6, false, var7);
      }

      Element(
         float[] var1,
         float[] var2,
         CustomPortalGunModel.ElementRotation var3,
         Map<String, CustomPortalGunModel.Face> var4,
         int var5,
         boolean var6,
         boolean var7,
         List<CustomPortalGunModel.GroupTransform> var8
      ) {
         this.from = var1;
         this.to = var2;
         this.rotation = var3;
         this.faces = var4;
         this.ordinal = var5;
         this.portalColored = var6;
         this.groupTransforms = var8;
         this.accentColored = var7;
      }
   }

   /** One face, ready to be moved to where it is drawn. */
   private static final class Quad {
      final Face face;
      final float bias;
      final float[] corners = new float[12];
      final float[] uv = new float[8];

      Quad(Face face, float bias) {
         this.face = face;
         this.bias = bias;
      }
   }

   /** A group and where it is in this frame: three rows of four numbers. */
   private static final class Node {
      final GroupTransform group;
      final Node parent;
      final float[] matrix = new float[12];

      Node(GroupTransform group, Node parent) {
         this.group = group;
         this.parent = parent;
      }

      /** Around the pivot: scale, then turn around X, Y and Z. Then move. The same as {@link #applyGroupTransforms}. */
      void place(float[] outer, GunPose.Bone bone) {
         float[] rest = this.group.rotation;
         double x = Math.toRadians((double)(bone == null ? rest[0] : rest[0] + bone.rotation[0]));
         double y = Math.toRadians((double)(bone == null ? rest[1] : rest[1] + bone.rotation[1]));
         double z = Math.toRadians((double)(bone == null ? rest[2] : rest[2] + bone.rotation[2]));
         double sx = Math.sin(x);
         double cx = Math.cos(x);
         double sy = Math.sin(y);
         double cy = Math.cos(y);
         double sz = Math.sin(z);
         double cz = Math.cos(z);
         double kx = bone == null ? 1.0 : (double)bone.scale[0];
         double ky = bone == null ? 1.0 : (double)bone.scale[1];
         double kz = bone == null ? 1.0 : (double)bone.scale[2];
         double m00 = cz * cy * kx;
         double m01 = (cz * sy * sx - sz * cx) * ky;
         double m02 = (cz * sy * cx + sz * sx) * kz;
         double m10 = sz * cy * kx;
         double m11 = (sz * sy * sx + cz * cx) * ky;
         double m12 = (sz * sy * cx - cz * sx) * kz;
         double m20 = -sy * kx;
         double m21 = cy * sx * ky;
         double m22 = cy * cx * kz;
         float[] o = this.group.origin;
         double m03 = (double)o[0] - m00 * (double)o[0] - m01 * (double)o[1] - m02 * (double)o[2];
         double m13 = (double)o[1] - m10 * (double)o[0] - m11 * (double)o[1] - m12 * (double)o[2];
         double m23 = (double)o[2] - m20 * (double)o[0] - m21 * (double)o[1] - m22 * (double)o[2];
         if (bone != null) {
            m03 += (double)bone.position[0];
            m13 += (double)bone.position[1];
            m23 += (double)bone.position[2];
         }

         for (int row = 0; row < 12; row += 4) {
            double a = (double)outer[row];
            double b = (double)outer[row + 1];
            double c = (double)outer[row + 2];
            this.matrix[row] = (float)(a * m00 + b * m10 + c * m20);
            this.matrix[row + 1] = (float)(a * m01 + b * m11 + c * m21);
            this.matrix[row + 2] = (float)(a * m02 + b * m12 + c * m22);
            this.matrix[row + 3] = (float)(a * m03 + b * m13 + c * m23 + (double)outer[row + 3]);
         }
      }
   }

   private static final class ElementRotation {
      static final CustomPortalGunModel.ElementRotation NONE = new CustomPortalGunModel.ElementRotation(
         new float[]{0.0F, 0.0F, 0.0F}, new float[]{8.0F, 8.0F, 8.0F}
      );
      final float[] rotation;
      final float[] origin;

      ElementRotation(String var1, float var2, float[] var3) {
         this.rotation = new float[]{0.0F, 0.0F, 0.0F};
         if ("x".equals(var1)) {
            this.rotation[0] = var2;
         } else if ("y".equals(var1)) {
            this.rotation[1] = var2;
         } else if ("z".equals(var1)) {
            this.rotation[2] = var2;
         }

         this.origin = var3;
      }

      ElementRotation(float[] var1, float[] var2) {
         this.rotation = var1;
         this.origin = var2;
      }

      boolean isNone() {
         return this.rotation[0] == 0.0F && this.rotation[1] == 0.0F && this.rotation[2] == 0.0F;
      }
   }

   private static final class Face {
      final float[] uv;
      final int rotationDegrees;
      int texture;
      GlowTexture glow;

      Face(float[] var1, int var2) {
         this.uv = var1;
         this.rotationDegrees = var2;
      }
   }

   static final class GroupTransform {
      final String uuid;
      final float[] origin;
      final float[] rotation;

      /** Animating it changes a colour and moves nothing, see {@link SpecialPart}. */
      boolean changesColor;

      GroupTransform(String uuid, float[] var1, float[] var2) {
         this.uuid = uuid;
         this.origin = var1;
         this.rotation = var2;
      }
   }
}
