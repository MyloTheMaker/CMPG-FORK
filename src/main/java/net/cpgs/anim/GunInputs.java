package net.cpgs.anim;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.cpgs.model.CustomModelManager;

/**
 * What animations can know about the player, their gun and the world. Worked out 20 times per second for everyone who
 * holds a gun, and shown smoothly in between. The table in studio/index.html lists the same names.
 */
public final class GunInputs {
   private static final Map<String, Integer> NAMES = new HashMap<>();
   private static final int MOST = 96;
   /** What a gun shows that nobody holds, for example in the menu. */
   private static final float[] REST = new float[MOST];
   /** Whether a value moves smoothly from tick to tick, or jumps. */
   private static final boolean[] SMOOTH = new boolean[MOST];
   /** Some are only worked out if a gun ever asked for them. */
   private static final boolean[] USED = new boolean[MOST];
   private static final float[] SHOWN = new float[MOST];
   private static final Map<String, Float> TOGGLES = new HashMap<>();
   private static final Map<String, Float> SLIDERS = new HashMap<>();
   /** The sliders in the formulas of the gun that is being read. */
   private static final java.util.TreeSet<String> FOUND = new java.util.TreeSet<>();
   private static final long START = System.currentTimeMillis();
   private static int count;
   private static boolean togglesUsed;

   // Time
   public static final int ANIM_TIME = jump("anim_time", 0.0F);
   public static final int LIFE_TIME = jump("life_time", 0.0F);
   public static final int CLOCK_HOUR = jump("clock_hour", 12.0F);
   public static final int CLOCK_MINUTE = jump("clock_minute", 0.0F);
   public static final int CLOCK_SECOND = jump("clock_second", 0.0F);
   public static final int CLOCK_MONTH = jump("clock_month", 1.0F);
   public static final int CLOCK_DAY = jump("clock_day", 1.0F);
   // The player
   public static final int HEALTH = smooth("health", 20.0F);
   public static final int MAX_HEALTH = jump("max_health", 20.0F);
   public static final int HEALTH_RATIO = smooth("health_ratio", 1.0F);
   public static final int ARMOR = smooth("armor", 0.0F);
   public static final int FOOD = smooth("food", 20.0F);
   public static final int XP_LEVEL = jump("xp_level", 0.0F);
   public static final int AIR_RATIO = smooth("air_ratio", 1.0F);
   public static final int SINCE_HURT = smooth("since_hurt", 1000.0F);
   public static final int HEART_RATE = smooth("heart_rate", 70.0F);
   public static final int HEART_BEATS = smooth("heart_beats", 0.0F);
   public static final int IS_ON_FIRE = jump("is_on_fire", 0.0F);
   public static final int IS_FIRST_PERSON = jump("is_first_person", 0.0F);
   public static final int IS_ME = jump("is_me", 0.0F);
   // Moving
   public static final int SPEED = smooth("speed", 0.0F);
   public static final int FORWARD_SPEED = smooth("forward_speed", 0.0F);
   public static final int SIDE_SPEED = smooth("side_speed", 0.0F);
   public static final int VERTICAL_SPEED = smooth("vertical_speed", 0.0F);
   public static final int DISTANCE = smooth("distance", 0.0F);
   public static final int FALL_DISTANCE = smooth("fall_distance", 0.0F);
   public static final int IS_ON_GROUND = jump("is_on_ground", 1.0F);
   public static final int IS_SNEAKING = jump("is_sneaking", 0.0F);
   public static final int IS_SPRINTING = jump("is_sprinting", 0.0F);
   public static final int IS_SWIMMING = jump("is_swimming", 0.0F);
   public static final int IS_IN_WATER = jump("is_in_water", 0.0F);
   public static final int IS_CLIMBING = jump("is_climbing", 0.0F);
   public static final int IS_FLYING = jump("is_flying", 0.0F);
   public static final int IS_GLIDING = jump("is_gliding", 0.0F);
   public static final int IS_RIDING = jump("is_riding", 0.0F);
   // Looking
   public static final int YAW = smooth("yaw", 0.0F);
   public static final int PITCH = smooth("pitch", 0.0F);
   public static final int TURN_SPEED = smooth("turn_speed", 0.0F);
   public static final int LOOK_SPEED = smooth("look_speed", 0.0F);
   public static final int TARGET_DISTANCE = smooth("target_distance", 64.0F);
   // Where
   public static final int X = smooth("x", 0.0F);
   public static final int Y = smooth("y", 64.0F);
   public static final int Z = smooth("z", 0.0F);
   public static final int DIMENSION = jump("dimension", 0.0F);
   public static final int LIGHT = smooth("light", 15.0F);
   public static final int TEMPERATURE = smooth("temperature", 0.8F);
   public static final int NEAREST_PLAYER = smooth("nearest_player", 32.0F);
   public static final int NEAREST_MONSTER = smooth("nearest_monster", 32.0F);
   /** Seen from where the player looks: 0 is ahead, 90 to the right. */
   public static final int PLAYER_ANGLE = smooth("player_angle", 0.0F);
   public static final int MONSTER_ANGLE = smooth("monster_angle", 0.0F);
   // The world
   public static final int TIME_OF_DAY = jump("time_of_day", 0.5F);
   public static final int DAY = jump("day", 0.0F);
   public static final int MOON_PHASE = jump("moon_phase", 0.0F);
   public static final int RAIN = smooth("rain", 0.0F);
   public static final int THUNDER = smooth("thunder", 0.0F);
   // The gun
   public static final int PORTAL = jump("portal", 0.0F);
   public static final int SHOTS = jump("shots", 0.0F);
   public static final int SINCE_SHOT = smooth("since_shot", 1000.0F);
   public static final int SINCE_EQUIP = smooth("since_equip", 1000.0F);
   public static final int IS_CARRYING = jump("is_carrying", 0.0F);

   private static final int[] ANGLES = new int[]{YAW, PLAYER_ANGLE, MONSTER_ANGLE};

   static {
      System.arraycopy(REST, 0, SHOWN, 0, MOST);
   }

   private final float[] before = REST.clone();
   private final float[] after = REST.clone();
   private boolean started;

   GunInputs() {
   }

   private static int jump(String name, float rest) {
      NAMES.put(name, count);
      REST[count] = rest;
      return count++;
   }

   private static int smooth(String name, float rest) {
      SMOOTH[count] = true;
      return jump(name, rest);
   }

   /** Null if there is no such value. */
   static Formula find(String name) {
      if (name.startsWith("toggle_")) {
         String id = name.substring(7);
         togglesUsed = true;
         return () -> (double)TOGGLES.getOrDefault(id, 0.0F);
      }

      if (name.startsWith("slider_") && name.length() > 7) {
         String id = name.substring(7);
         FOUND.add(id);
         return () -> (double)SLIDERS.getOrDefault(id, 0.5F);
      }

      Integer index = NAMES.get(name);
      if (index == null) {
         return null;
      }

      int at = index;
      USED[at] = true;
      return () -> (double)SHOWN[at];
   }

   /** The sliders found since the last call. Always in the same order for the same gun. */
   public static List<String> takeSliders() {
      List<String> result = new java.util.ArrayList<>(FOUND);
      FOUND.clear();
      return result.size() > GunSliders.MOST ? new java.util.ArrayList<>(result.subList(0, GunSliders.MOST)) : result;
   }

   static boolean isUsed(int index) {
      return USED[index];
   }

   /** What formulas see at the moment. */
   public static float get(int index) {
      return SHOWN[index];
   }

   static void setAnimTime(float seconds) {
      SHOWN[ANIM_TIME] = seconds;
   }

   // ------------------------------------------------------------------ once per tick

   void beginTick() {
      System.arraycopy(this.after, 0, this.before, 0, MOST);
   }

   void set(int index, double value) {
      this.after[index] = (float)value;
   }

   void set(int index, boolean value) {
      this.after[index] = value ? 1.0F : 0.0F;
   }

   /** Goes there within a few ticks, for values that are different in every tick. */
   void ease(int index, double value) {
      this.ease(index, value, 0.35F);
   }

   void ease(int index, double value, float speed) {
      this.after[index] += ((float)value - this.after[index]) * speed;
   }

   float now(int index) {
      return this.after[index];
   }

   void add(int index, double value) {
      this.after[index] += (float)value;
   }

   void endTick() {
      if (!this.started) {
         this.started = true;
         this.beginTick();
      }

      // The short way round. 359 and 1 degree are close together.
      for (int angle : ANGLES) {
         while (this.after[angle] - this.before[angle] > 180.0F) {
            this.before[angle] += 360.0F;
         }

         while (this.after[angle] - this.before[angle] < -180.0F) {
            this.before[angle] -= 360.0F;
         }
      }
   }

   // ------------------------------------------------------------------ before a pose is worked out

   /**
    * @param inputs  of the player whose gun it is, or null for a gun nobody holds
    * @param partial how far the game is from the last tick to the next
    * @param owner   null for the player at this computer
    */
   static void show(GunInputs inputs, float partial, boolean firstPerson, List<GunToggle> toggles, String skin, UUID owner, long now) {
      if (inputs == null) {
         System.arraycopy(REST, 0, SHOWN, 0, MOST);
      } else {
         for (int i = 0; i < count; i++) {
            SHOWN[i] = SMOOTH[i] ? inputs.before[i] + (inputs.after[i] - inputs.before[i]) * partial : inputs.after[i];
         }

         for (int angle : ANGLES) {
            SHOWN[angle] = ((SHOWN[angle] + 180.0F) % 360.0F + 360.0F) % 360.0F - 180.0F;
         }

         SHOWN[IS_FIRST_PERSON] = firstPerson ? 1.0F : 0.0F;
      }

      SHOWN[LIFE_TIME] = (float)((double)(now - START) / 1000.0);
      if (USED[CLOCK_HOUR] || USED[CLOCK_MINUTE] || USED[CLOCK_SECOND] || USED[CLOCK_MONTH] || USED[CLOCK_DAY]) {
         LocalDateTime clock = LocalDateTime.now();
         float second = (float)clock.getSecond() + (float)clock.getNano() / 1.0E9F;
         SHOWN[CLOCK_SECOND] = second;
         SHOWN[CLOCK_MINUTE] = (float)clock.getMinute() + second / 60.0F;
         SHOWN[CLOCK_HOUR] = (float)clock.getHour() + SHOWN[CLOCK_MINUTE] / 60.0F;
         SHOWN[CLOCK_MONTH] = (float)clock.getMonthValue();
         SHOWN[CLOCK_DAY] = (float)clock.getDayOfMonth();
      }

      if (inputs == null) {
         SHOWN[HEART_BEATS] = SHOWN[LIFE_TIME] * REST[HEART_RATE] / 60.0F;
      }

      SLIDERS.clear();
      GunSliders.collect(CustomModelManager.getSliders(skin), skin, inputs == null ? null : owner, SLIDERS);
      if (togglesUsed) {
         TOGGLES.clear();
         if (inputs != null) {
            GunToggles.collect(toggles, skin, owner, now, TOGGLES);
         }
      }
   }
}
