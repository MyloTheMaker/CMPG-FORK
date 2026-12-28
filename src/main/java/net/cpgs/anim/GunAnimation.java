package net.cpgs.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * One animation in Blockbench's project format, played back the way Blockbench previews it.
 * Supports position, rotation and scale with linear, smooth (catmullrom), bezier and step keyframes, and formulas in them.
 */
public final class GunAnimation {
   private static final float EPSILON = 1.0F / 1200.0F;
   private final float length;
   private final String loop;
   private final List<Track> tracks;
   private final List<GunEffect> effects;
   /** Hands are only somewhere while this is playing. A toggle that is done would push them around otherwise. */
   private final java.util.Set<String> hands = new java.util.HashSet<>();

   private GunAnimation(float length, String loop, List<Track> tracks, List<GunEffect> effects) {
      this.length = length;
      this.loop = loop;
      this.tracks = tracks;
      this.effects = effects;
   }

   void setHand(String bone) {
      this.hands.add(bone);
   }

   public float getLength() {
      return this.length;
   }

   public boolean isLooping() {
      return "loop".equals(this.loop);
   }

   public boolean isHeld() {
      return "hold".equals(this.loop);
   }

   /** Finds the bone an animator belongs to. Returns the bone's UUID, or null if the model has no such bone. */
   public interface BoneResolver {
      String resolve(String animatorUuid, String animatorName);
   }

   /**
    * @param json       a Blockbench "animations" array, or an object containing one
    * @param legacyAxes true for projects older than format 5.0, which stored X/Y rotation and X position negated
    */
   public static Map<GunAction, GunAnimation> readAll(JsonElement json, boolean legacyAxes, BoneResolver bones) {
      if (json != null && json.isJsonObject()) {
         json = json.getAsJsonObject().get("animations");
      }

      if (json == null || !json.isJsonArray()) {
         return Collections.emptyMap();
      }

      Map<GunAction, GunAnimation> result = new EnumMap<>(GunAction.class);

      for (JsonElement element : json.getAsJsonArray()) {
         if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            String name = string(object, "name", null);
            GunAction action = GunToggle.isToggle(name) ? null : GunAction.fromAnimationName(name);
            if (action != null) {
               GunAnimation animation = read(object, legacyAxes, bones);
               if (animation.length > 0.0F) {
                  result.put(action, animation);
               }
            }
         }
      }

      return result;
   }

   static GunAnimation read(JsonObject json, boolean legacyAxes, BoneResolver bones) {
      List<Track> tracks = new ArrayList<>();
      List<GunEffect> effects = new ArrayList<>();
      float lastKeyframe = 0.0F;
      JsonElement animators = json.get("animators");
      if (animators != null && animators.isJsonObject()) {
         for (Map.Entry<String, JsonElement> entry : animators.getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonObject()) {
               continue;
            }

            JsonObject animator = entry.getValue().getAsJsonObject();
            JsonElement keyframes = animator.get("keyframes");
            if ("effect".equals(string(animator, "type", "")) && keyframes != null && keyframes.isJsonArray()) {
               for (JsonElement keyframe : keyframes.getAsJsonArray()) {
                  if (keyframe.isJsonObject() && keyframe.getAsJsonObject().get("data_points") instanceof JsonArray) {
                     float time = number(keyframe.getAsJsonObject().get("time"), 0.0F);

                     for (JsonElement point : keyframe.getAsJsonObject().getAsJsonArray("data_points")) {
                        GunEffect effect = GunEffect.read(string(keyframe.getAsJsonObject(), "channel", ""), time, point);
                        if (effect != null) {
                           effects.add(effect);
                           lastKeyframe = Math.max(lastKeyframe, time);
                        }
                     }
                  }
               }

               continue;
            }

            if (!"bone".equals(string(animator, "type", "bone")) || keyframes == null || !keyframes.isJsonArray()) {
               continue;
            }

            String bone = bones.resolve(entry.getKey(), string(animator, "name", null));
            if (bone == null) {
               continue;
            }

            for (Channel channel : Channel.values()) {
               List<Keyframe> list = readKeyframes(keyframes.getAsJsonArray(), channel, legacyAxes);
               if (!list.isEmpty()) {
                  lastKeyframe = Math.max(lastKeyframe, list.get(list.size() - 1).time);
                  tracks.add(new Track(bone, channel, list));
               }
            }
         }
      }

      float length = number(json.get("length"), 0.0F);
      return new GunAnimation(length > 0.0F ? length : lastKeyframe, string(json, "loop", "once").toLowerCase(Locale.ROOT), tracks, effects);
   }

   private static List<Keyframe> readKeyframes(JsonArray json, Channel channel, boolean legacyAxes) {
      List<Keyframe> keyframes = new ArrayList<>();

      for (JsonElement element : json) {
         if (element.isJsonObject() && channel.key.equals(string(element.getAsJsonObject(), "channel", ""))) {
            keyframes.add(new Keyframe(element.getAsJsonObject(), channel, legacyAxes));
         }
      }

      keyframes.sort(Comparator.comparingDouble(keyframe -> keyframe.time));
      return keyframes;
   }

   /** Reports the sounds and particles that are due after the first and up to the second time, both in seconds since the start. */
   void effectsBetween(double before, double now, boolean loops, Consumer<GunEffect> output) {
      if (this.effects.isEmpty() || now - before > 1.0) {
         return;
      }

      for (GunEffect effect : this.effects) {
         double due = (double)effect.time;
         if (loops && this.length > 0.0F) {
            double round = Math.floor((now - due) / (double)this.length);
            if (round < 0.0) {
               continue;
            }

            due += round * (double)this.length;
         }

         if (due > before && due <= now) {
            output.accept(effect);
         }
      }
   }

   /** Adds this animation at the given time (seconds) on top of the pose. */
   void addTo(GunPose pose, float time) {
      this.addTo(pose, time, 1.0F);
   }

   /** @param weight 1 for all of it, less to fade it out */
   void addTo(GunPose pose, float time, float weight) {
      this.addTo(pose, time, weight, weight);
   }

   /** @param presence whether the parts it moves count as being animated */
   void addTo(GunPose pose, float time, float weight, float presence) {
      GunInputs.setAnimTime(time);
      float[] values = new float[3];
      boolean looping = this.isLooping();

      for (Track track : this.tracks) {
         if (presence <= 0.0F && this.hands.contains(track.bone)) {
            continue;
         }

         GunPose.Bone bone = pose.getOrCreate(track.bone);
         bone.presence = Math.max(bone.presence, presence);
         track.sample(time, looping, values);

         for (int axis = 0; axis < 3; axis++) {
            float value = values[axis];
            if (track.channel == Channel.ROTATION) {
               bone.rotation[axis] += value * weight;
            } else if (track.channel == Channel.POSITION) {
               bone.position[axis] += value * weight;
            } else {
               bone.scale[axis] *= weight == 1.0F ? value : 1.0F + (value - 1.0F) * weight;
            }
         }
      }
   }

   private enum Channel {
      ROTATION("rotation", 0.0F),
      POSITION("position", 0.0F),
      SCALE("scale", 1.0F);

      final String key;
      final float neutral;

      Channel(String key, float neutral) {
         this.key = key;
         this.neutral = neutral;
      }

      float legacySign(int axis) {
         return this == ROTATION && axis < 2 || this == POSITION && axis == 0 ? -1.0F : 1.0F;
      }
   }

   private static final class Track {
      final String bone;
      final Channel channel;
      final List<Keyframe> keyframes;

      Track(String bone, Channel channel, List<Keyframe> keyframes) {
         this.bone = bone;
         this.channel = channel;
         this.keyframes = keyframes;
      }

      /** Finds the place once for all three axes. Some tracks have hundreds of keyframes. */
      void sample(float time, boolean looping, float[] result) {
         int next = 0;
         int end = this.keyframes.size();

         while (next < end) {
            int middle = next + end >>> 1;
            if (this.keyframes.get(middle).time < time - EPSILON) {
               next = middle + 1;
            } else {
               end = middle;
            }
         }

         for (int axis = 0; axis < 3; axis++) {
            result[axis] = this.sample(next, time, axis, looping);
         }
      }

      private float sample(int next, float time, int axis, boolean looping) {
         if (next == this.keyframes.size()) {
            return this.keyframes.get(next - 1).post(axis);
         }

         Keyframe after = this.keyframes.get(next);
         if (Math.abs(after.time - time) <= EPSILON) {
            return after.time < time ? after.post(axis) : after.pre(axis);
         }

         if (next == 0) {
            return after.pre(axis);
         }

         Keyframe before = this.keyframes.get(next - 1);
         float alpha = (time - before.time) / (after.time - before.time);
         if ("step".equals(before.interpolation)) {
            return before.post(axis);
         } else if ("catmullrom".equals(before.interpolation) || "catmullrom".equals(after.interpolation)) {
            return this.catmullRom(next - 1, alpha, axis, looping);
         } else if ("bezier".equals(before.interpolation) || "bezier".equals(after.interpolation)) {
            return bezier(before, after, time, axis);
         } else {
            return before.post(axis) + (after.pre(axis) - before.post(axis)) * alpha;
         }
      }

      private float catmullRom(int index, float t, int axis, boolean looping) {
         int size = this.keyframes.size();
         Keyframe before = this.keyframes.get(index);
         Keyframe after = this.keyframes.get(index + 1);
         Keyframe first = index > 0 ? this.keyframes.get(index - 1) : (looping && size >= 3 ? this.keyframes.get(size - 2) : null);
         Keyframe last = index + 2 < size ? this.keyframes.get(index + 2) : (looping && size >= 3 ? this.keyframes.get(1) : null);
         float p1 = before.post(axis);
         float p2 = after.pre(axis);
         float p0 = first != null && !before.split ? first.post(axis) : p1;
         float p3 = last != null && !after.split ? last.pre(axis) : p2;
         float v0 = (p2 - p0) * 0.5F;
         float v1 = (p3 - p1) * 0.5F;
         return (2.0F * p1 - 2.0F * p2 + v0 + v1) * t * t * t + (-3.0F * p1 + 3.0F * p2 - 2.0F * v0 - v1) * t * t + v0 * t + p1;
      }

      private static float bezier(Keyframe before, Keyframe after, float time, int axis) {
         float gap = after.time - before.time;
         boolean curveOut = "bezier".equals(before.interpolation);
         boolean curveIn = "bezier".equals(after.interpolation);
         float x1 = curveOut ? clamp(before.rightTime[axis], 0.0F, gap) : 0.0F;
         float x2 = gap + (curveIn ? clamp(after.leftTime[axis], -gap, 0.0F) : 0.0F);
         float y0 = before.post(axis);
         float y3 = after.pre(axis);
         float y1 = y0 + (curveOut ? before.rightValue[axis] : 0.0F);
         float y2 = y3 + (curveIn ? after.leftValue[axis] : 0.0F);
         float target = time - before.time;
         float low = 0.0F;
         float high = 1.0F;

         for (int i = 0; i < 20; i++) {
            float middle = (low + high) * 0.5F;
            if (cubic(0.0F, x1, x2, gap, middle) < target) {
               low = middle;
            } else {
               high = middle;
            }
         }

         return cubic(y0, y1, y2, y3, (low + high) * 0.5F);
      }

      private static float cubic(float a, float b, float c, float d, float t) {
         float u = 1.0F - t;
         return u * u * u * a + 3.0F * u * u * t * b + 3.0F * u * t * t * c + t * t * t * d;
      }
   }

   private static final class Keyframe {
      final float time;
      final String interpolation;
      /** Value when approached from the left and when leaving to the right. They differ only on split keyframes. */
      private final float[] pre = new float[3];
      private final float[] post = new float[3];
      /** Null for plain numbers. */
      private final Formula[] preFormula = new Formula[3];
      private final Formula[] postFormula = new Formula[3];
      final boolean split;
      final float[] leftTime;
      final float[] leftValue;
      final float[] rightTime;
      final float[] rightValue;

      Keyframe(JsonObject json, Channel channel, boolean legacyAxes) {
         this.time = number(json.get("time"), 0.0F);
         this.interpolation = string(json, "interpolation", "linear").intern();
         JsonElement points = json.get("data_points");
         JsonArray array = points != null && points.isJsonArray() ? points.getAsJsonArray() : new JsonArray();
         JsonElement first = array.size() > 0 ? array.get(0) : json;
         this.split = array.size() > 1;
         readPoint(first, channel, legacyAxes, this.pre, this.preFormula);
         readPoint(this.split ? array.get(1) : first, channel, legacyAxes, this.post, this.postFormula);
         this.leftTime = readHandle(json, "bezier_left_time", -0.1F, channel, false);
         this.leftValue = readHandle(json, "bezier_left_value", 0.0F, channel, legacyAxes);
         this.rightTime = readHandle(json, "bezier_right_time", 0.1F, channel, false);
         this.rightValue = readHandle(json, "bezier_right_value", 0.0F, channel, legacyAxes);
      }

      float pre(int axis) {
         return this.preFormula[axis] == null ? this.pre[axis] : (float)this.preFormula[axis].get();
      }

      float post(int axis) {
         return this.postFormula[axis] == null ? this.post[axis] : (float)this.postFormula[axis].get();
      }

      private static void readPoint(JsonElement json, Channel channel, boolean legacyAxes, float[] numbers, Formula[] formulas) {
         String[] axes = new String[]{"x", "y", "z"};

         for (int axis = 0; axis < 3; axis++) {
            JsonElement value = json.isJsonObject() ? json.getAsJsonObject().get(axes[axis]) : null;
            float sign = legacyAxes ? channel.legacySign(axis) : 1.0F;
            numbers[axis] = channel.neutral;
            String text = value != null && value.isJsonPrimitive() ? value.getAsString().trim() : "";
            if (text.isEmpty()) {
               continue;
            }

            try {
               float number = Float.parseFloat(text);
               if (!Float.isNaN(number) && !Float.isInfinite(number)) {
                  numbers[axis] = number * sign;
               }
            } catch (NumberFormatException notPlain) {
               try {
                  Formula formula = Formula.parse(text);
                  formulas[axis] = sign < 0.0F ? () -> -formula.get() : formula;
               } catch (IllegalArgumentException exception) {
                  System.err.println("[CPGS] Could not read the formula \"" + text + "\" of a gun animation: " + exception.getMessage());
               }
            }
         }
      }

      private static float[] readHandle(JsonObject json, String name, float fallback, Channel channel, boolean legacyAxes) {
         float[] result = new float[]{fallback, fallback, fallback};
         JsonElement element = json.get(name);
         if (element != null && element.isJsonArray()) {
            for (int axis = 0; axis < 3 && axis < element.getAsJsonArray().size(); axis++) {
               float value = number(element.getAsJsonArray().get(axis), fallback);
               result[axis] = legacyAxes ? value * channel.legacySign(axis) : value;
            }
         }

         return result;
      }
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private static String string(JsonObject json, String name, String fallback) {
      JsonElement element = json.get(name);
      return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
   }

   /** Blockbench stores numbers as numbers or as text. */
   private static float number(JsonElement element, float fallback) {
      if (element == null || !element.isJsonPrimitive()) {
         return fallback;
      }

      String text = element.getAsString().trim();
      if (text.isEmpty()) {
         return fallback;
      }

      try {
         float value = Float.parseFloat(text);
         return Float.isNaN(value) || Float.isInfinite(value) ? fallback : value;
      } catch (NumberFormatException exception) {
         System.err.println("[CPGS] Expected a plain number in a gun animation, not '" + text + "'");
         return fallback;
      }
   }
}
