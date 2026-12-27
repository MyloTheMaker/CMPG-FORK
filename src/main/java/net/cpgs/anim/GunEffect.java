package net.cpgs.anim;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * A sound or particle keyframe from the "Effects" row of a Blockbench animation. Count, spread, speed, volume and pitch
 * are extras of the gun animator, Blockbench itself only knows the name and the locator.
 */
public final class GunEffect {
   public final float time;
   public final boolean sound;
   public final String name;
   /** The group it comes from, or empty for the front of the gun. */
   public final String locator;
   public final float volume;
   public final float pitch;
   public final int count;
   public final float spread;
   public final float speed;

   private GunEffect(float time, boolean sound, JsonObject point) {
      this.time = time;
      this.sound = sound;
      this.name = text(point, "effect").trim();
      this.locator = text(point, "locator").trim();
      this.volume = number(point, "volume", 1.0F, 0.0F, 2.0F);
      this.pitch = number(point, "pitch", 1.0F, 0.5F, 2.0F);
      this.count = (int)number(point, "count", 6.0F, 1.0F, 40.0F);
      this.spread = number(point, "spread", 0.08F, 0.0F, 2.0F);
      this.speed = number(point, "speed", 0.02F, 0.0F, 2.0F);
   }

   /** Returns null if the keyframe is neither a sound nor a particle, or has no name. */
   static GunEffect read(String channel, float time, JsonElement point) {
      boolean sound = "sound".equals(channel);
      if (!sound && !"particle".equals(channel) || point == null || !point.isJsonObject()) {
         return null;
      }

      GunEffect effect = new GunEffect(time, sound, point.getAsJsonObject());
      return effect.name.isEmpty() ? null : effect;
   }

   private static String text(JsonObject json, String name) {
      JsonElement element = json.get(name);
      return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
   }

   private static float number(JsonObject json, String name, float fallback, float min, float max) {
      try {
         float value = Float.parseFloat(text(json, name));
         return Float.isNaN(value) ? fallback : Math.max(min, Math.min(max, value));
      } catch (NumberFormatException exception) {
         return fallback;
      }
   }
}
