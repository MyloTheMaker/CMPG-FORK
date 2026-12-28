package net.cpgs.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.cpgs.anim.GunPose;
import net.cpgs.more.client.ShownGun;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;

/**
 * A group that really swings, on top of its animations. Its name says how:
 * <pre>
 * dangle.charm        hangs down from its pivot, like a chain or a keyring
 * dangle.40.charm     the same, but at most 40 degrees away from where it is in the model
 * spring.antenna      bends and springs back
 * spring.8.antenna    the same, but stiffer. 1 is very soft, 10 is very stiff
 * level.liquid        stays upright however the gun is held, and sloshes a bit
 * level.30.liquid     the same, up to 30 degrees
 * </pre>
 * Every group is one weight at the end of a stick. The weight is where the cubes of the group are on average.
 */
public final class PartPhysics {
   private static final Pattern NAME = Pattern.compile("(dangle|spring|level)(?:\\.(\\d{1,3}))?\\.(.*[^\\d.].*)");
   static final int MOST = 48;
   private static final double GRAVITY = 9.8;
   /** Walking would throw everything around if it counted in full. */
   private static final double TRAVEL = 0.35;
   /** Blocks per pixel of a gun in the hand. */
   private static final double PIXEL = 1.0 / 24.0;
   private static final double STEP = 1.0 / 120.0;
   private static final Map<Object, Scene> SCENES = new HashMap<>();

   private enum Kind {
      DANGLE, SPRING, LEVEL
   }

   private final Kind kind;
   /** From the resting place, in radians. */
   private final double limit;
   /** Swings per second. */
   private final double speed;
   private final List<CustomPortalGunModel.GroupTransform> chain;
   /** From the pivot to the weight, in pixels. */
   private double[] stick = new double[]{0.0, -1.0, 0.0};
   private double length = 2.0;
   CustomPortalGunModel model;

   private PartPhysics(Kind kind, double limit, double speed, List<CustomPortalGunModel.GroupTransform> chain) {
      this.kind = kind;
      this.limit = Math.toRadians(limit);
      this.speed = speed;
      this.chain = chain;
   }

   /** Returns null for all normal groups. */
   static PartPhysics read(String name, List<CustomPortalGunModel.GroupTransform> chain) {
      Matcher matcher = NAME.matcher(name.trim().toLowerCase(Locale.ROOT));
      if (!matcher.matches()) {
         return null;
      }

      Kind kind = Kind.valueOf(matcher.group(1).toUpperCase(Locale.ROOT));
      double number = matcher.group(2) == null ? -1.0 : Double.parseDouble(matcher.group(2));
      switch (kind) {
         case SPRING:
            return new PartPhysics(kind, 75.0, 1.0 + 0.5 * MathHelper.clamp(number < 0.0 ? 5.0 : number, 1.0, 10.0), chain);
         case LEVEL:
            return new PartPhysics(kind, number <= 0.0 ? 180.0 : Math.min(180.0, number), 1.7, chain);
         default:
            return new PartPhysics(kind, number <= 0.0 ? 180.0 : Math.min(180.0, number), 0.0, chain);
      }
   }

   String getUuid() {
      return this.own().uuid;
   }

   private CustomPortalGunModel.GroupTransform own() {
      return this.chain.get(this.chain.size() - 1);
   }

   /** @param middle where the cubes are on average, or null without any */
   void setWeight(float[] middle) {
      if (middle != null) {
         float[] pivot = this.own().origin;
         double[] way = new double[]{middle[0] - pivot[0], middle[1] - pivot[1], middle[2] - pivot[2]};
         double size = size(way);
         if (size > 0.2) {
            this.stick = scaled(way, 1.0 / size);
            this.length = Math.max(0.8, size);
         }
      }
   }

   // ------------------------------------------------------------------ whose gun it is

   /** Where the pixels of a gun are in the world. The model is built around 8, 8, 8 here. */
   private interface Place {
      Vector3d at(double x, double y, double z);
   }

   /** One gun: what a player holds, seen from the inside or the outside, or one that nobody holds. */
   private static final class Scene {
      Body[] bodies = new Body[0];
      long time;
   }

   private static final class Body {
      double[] pivot;
      double[] tip;
      double[] speed = new double[3];
      /** What the physics added to the rotation of the group. */
      final float[] added = new float[3];
      double[] direction = new double[3];
   }

   private static Object key(UUID owner, boolean firstPerson, String skin) {
      return Arrays.asList(owner, firstPerson, skin);
   }

   /** Adds the swinging to a pose that is about to be drawn. @param owner null for the player at this computer */
   static void applyHeld(List<PartPhysics> parts, GunPose pose, String skin, UUID owner, boolean firstPerson, long now) {
      Minecraft minecraft = Minecraft.getInstance();
      PlayerEntity player = owner == null || minecraft.level == null ? minecraft.player : minecraft.level.getPlayerByUUID(owner);
      if (player == null) {
         return;
      }

      float part = minecraft.getFrameTime();
      double yaw = Math.toRadians((double)(firstPerson ? player.getViewYRot(part) : MathHelper.rotLerp(part, player.yBodyRotO, player.yBodyRot)));
      Vector3d look = player.getViewVector(part);
      Vector3d right = new Vector3d(-Math.cos(yaw), 0.0, -Math.sin(yaw));
      Vector3d up = right.cross(look).normalize();
      Vector3d feet = new Vector3d(MathHelper.lerp((double)part, player.xo, player.getX()), MathHelper.lerp((double)part, player.yo, player.getY()), MathHelper.lerp((double)part, player.zo, player.getZ()));
      // The hand is in front of the player and to the right, so turning around moves it.
      Vector3d hand = feet.scale(TRAVEL).add(look.scale(0.5)).add(right.scale(0.36));
      apply(parts, pose, key(owner, firstPerson, skin), now, (x, y, z) -> hand.add(right.scale((x - 8.0) * PIXEL)).add(up.scale((y - 4.0) * PIXEL)).add(look.scale((8.0 - z) * PIXEL)));
   }

   static void applyShown(List<PartPhysics> parts, GunPose pose, ShownGun gun, long now) {
      apply(parts, pose, key(gun.id, false, gun.skin), now, (x, y, z) -> gun.getPosition(new float[]{(float)x, (float)y, (float)z}));
   }

   /** Adds what was drawn last, for lamps on a part that swings. */
   public static void addLast(GunPose pose, String skin, UUID owner, boolean firstPerson) {
      List<PartPhysics> parts = CustomModelManager.getPhysics(skin);
      Scene scene = parts.isEmpty() ? null : SCENES.get(key(owner, firstPerson, skin));
      if (scene != null && scene.bodies.length == parts.size()) {
         for (int i = 0; i < scene.bodies.length; i++) {
            if (scene.bodies[i] != null) {
               float[] turn = pose.getOrCreate(parts.get(i).getUuid()).rotation;

               for (int axis = 0; axis < 3; axis++) {
                  turn[axis] += scene.bodies[i].added[axis];
               }
            }
         }
      }
   }

   /** Which way a part hangs in the world, or null if it was not drawn yet. For the tests. */
   public static double[] getDirection(String skin, UUID owner, boolean firstPerson, int part) {
      Scene scene = SCENES.get(key(owner, firstPerson, skin));
      return scene == null || part >= scene.bodies.length || scene.bodies[part] == null ? null : scene.bodies[part].direction.clone();
   }

   // ------------------------------------------------------------------ swinging

   private static void apply(List<PartPhysics> parts, GunPose pose, Object key, long now, Place place) {
      if (SCENES.size() > 128) {
         SCENES.values().removeIf(scene -> now - scene.time > 10000L);
      }

      Scene scene = SCENES.computeIfAbsent(key, any -> new Scene());
      double passed = (double)(now - scene.time) / 1000.0;
      if (scene.bodies.length != parts.size() || passed < 0.0 || passed > 0.5) {
         scene.bodies = new Body[parts.size()];
         passed = 0.0;
      }

      scene.time = now;
      Vector3d zero = place.at(0.0, 0.0, 0.0);
      double[] x = way(zero, place.at(16.0, 0.0, 0.0));
      double[] y = way(zero, place.at(0.0, 16.0, 0.0));
      double pixel = size(x) / 16.0;
      if (pixel < 1.0E-6) {
         return;
      }

      // The body and the head of a player do not always point the same way, so the corners may need straightening.
      x = scaled(x, 1.0 / size(x));
      y = plus(y, x, -dot(x, y));
      y = scaled(y, 1.0 / Math.max(1.0E-9, size(y)));
      double[] z = cross(x, y);
      double[] world = new double[]{x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};

      for (int i = 0; i < parts.size(); i++) {
         scene.bodies[i] = parts.get(i).swing(scene.bodies[i], pose, world, pixel, passed, place);
      }
   }

   private Body swing(Body body, GunPose pose, double[] world, double pixel, double passed, Place place) {
      // Where the group is attached, with everything around it, which may be swinging as well.
      double[] turn = new double[]{1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0};
      CustomPortalGunModel.GroupTransform own = this.own();
      GunPose.Bone bone = pose.get(own.uuid);
      float[] pivot = own.origin.clone();

      for (int axis = 0; axis < 3 && bone != null; axis++) {
         pivot[axis] += bone.position[axis];
      }

      for (CustomPortalGunModel.GroupTransform group : this.chain.subList(0, this.chain.size() - 1)) {
         turn = times(turn, turnOf(group.rotation, pose.get(group.uuid)));
      }

      pivot = this.model.aroundTheMiddle(CustomPortalGunModel.applyGroupTransforms(pivot, this.chain.subList(0, this.chain.size() - 1), pose));
      double[] ownTurn = turnOf(own.rotation, bone);
      double[] outside = times(world, turn);
      double[] rest = times(outside, times3(ownTurn, this.stick));
      Vector3d at = place.at((double)pivot[0], (double)pivot[1], (double)pivot[2]);
      double[] now = new double[]{at.x, at.y, at.z};
      double long_ = this.length * pixel;
      double[] aim = this.kind == Kind.SPRING ? rest : new double[]{0.0, this.kind == Kind.LEVEL && this.stick[1] >= 0.0 ? 1.0 : -1.0, 0.0};
      if (body == null || size(plus(now, body.pivot, -1.0)) > 1.0) {
         body = new Body();
         body.pivot = now;
         body.tip = plus(now, this.limited(aim, rest), long_);
         passed = 0.0;
      }

      double left = Math.min(passed, 0.1);
      int steps = (int)Math.ceil(left / STEP);
      double[] from = body.pivot;
      double[] drift = steps == 0 ? new double[3] : scaled(plus(now, from, -1.0), 1.0 / left);

      for (int i = 1; i <= steps; i++) {
         double h = left / (double)steps;
         double[] here = plus(from, plus(now, from, -1.0), (double)i / (double)steps);
         double[] slip = plus(body.speed, drift, -1.0);
         if (this.kind == Kind.DANGLE) {
            body.speed[1] -= GRAVITY * h;
            body.speed = plus(body.speed, slip, -1.6 * h);
         } else {
            double turns = this.speed * Math.PI * 2.0;
            double[] target = plus(here, aim, long_);
            body.speed = plus(body.speed, plus(target, body.tip, -1.0), turns * turns * h);
            body.speed = plus(body.speed, slip, -2.0 * (this.kind == Kind.LEVEL ? 0.22 : 0.13) * turns * h);
         }

         body.tip = plus(body.tip, body.speed, h);
         double[] way = plus(body.tip, here, -1.0);
         double far = size(way);
         way = far < 1.0E-9 ? rest : scaled(way, 1.0 / far);
         double[] allowed = this.limited(way, rest);
         if (allowed != way) {
            body.speed = drift.clone();
            way = allowed;
         } else {
            // The stick neither stretches nor shrinks.
            body.speed = plus(body.speed, way, -dot(plus(body.speed, drift, -1.0), way));
         }

         body.tip = plus(here, way, long_);
      }

      body.pivot = now;
      double[] way = plus(body.tip, now, -1.0);
      way = scaled(way, 1.0 / Math.max(1.0E-9, size(way)));
      body.direction = way;
      // Back from the world to the inside of the group around it.
      double[] inside = new double[]{
         outside[0] * way[0] + outside[3] * way[1] + outside[6] * way[2],
         outside[1] * way[0] + outside[4] * way[1] + outside[7] * way[2],
         outside[2] * way[0] + outside[5] * way[1] + outside[8] * way[2]
      };
      double[] result = times(between(times3(ownTurn, this.stick), inside), ownTurn);
      double[] angles = new double[]{Math.atan2(result[7], result[8]), Math.asin(Math.max(-1.0, Math.min(1.0, -result[6]))), Math.atan2(result[3], result[0])};
      GunPose.Bone turned = pose.getOrCreate(own.uuid);

      for (int axis = 0; axis < 3; axis++) {
         float value = (float)Math.toDegrees(angles[axis]) - own.rotation[axis];
         if (Float.isNaN(value)) {
            return null;
         }

         body.added[axis] = MathHelper.wrapDegrees(value - turned.rotation[axis]);
         turned.rotation[axis] = value;
      }

      return body;
   }

   /** The same direction, or the last one that is allowed on the way there. */
   private double[] limited(double[] way, double[] rest) {
      double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dot(way, rest))));
      if (angle <= this.limit) {
         return way;
      }

      double[] side = plus(way, rest, -dot(way, rest));
      double size = size(side);
      return size < 1.0E-6 ? rest : plus(scaled(rest, Math.cos(this.limit)), side, Math.sin(this.limit) / size);
   }

   // ------------------------------------------------------------------ math. Turns are three rows of three

   private static double[] turnOf(float[] rest, GunPose.Bone bone) {
      double x = Math.toRadians((double)(rest[0] + (bone == null ? 0.0F : bone.rotation[0])));
      double y = Math.toRadians((double)(rest[1] + (bone == null ? 0.0F : bone.rotation[1])));
      double z = Math.toRadians((double)(rest[2] + (bone == null ? 0.0F : bone.rotation[2])));
      double sx = Math.sin(x);
      double cx = Math.cos(x);
      double sy = Math.sin(y);
      double cy = Math.cos(y);
      double sz = Math.sin(z);
      double cz = Math.cos(z);
      return new double[]{cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, -sy, cy * sx, cy * cx};
   }

   /** The shortest turn from one direction to another. */
   private static double[] between(double[] from, double[] to) {
      double cos = dot(from, to);
      double[] axis = cross(from, to);
      double sin = size(axis);
      if (sin < 1.0E-7) {
         if (cos > 0.0) {
            return new double[]{1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0};
         }

         axis = cross(from, Math.abs(from[0]) < 0.8 ? new double[]{1.0, 0.0, 0.0} : new double[]{0.0, 0.0, 1.0});
      }

      axis = scaled(axis, 1.0 / size(axis));
      double x = axis[0];
      double y = axis[1];
      double z = axis[2];
      double rest = 1.0 - cos;
      return new double[]{
         cos + x * x * rest, x * y * rest - z * sin, x * z * rest + y * sin,
         y * x * rest + z * sin, cos + y * y * rest, y * z * rest - x * sin,
         z * x * rest - y * sin, z * y * rest + x * sin, cos + z * z * rest
      };
   }

   private static double[] times(double[] a, double[] b) {
      if (b.length == 3) {
         return times3(a, b);
      }

      double[] result = new double[9];

      for (int row = 0; row < 3; row++) {
         for (int column = 0; column < 3; column++) {
            result[row * 3 + column] = a[row * 3] * b[column] + a[row * 3 + 1] * b[3 + column] + a[row * 3 + 2] * b[6 + column];
         }
      }

      return result;
   }

   private static double[] times3(double[] a, double[] v) {
      return new double[]{a[0] * v[0] + a[1] * v[1] + a[2] * v[2], a[3] * v[0] + a[4] * v[1] + a[5] * v[2], a[6] * v[0] + a[7] * v[1] + a[8] * v[2]};
   }

   private static double[] way(Vector3d from, Vector3d to) {
      return new double[]{to.x - from.x, to.y - from.y, to.z - from.z};
   }

   private static double[] plus(double[] a, double[] b, double times) {
      return new double[]{a[0] + b[0] * times, a[1] + b[1] * times, a[2] + b[2] * times};
   }

   private static double[] scaled(double[] a, double by) {
      return new double[]{a[0] * by, a[1] * by, a[2] * by};
   }

   private static double[] cross(double[] a, double[] b) {
      return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
   }

   private static double dot(double[] a, double[] b) {
      return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
   }

   private static double size(double[] a) {
      return Math.sqrt(dot(a, a));
   }

   /** Finds the weights. @param elements what {@link CustomPortalGunModel} knows about its cubes: their middle and the groups around them */
   static void weigh(List<PartPhysics> parts, List<float[]> middles, List<List<CustomPortalGunModel.GroupTransform>> chains) {
      for (PartPhysics part : parts) {
         float[] sum = new float[3];
         int count = 0;

         for (int i = 0; i < middles.size(); i++) {
            List<CustomPortalGunModel.GroupTransform> chain = chains.get(i);

            for (int level = 0; level < chain.size(); level++) {
               if (chain.get(level).uuid != null && chain.get(level).uuid.equals(part.getUuid())) {
                  float[] point = CustomPortalGunModel.applyGroupTransforms(middles.get(i).clone(), new ArrayList<>(chain.subList(level + 1, chain.size())), null);

                  for (int axis = 0; axis < 3; axis++) {
                     sum[axis] += point[axis];
                  }

                  count++;
               }
            }
         }

         part.setWeight(count == 0 ? null : new float[]{sum[0] / (float)count, sum[1] / (float)count, sum[2] / (float)count});
      }
   }
}
