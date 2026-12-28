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
 * A group that really moves, on top of its animations. Its name says how: "dangle.charm". Most can have an axis of their
 * own and a number, in this order: "hinge.x.60.lid". What the number means depends on the kind.
 * <pre>
 * dangle   hangs down from its pivot, like a chain         most degrees away from where it is in the model
 * balloon  the same, but upwards                           most degrees
 * ribbon   light, trails behind and flutters               most degrees
 * spring   bends and springs back, like an antenna         1 is very soft, 10 is very stiff
 * level    stays upright and sloshes, like water           most degrees
 * hinge    swings around one axis only, both ways          most degrees
 * flap     a lid: around one axis, and only upwards        most degrees
 * compass  its front turns north around one axis           how strong the magnet is, 1 to 10
 * wheel    spins up when the gun is shaken, and runs on    for how long, in seconds
 * gyro     keeps its direction, and slowly follows         how slowly, in seconds
 * slide    slides along one axis and springs back          how far, in pixels
 * loose    falls and bounces around in a small space       how far, in pixels
 * float    hovers and follows a little late                how far, in pixels
 * jelly    is squashed and stretched                       how much, in percent
 * </pre>
 * Those that swing are one weight at the end of a stick. The weight is where the cubes of the group are on average.
 */
public final class PartPhysics {
   private static final Pattern NAME = Pattern.compile(
      "(dangle|balloon|ribbon|spring|level|hinge|flap|compass|wheel|gyro|slide|loose|float|jelly)(?:\\.([xyz]))?(?:\\.(\\d{1,3}))?\\.(.*[^\\d.].*)"
   );
   static final int MOST = 48;
   private static final double GRAVITY = 9.8;
   /** Walking would throw everything around if it counted in full. */
   private static final double TRAVEL = 0.35;
   /** Blocks per pixel of a gun in the hand. */
   private static final double PIXEL = 1.0 / 24.0;
   private static final double STEP = 1.0 / 120.0;
   private static final double TURN = Math.PI * 2.0;
   /** In blocks per second. */
   private static final double FASTEST = 2.2;
   private static final Map<Object, Scene> SCENES = new HashMap<>();

   private enum Kind {
      DANGLE(180.0, 'x'), BALLOON(180.0, 'x'), RIBBON(100.0, 'x'), SPRING(5.0, 'x'), LEVEL(180.0, 'x'), HINGE(90.0, 'x'), FLAP(70.0, 'x'), COMPASS(4.0, 'y'),
      WHEEL(4.0, 'z'), GYRO(2.0, 'x'), SLIDE(2.0, 'z'), LOOSE(1.0, 'x'), FLOAT(3.0, 'x'), JELLY(30.0, 'x');

      final double number;
      final char axis;

      Kind(double number, char axis) {
         this.number = number;
         this.axis = axis;
      }

      boolean moves() {
         return this == SLIDE || this == LOOSE || this == FLOAT || this == JELLY;
      }

      boolean turnsAroundAxis() {
         return this == HINGE || this == FLAP || this == COMPASS;
      }
   }

   private final Kind kind;
   private final double number;
   /** The axis that things turn around or slide along, before the group itself is turned. */
   private final double[] axis;
   private final List<CustomPortalGunModel.GroupTransform> chain;
   /** From the pivot to the weight, in pixels. */
   private double[] stick;
   private double length;
   CustomPortalGunModel model;

   private PartPhysics(Kind kind, double number, char axis, List<CustomPortalGunModel.GroupTransform> chain) {
      this.kind = kind;
      this.number = number;
      this.axis = new double[]{axis == 'x' ? 1.0 : 0.0, axis == 'y' ? 1.0 : 0.0, axis == 'z' ? 1.0 : 0.0};
      this.chain = chain;
      // The front of a compass is where the gun points.
      this.stick = kind == Kind.COMPASS ? axis == 'z' ? new double[]{0.0, 1.0, 0.0} : new double[]{0.0, 0.0, -1.0} : new double[]{0.0, -1.0, 0.0};
      this.length = kind == Kind.COMPASS ? 4.0 : 2.0;
   }

   /** Returns null for all normal groups. */
   static PartPhysics read(String name, List<CustomPortalGunModel.GroupTransform> chain) {
      Matcher matcher = NAME.matcher(name.trim().toLowerCase(Locale.ROOT));
      if (!matcher.matches()) {
         return null;
      }

      Kind kind = Kind.valueOf(matcher.group(1).toUpperCase(Locale.ROOT));
      double number = matcher.group(3) == null ? 0.0 : Double.parseDouble(matcher.group(3));
      return new PartPhysics(kind, number <= 0.0 ? kind.number : number, matcher.group(2) == null ? kind.axis : matcher.group(2).charAt(0), chain);
   }

   String getUuid() {
      return this.own().uuid;
   }

   private CustomPortalGunModel.GroupTransform own() {
      return this.chain.get(this.chain.size() - 1);
   }

   /** @param middle where the cubes are on average, or null without any */
   void setWeight(float[] middle) {
      if (middle != null && this.kind != Kind.COMPASS) {
         float[] pivot = this.own().origin;
         double[] way = new double[]{middle[0] - pivot[0], middle[1] - pivot[1], middle[2] - pivot[2]};
         if (this.kind.turnsAroundAxis()) {
            way = plus(way, this.axis, -dot(way, this.axis));
         }

         double size = size(way);
         if (size > 0.2) {
            this.stick = scaled(way, 1.0 / size);
            this.length = Math.max(0.8, size);
         }
      }
   }

   // ------------------------------------------------------------------ whose gun it is

   /** Where the pixels of a gun are in the world. The model is built around 8, 8, 8 here. */
   interface Place {
      Vector3d at(double x, double y, double z);
   }

   /** One gun: what a player holds, seen from the inside or the outside, or one that nobody holds. */
   private static final class Scene {
      Body[] bodies = new Body[0];
      long time;
   }

   private static final class Body {
      double[] pivot;
      /** Where the weight is. */
      double[] tip;
      double[] speed = new double[3];
      /** How fast the pivot moved. */
      double[] drift = new double[3];
      /** Of a wheel, in radians, and how fast it spins in the world. */
      double angle;
      double spin;
      /** How the group was turned in the world. */
      double[] frame;
      /** What the physics added to the group: rotation, position and scale. */
      final float[] added = new float[]{0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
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
               GunPose.Bone bone = pose.getOrCreate(parts.get(i).getUuid());

               for (int axis = 0; axis < 3; axis++) {
                  bone.rotation[axis] += scene.bodies[i].added[axis];
                  bone.position[axis] += scene.bodies[i].added[3 + axis];
                  bone.scale[axis] *= scene.bodies[i].added[6 + axis];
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

   static void apply(List<PartPhysics> parts, GunPose pose, Object key, long now, Place place) {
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
      Vector3d at = place.at((double)pivot[0], (double)pivot[1], (double)pivot[2]);
      double[] now = new double[]{at.x, at.y, at.z};
      boolean fresh = body == null || size(plus(now, body.pivot, -1.0)) > 1.0;
      if (fresh) {
         body = new Body();
         body.pivot = now;
         passed = 0.0;
      }

      double time = Math.min(passed, 0.1);
      // A shot kicks the gun back within a blink. What is too fast to follow takes the weight along.
      double[] jump = plus(now, body.pivot, -1.0);
      double far = size(jump);
      if (far > FASTEST * time) {
         double[] along = scaled(jump, 1.0 - FASTEST * time / far);
         body.pivot = plus(body.pivot, along, 1.0);
         if (body.tip != null) {
            body.tip = plus(body.tip, along, 1.0);
         }
      }

      if (this.kind == Kind.WHEEL) {
         this.spin(body, pose, outside, ownTurn, now, time);
      } else if (this.kind == Kind.GYRO) {
         this.keep(body, pose, outside, ownTurn, time);
      } else if (this.kind.moves()) {
         this.move(body, pose, outside, ownTurn, now, pixel, time, fresh);
      } else {
         this.sway(body, pose, outside, ownTurn, now, pixel, time, fresh);
      }

      body.pivot = now;
      return body;
   }

   /** A weight at the end of a stick. */
   private void sway(Body body, GunPose pose, double[] outside, double[] ownTurn, double[] now, double pixel, double time, boolean fresh) {
      double[] stick = times3(ownTurn, this.stick);
      double[] rest = times3(outside, stick);
      double[] around = this.kind.turnsAroundAxis() ? times3(times(outside, ownTurn), this.axis) : null;
      double long_ = this.length * pixel;
      double[] aim;
      switch (this.kind) {
         case SPRING:
            aim = rest;
            break;
         case LEVEL:
            aim = new double[]{0.0, this.stick[1] >= 0.0 ? 1.0 : -1.0, 0.0};
            break;
         case BALLOON:
            aim = new double[]{0.0, 1.0, 0.0};
            break;
         case COMPASS:
            aim = new double[]{0.0, 0.0, -1.0};
            break;
         default:
            aim = new double[]{0.0, -1.0, 0.0};
      }

      double up = 1.0;
      if (this.kind == Kind.FLAP) {
         // Which way around the axis is upwards on the gun. A lid that hangs straight up or down opens to the front.
         double[] way = cross(times3(ownTurn, this.axis), stick);
         up = Math.abs(way[1]) > 0.05 ? Math.signum(way[1]) : way[2] <= 0.0 ? 1.0 : -1.0;
      }

      if (fresh) {
         body.tip = plus(now, this.allowed(body, aim, rest, around, up, null), long_);
      }

      int steps = (int)Math.ceil(time / STEP);
      double[] from = body.pivot;
      double[] drift = steps == 0 ? new double[3] : scaled(plus(now, from, -1.0), 1.0 / time);

      for (int i = 1; i <= steps; i++) {
         double h = time / (double)steps;
         double[] here = plus(from, plus(now, from, -1.0), (double)i / (double)steps);
         double[] slip = plus(body.speed, drift, -1.0);
         switch (this.kind) {
            case DANGLE:
            case HINGE:
            case FLAP:
               // Lids are light, so that a landing opens them.
               body.speed[1] -= GRAVITY * (this.kind == Kind.FLAP ? 0.35 : 1.0) * h;
               body.speed = plus(body.speed, slip, -1.6 * h);
               break;
            case BALLOON:
               body.speed[1] += GRAVITY * 0.4 * h;
               body.speed = plus(body.speed, body.speed, -2.5 * h);
               break;
            case RIBBON:
               // The air stands still, so it trails behind. It is never quite calm.
               double flutter = (double)(System.currentTimeMillis() % 600000L) / 1000.0 + (double)(this.getUuid().hashCode() & 255);
               double wind = 0.25 + Math.min(3.0, size(drift));
               body.speed[1] -= GRAVITY * 0.35 * h;
               body.speed[0] += Math.sin(flutter * 9.0) * wind * h;
               body.speed[1] += Math.sin(flutter * 13.0) * wind * 0.5 * h;
               body.speed[2] += Math.cos(flutter * 7.3) * wind * h;
               body.speed = plus(body.speed, body.speed, -6.0 * h);
               break;
            default:
               double turns = TURN * (this.kind == Kind.LEVEL ? 1.7 : this.kind == Kind.COMPASS ? 0.35 + 0.15 * Math.min(10.0, this.number) : 1.0 + 0.5 * Math.min(10.0, this.number));
               double[] target = plus(here, aim, long_);
               body.speed = plus(body.speed, plus(target, body.tip, -1.0), turns * turns * h);
               body.speed = plus(body.speed, slip, -2.0 * (this.kind == Kind.LEVEL ? 0.22 : this.kind == Kind.COMPASS ? 0.18 : 0.13) * turns * h);
         }

         // Never fast enough to go over the top.
         double[] swing = plus(body.speed, drift, -1.0);
         double strength = this.kind == Kind.SPRING || this.kind == Kind.LEVEL || this.kind == Kind.COMPASS ? 0.0 : this.kind == Kind.BALLOON ? GRAVITY * 0.4 : GRAVITY;
         double most = strength > 0.0 ? Math.sqrt(2.3 * strength * long_) : TURN * 2.2 * long_;
         double fast = size(swing);
         if (this.kind != Kind.COMPASS && fast > most) {
            body.speed = plus(drift, swing, most / fast);
         }

         body.tip = plus(body.tip, body.speed, h);
         double[] way = plus(body.tip, here, -1.0);
         double far = size(way);
         way = far < 1.0E-9 ? rest : scaled(way, 1.0 / far);
         double[] allowed = this.allowed(body, way, rest, around, up, drift);
         if (allowed == way || around != null) {
            // The stick neither stretches nor shrinks.
            body.speed = plus(body.speed, allowed, -dot(plus(body.speed, drift, -1.0), allowed));
         }

         body.tip = plus(here, allowed, long_);
      }

      double[] way = plus(body.tip, now, -1.0);
      way = scaled(way, 1.0 / Math.max(1.0E-9, size(way)));
      if (around != null) {
         way = flat(way, around, rest);
      }

      body.direction = way;
      this.turn(body, pose, times(between(stick, back(outside, way)), ownTurn), ownTurn);
   }

   /** The same direction, or the last one that is allowed on the way there. There, it stops or bounces off. */
   private double[] allowed(Body body, double[] way, double[] rest, double[] around, double up, double[] drift) {
      if (around == null) {
         double[] result = limited(way, rest, Math.toRadians(this.kind == Kind.SPRING ? 75.0 : this.kind == Kind.COMPASS ? 180.0 : Math.min(180.0, this.number)));
         if (result != way && drift != null) {
            body.speed = drift.clone();
         }

         return result;
      }

      way = flat(way, around, rest);
      if (this.kind == Kind.COMPASS) {
         return way;
      }

      double most = Math.toRadians(Math.min(179.0, this.number));
      double angle = Math.atan2(dot(cross(rest, way), around), dot(rest, way)) * up;
      double least = this.kind == Kind.FLAP ? 0.0 : -most;
      // Straight behind it, the nearer end counts.
      if (this.kind == Kind.FLAP && angle < 0.0 && angle < most / 2.0 - Math.PI) {
         angle += TURN;
      }

      if (angle >= least && angle <= most) {
         return way;
      }

      way = times3(about(around, Math.max(least, Math.min(most, angle)) * up), rest);
      if (drift != null) {
         double[] along = cross(around, way);
         body.speed = plus(drift, along, -0.35 * dot(plus(body.speed, drift, -1.0), along));
      }

      return way;
   }

   /** Runs on when the gun turns or stops, and gets faster whenever it is shaken. */
   private void spin(Body body, GunPose pose, double[] outside, double[] ownTurn, double[] now, double time) {
      double[] frame = times(outside, ownTurn);
      double[] around = times3(frame, this.axis);
      if (body.frame != null && time > 0.0) {
         // How far the gun itself has turned around the wheel's axis.
         double[] mark = this.axis[1] > 0.5 ? new double[]{1.0, 0.0, 0.0} : new double[]{0.0, 1.0, 0.0};
         double[] is = times3(frame, mark);
         double[] was = flat(times3(body.frame, mark), around, is);
         double turned = Math.atan2(dot(cross(was, is), around), dot(was, is));
         double[] drift = scaled(plus(now, body.pivot, -1.0), 1.0 / time);
         double shaken = Math.min(1.5, size(plus(drift, body.drift, -1.0)));
         body.drift = drift;
         body.spin += (turned / time - body.spin) * (1.0 - Math.exp(-time * 3.0 / Math.max(0.3, this.number)));
         if (shaken > 0.12) {
            body.spin += shaken * 5.0;
         }

         body.spin = Math.max(-30.0, Math.min(30.0, body.spin));
         body.angle = (body.angle + body.spin * time - turned) % TURN;
      }

      body.frame = frame;
      body.direction = new double[]{body.angle, body.spin, 0.0};
      this.turn(body, pose, times(ownTurn, about(this.axis, body.angle)), ownTurn);
   }

   /** Stays the way it is in the world, and follows the gun slowly. */
   private void keep(Body body, GunPose pose, double[] outside, double[] ownTurn, double time) {
      double[] wanted = times(outside, ownTurn);
      if (body.frame == null) {
         body.frame = wanted;
      } else {
         double[] missing = times(wanted, turned(body.frame));
         double[] axis = new double[]{missing[7] - missing[5], missing[2] - missing[6], missing[3] - missing[1]};
         double sin = size(axis) / 2.0;
         double angle = Math.atan2(sin, (missing[0] + missing[4] + missing[8] - 1.0) / 2.0);
         double part = angle * (1.0 - Math.exp(-time / Math.max(0.1, this.number)));
         if (angle > 1.0E-5) {
            double[] straight = sin < 1.0E-4 ? new double[]{0.0, 1.0, 0.0} : scaled(axis, 0.5 / sin);
            body.frame = straightened(times(about(straight, part), body.frame));
         }
      }

      body.direction = times3(body.frame, new double[]{0.0, 0.0, -1.0});
      this.turn(body, pose, times(turned(outside), body.frame), ownTurn);
   }

   /** Something that is not where it should be, and wants to go back or just lies around. */
   private void move(Body body, GunPose pose, double[] outside, double[] ownTurn, double[] now, double pixel, double time, boolean fresh) {
      double most = (this.kind == Kind.JELLY ? 3.0 : this.number) * pixel;
      double[] along = this.kind == Kind.SLIDE ? times3(times(outside, ownTurn), this.axis) : null;
      if (fresh) {
         body.tip = this.kind == Kind.LOOSE ? plus(now, new double[]{0.0, -1.0, 0.0}, most) : now;
      }

      int steps = (int)Math.ceil(time / STEP);
      double[] from = body.pivot;
      double[] drift = steps == 0 ? new double[3] : scaled(plus(now, from, -1.0), 1.0 / time);
      double turns = TURN * (this.kind == Kind.SLIDE ? 3.0 : this.kind == Kind.JELLY ? 3.2 : 1.2);
      double calm = this.kind == Kind.SLIDE ? 0.16 : this.kind == Kind.JELLY ? 0.12 : 0.3;

      for (int i = 1; i <= steps; i++) {
         double h = time / (double)steps;
         double[] here = plus(from, plus(now, from, -1.0), (double)i / (double)steps);
         double[] slip = plus(body.speed, drift, -1.0);
         double[] away = plus(body.tip, here, -1.0);
         if (this.kind == Kind.LOOSE) {
            body.speed[1] -= GRAVITY * h;
            body.speed = plus(body.speed, slip, -2.0 * h);
         } else {
            body.speed = plus(body.speed, away, -turns * turns * h);
            body.speed = plus(body.speed, slip, -2.0 * calm * turns * h);
         }

         away = plus(away, plus(body.speed, drift, -1.0), h);
         if (along != null) {
            away = scaled(along, dot(away, along));
            body.speed = plus(drift, along, dot(plus(body.speed, drift, -1.0), along));
         }

         double far = size(away);
         if (far > most) {
            double[] out = scaled(away, 1.0 / far);
            double outwards = dot(plus(body.speed, drift, -1.0), out);
            away = scaled(out, most);
            if (outwards > 0.0) {
               body.speed = plus(body.speed, out, -(this.kind == Kind.LOOSE || this.kind == Kind.SLIDE ? 1.4 : 1.0) * outwards);
            }
         }

         body.tip = plus(here, away, 1.0);
      }

      double[] away = back(outside, scaled(plus(body.tip, now, -1.0), 1.0 / pixel));
      body.direction = away;
      GunPose.Bone moved = pose.getOrCreate(this.own().uuid);
      if (this.kind != Kind.JELLY) {
         for (int axis = 0; axis < 3; axis++) {
            body.added[3 + axis] = (float)away[axis];
            moved.position[axis] += (float)away[axis];
         }

         return;
      }

      // Longer in the direction it is pulled, and thinner in the others, so that there is as much of it as before.
      away = back(ownTurn, away);
      double[] stretch = new double[3];

      for (int axis = 0; axis < 3; axis++) {
         stretch[axis] = (axis == 1 ? away[1] : Math.abs(away[axis])) / 3.0 * Math.min(90.0, this.number) / 100.0;
      }

      for (int axis = 0; axis < 3; axis++) {
         double others = stretch[(axis + 1) % 3] + stretch[(axis + 2) % 3];
         body.added[6 + axis] = (float)Math.max(0.1, 1.0 + stretch[axis] - others / 2.0);
         moved.scale[axis] *= body.added[6 + axis];
      }
   }

   /** Turns the group like this, whatever its animations did. */
   private void turn(Body body, GunPose pose, double[] result, double[] ownTurn) {
      double[] angles = new double[]{Math.atan2(result[7], result[8]), Math.asin(Math.max(-1.0, Math.min(1.0, -result[6]))), Math.atan2(result[3], result[0])};
      CustomPortalGunModel.GroupTransform own = this.own();
      GunPose.Bone turned = pose.getOrCreate(own.uuid);

      for (int axis = 0; axis < 3; axis++) {
         float value = (float)Math.toDegrees(angles[axis]) - own.rotation[axis];
         if (!Float.isNaN(value)) {
            body.added[axis] = MathHelper.wrapDegrees(value - turned.rotation[axis]);
            turned.rotation[axis] = value;
         }
      }
   }

   private static double[] limited(double[] way, double[] rest, double most) {
      double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dot(way, rest))));
      if (angle <= most) {
         return way;
      }

      double[] side = plus(way, rest, -dot(way, rest));
      double size = size(side);
      return size < 1.0E-6 ? rest : plus(scaled(rest, Math.cos(most)), side, Math.sin(most) / size);
   }

   /** Without the part along the axis. @param otherwise if nothing is left then */
   private static double[] flat(double[] way, double[] around, double[] otherwise) {
      double[] result = plus(way, around, -dot(way, around));
      double size = size(result);
      return size < 1.0E-6 ? otherwise : scaled(result, 1.0 / size);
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

   private static double[] about(double[] axis, double angle) {
      double x = axis[0];
      double y = axis[1];
      double z = axis[2];
      double cos = Math.cos(angle);
      double sin = Math.sin(angle);
      double rest = 1.0 - cos;
      return new double[]{
         cos + x * x * rest, x * y * rest - z * sin, x * z * rest + y * sin,
         y * x * rest + z * sin, cos + y * y * rest, y * z * rest - x * sin,
         z * x * rest - y * sin, z * y * rest + x * sin, cos + z * z * rest
      };
   }

   /** The turn backwards. */
   private static double[] turned(double[] a) {
      return new double[]{a[0], a[3], a[6], a[1], a[4], a[7], a[2], a[5], a[8]};
   }

   /** From the world to the inside of a group that is turned like this. */
   private static double[] back(double[] a, double[] v) {
      return times3(turned(a), v);
   }

   /** Rounding adds up over time, so the corners have to be made square again. */
   private static double[] straightened(double[] a) {
      double[] x = new double[]{a[0], a[3], a[6]};
      x = scaled(x, 1.0 / size(x));
      double[] y = new double[]{a[1], a[4], a[7]};
      y = plus(y, x, -dot(x, y));
      y = scaled(y, 1.0 / size(y));
      double[] z = cross(x, y);
      return new double[]{x[0], y[0], z[0], x[1], y[1], z[1], x[2], y[2], z[2]};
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

      return about(scaled(axis, 1.0 / size(axis)), Math.atan2(sin, cos));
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
