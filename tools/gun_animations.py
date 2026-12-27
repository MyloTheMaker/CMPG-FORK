"""Shared code for writing portal gun animations into Blockbench projects.

Motions are given per axis as keys (seconds, value, flag). A key is eased by default, "h" is a hard stop or a sudden
start that is hit and left at speed, "l" is straight, and a pair of numbers gives the speed before and after it. Everything ends up as bezier keyframes.
"""
import uuid


class Axis:
    def __init__(self, keys):
        self.keys = []
        for time, value, *flag in keys:
            speed = {"h": .6, "l": 1 / 3}.get(flag[0], flag[0]) if flag else 0
            self.keys.append((time, float(value), speed if isinstance(speed, tuple) else (speed, speed)))

    def at(self, time, side):
        """Value and slope just after (side 1) or just before (side -1) a time."""
        keys = self.keys
        for (t0, v0, p0), (t1, v1, p1) in zip(keys, keys[1:]):
            if t0 - 1e-9 <= time < t1 - 1e-9 if side > 0 else t0 + 1e-9 < time <= t1 + 1e-9:
                x, d = (time - t0) / (t1 - t0), v1 - v0
                a, b = 3 * p0[1] * d, 3 * p1[0] * d  # slopes at both ends, for the whole segment
                value = v0 + a * x + (3 * d - 2 * a - b) * x ** 2 + (a + b - 2 * d) * x ** 3
                return value, (a + 2 * (3 * d - 2 * a - b) * x + 3 * (a + b - 2 * d) * x ** 2) / (t1 - t0)
        return (keys[0][1] if time <= keys[0][0] else keys[-1][1]), 0.0


class Animation:
    def __init__(self, gun, name, loop, length):
        self.gun, self.name, self.loop, self.length, self.bones = gun, name, loop, length, {}

    def uid(self, text):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, f"cmpg-fork/{self.gun}/{self.name}/{text}"))

    def add(self, bone, channel, x=None, y=None, z=None, neutral=0.0):
        assert not any(k["channel"] == channel for k in self.bones.get(bone, [])), (self.name, bone, channel, "set twice")
        axes = [Axis(k) if k else Axis([(0, neutral)]) for k in (x, y, z)]
        times = sorted({round(k[0], 4) for a in axes for k in a.keys})
        assert times[-1] <= self.length + 1e-6, (self.name, bone, times[-1])
        frames = []
        for i, time in enumerate(times):
            left = (time - times[i - 1]) / 3 if i else .1
            right = (times[i + 1] - time) / 3 if i + 1 < len(times) else .1
            n = lambda v: round(v, 5) + 0.0
            frames.append({
                "channel": channel, "data_points": [{a: str(n(c.at(time, 1)[0])) for a, c in zip("xyz", axes)}],
                "uuid": self.uid(f"{bone}/{channel}/{i}"), "time": time, "color": -1, "interpolation": "bezier",
                "bezier_linked": False, "bezier_left_time": [n(-left)] * 3,
                "bezier_left_value": [n(-c.at(time, -1)[1] * left) if i else 0.0 for c in axes],
                "bezier_right_time": [n(right)] * 3,
                "bezier_right_value": [n(c.at(time, 1)[1] * right) if i + 1 < len(times) else 0.0 for c in axes]})
        self.bones.setdefault(bone, []).extend(frames)

    def json(self, groups):
        return {"uuid": self.uid(""), "name": self.name, "loop": self.loop, "override": False, "length": self.length,
                "snapping": 100, "selected": False, "group_name": "", "scope": 0, "anim_time_update": "",
                "blend_weight": "", "start_delay": "", "loop_delay": "",
                "animators": {groups[b]: {"name": b, "type": "bone", "rotation_global": False,
                                          "quaternion_interpolation": False, "keyframes": k} for b, k in self.bones.items()}}


def times(keys, factor):
    return [(k[0], k[1] * factor, *k[2:]) for k in keys] if keys else None


class Rig:
    """What a gun can move. Parts a gun does not have are left out."""
    name, turn, shift = "gun", 1.0, 1.0
    held = dict(rx=4.5, ry=0, rz=.6, y=.35, z=.4, claws=27, reach=1.3, slack=-1.1, glow=1.05)

    def __init__(self):
        self.animations = []

    def new(self, name, loop, length):
        self.a = Animation(self.name, name, loop, length)
        self.animations.append(self.a)

    # rx: muzzle up, ry: muzzle right, rz: roll right; x: left, y: up, z: towards the player
    def body(self, rx=None, ry=None, rz=None, x=None, y=None, z=None):
        if rx or ry or rz:
            self.a.add(self.BODY, "rotation", *[times(k, self.turn) for k in (rx, ry, rz)])
        if x or y or z:
            self.a.add(self.BODY, "position", *[times(k, self.shift) for k in (x, y, z)])

    def swell(self, bone, keys, center, pivot, axes=(1, 1, 0)):
        """Scales a part around its own center, whatever its pivot is."""
        args, moves = [], []
        for used, c, p in zip(axes, center, pivot):
            args.append(keys if used else None)
            moves.append([(k[0], (c - p) * (1 - k[1]), *k[2:]) for k in keys] if used and c != p else None)
        self.a.add(bone, "scale", *args, neutral=1.0)
        if any(moves):
            self.a.add(bone, "position", *moves)

    def claws(self, *keys, lag=.012): pass
    def front(self, *keys): pass          # front sleeve, + is back over the gun
    def reach(self, *keys): pass          # mid section, + is out of the body
    def spin(self, *keys): pass           # emitter, whole turns look like rest
    def slack(self, *keys): pass          # cables
    def glow(self, *keys): pass           # portal colored chamber


def bob(length, side, down, phase=1):
    """Two steps: sways once from side to side and dips twice."""
    q = length / 4
    return (dict(k=[(0, side * phase), (2 * q, -side * phase), (length, side * phase)]),
            dict(k=[(0, 0), (q, -down), (2 * q, 0), (3 * q, -down), (length, 0)]))


def movement(r):
    """Everything about how the player moves, except idle, jump, fall and land."""
    def steps(name, length, side, down, rx, rz, tilt=0, lean=0, claw=(0, 1.5), x0=0.0, z0=0.0, y0=0.0):
        r.new(name, "loop", length)
        q = length / 4
        at = lambda *v: [(round(i * q, 4), u) for i, u in enumerate(v)]
        r.body(rx=at(tilt + rx, tilt - rx, tilt + rx, tilt - rx, tilt + rx), rz=[(0, lean + rz), (2 * q, lean - rz), (length, lean + rz)],
               x=[(0, x0 + side), (2 * q, x0 - side), (length, x0 + side)], y=at(y0, y0 - down, y0, y0 - down, y0),
               z=[(0, z0), (length, z0)] if z0 else None)
        a, b = claw
        hit = .22 * q
        r.claws((0, a), (q, a), (q + hit, a + b, "h"), (q + 2.2 * hit, a - b * .3), (2 * q, a), (3 * q, a), (3 * q + hit, a + b, "h"),
                (3 * q + 2.2 * hit, a - b * .3), (length, a), lag=0)
        r.slack((0, 0), (q, b * .18), (2 * q, -b * .06), (3 * q, b * .18), (length, 0))

    steps("walk", .8, .22, .32, .5, .7)
    steps("walk_back", .9, .2, .28, .4, .6, tilt=1.2, z0=-.25)
    steps("strafe_left", .8, .12, .28, .4, .4, lean=-3, x0=.35)
    steps("strafe_right", .8, .12, .28, .4, .4, lean=3, x0=-.35)
    steps("sprint", .56, .55, .75, 1.3, 2, tilt=-6, lean=3, claw=(-2, 5), z0=.5)
    steps("sneak_walk", 1.4, .16, .2, .3, .5, tilt=.8, claw=(5, .8), y0=-.4, z0=.5)
    r.new("sneak", "loop", 4)
    r.body(rx=[(0, .8), (2, 1.2), (4, .8)], y=[(0, -.4), (2, -.28), (4, -.4)], z=[(0, .5), (4, .5)])
    r.claws((0, 5), (2, 6), (4, 5), lag=0)
    r.new("water", "loop", 3.2)
    r.body(rx=[(0, 2), (1.6, -1.5), (3.2, 2)], rz=[(0, -2), (.8, 0, "l"), (1.6, 2), (3.2, -2)], y=[(0, 0), (.9, .55), (2.4, -.45), (3.2, 0)])
    r.claws((0, 6), (1.2, 11), (2.4, 4), (3.2, 6), lag=.12)
    r.slack((0, 0), (.8, -.5), (2.1, .5), (3.2, 0))
    r.new("swim", "loop", 1.1)
    r.body(rx=[(0, -3), (.35, 3.5), (1.1, -3)], rz=[(0, 2.5), (.55, -2.5), (1.1, 2.5)], z=[(0, .8), (.3, -.9), (1.1, .8)])
    r.claws((0, 3), (.3, -3), (.7, 9), (1.1, 3), lag=.05)
    r.slack((0, .5), (.35, -.7), (1.1, .5))
    r.new("climb", "loop", 1)
    r.body(rx=[(0, 3), (.25, 5), (.5, 3), (.75, 5), (1, 3)], rz=[(0, 4), (.5, -4), (1, 4)], y=[(0, -.5), (.25, .4), (.5, -.5), (.75, .4), (1, -.5)])
    r.claws((0, 0), (.24, 0), (.29, 4, "h"), (.36, 0), (.74, 0), (.79, 4, "h"), (.86, 0), (1, 0))
    r.slack((0, .2), (.25, -.2), (.5, .2), (.75, -.2), (1, .2))
    r.new("fly", "loop", 2.4)
    r.body(rx=[(0, 1.2), (1.2, -.4), (2.4, 1.2)], rz=[(0, 0), (.6, 1), (1.8, -1), (2.4, 0)], y=[(0, 0), (.7, .45), (1.8, -.25), (2.4, 0)])
    r.claws((0, 9), (.8, 11), (1.7, 8), (2.4, 9), lag=.06)
    r.glow((0, 1.03), (1.2, 1.06), (2.4, 1.03))
    r.slack((0, -.3), (1.2, -.5), (2.4, -.3))
    r.new("glide", "loop", 1.6)
    r.body(rx=[(0, 5), (.4, 6.2), (.9, 4.6), (1.6, 5)], rz=[(0, 3), (.8, -3), (1.6, 3)], y=[(0, .5), (.8, .25), (1.6, .5)], z=[(0, .6), (1.6, .6)])
    r.claws((0, 4), (.11, 7), (.21, 3), (.36, 6.5), (.5, 3.4), (.67, 7), (.8, 3), (.94, 6), (1.1, 3.2), (1.28, 7), (1.44, 3.6), (1.6, 4), lag=.02)
    r.slack((0, .3), (.12, -.3), (.27, .5), (.4, -.2), (.6, .5), (.76, -.3), (.95, .4), (1.12, -.2), (1.35, .5), (1.6, .3))
    r.new("ride", "loop", 1.2)
    r.body(rx=[(0, 0), (.15, .9), (.35, -.5), (.6, 0), (.78, .6), (.95, -.4), (1.2, 0)], rz=[(0, .6), (.6, -.6), (1.2, .6)],
           y=[(0, 0), (.15, .3), (.33, -.3), (.6, 0), (.77, .2), (.95, -.2), (1.2, 0)])
    r.claws((0, 0), (.33, 0), (.38, 2.5, "h"), (.46, 0), (.95, 0), (1, 1.8, "h"), (1.07, 0), (1.2, 0))
    r.slack((0, 0), (.2, .25), (.45, -.15), (.8, .2), (1.2, 0))
    # The owner gets bored and lets the gun run through its self test.
    r.new("fidget", "once", 3)
    r.body(rx=[(0, 0), (.45, 7), (2.3, 6), (2.6, -1), (2.8, .3), (3, 0)], ry=[(0, 0), (.5, -7), (2.3, -6), (2.7, 0)],
           rz=[(0, 0), (.5, -11), (1.4, -9), (2.3, -11), (2.65, 1.5), (3, 0)], y=[(0, 0), (.5, .9), (2.3, .8), (2.6, -.25), (3, 0)])
    r.claws((0, 0), (.7, 0), (.78, 30, "h"), (.83, 26), (1.05, 26), (1.12, -2, "h"), (1.17, 3), (1.23, 0), (1.45, 0), (1.52, 18, "h"),
            (1.57, 15), (1.72, 15), (1.79, -2, "h"), (1.84, 1.5), (1.9, 0), lag=.09)
    r.spin((0, 0), (1.2, 0), (1.3, -12), (2, 366), (2.1, 360))
    r.reach((0, 0), (.95, 0), (1.12, .9, "h"), (1.17, .7), (1.95, .75), (2.1, -.1, "h"), (2.15, 0))
    r.glow((0, 1), (1.3, 1), (1.9, 1.07), (2.2, 1))
    r.slack((0, 0), (.95, 0), (1.12, -.8), (1.95, -.6), (2.1, .3), (2.25, 0))
    r.new("land_hard", "once", 1)
    r.body(rx=[(0, 4.2, "h"), (.07, -15), (.2, -11), (.42, 3.5), (.6, -1.2), (.78, .3), (1, 0)], rz=[(0, .4, "h"), (.08, 4), (.35, -1.5), (.6, .4), (.9, 0)],
           y=[(0, .8, "h"), (.07, -3.6), (.2, -3), (.46, .7), (.65, -.25), (.85, 0)], z=[(0, -.15, "h"), (.07, .9), (.4, -.1), (.6, 0)])
    r.claws((0, 8), (.05, -8, "h"), (.09, 27), (.17, -5, "h"), (.22, 13), (.3, -3, "h"), (.36, 5), (.44, -1), (.52, 0), lag=.02)
    r.front((0, 0), (.05, 2.4, "h"), (.09, 1.4), (.15, 2), (.32, -.1, "h"), (.37, .3), (.44, 0))
    r.glow((0, 1), (.05, .84, "h"), (.1, 1.02), (.15, .88), (.24, 1.04), (.4, 1))
    r.slack((0, -.5), (.06, 2.6), (.16, -.8), (.3, 1.2), (.42, -.4), (.56, .15), (.7, 0))


def actions(r):
    """Everything besides shoot, fizzle, lift, drop and movement."""
    h = r.held
    r.new("hold", "loop", 2)
    r.body(rx=[(0, h["rx"]), (.5, h["rx"] + .7), (1.1, h["rx"] - .5), (1.6, h["rx"] + .3), (2, h["rx"])],
           ry=[(0, h["ry"]), (2, h["ry"])], rz=[(0, h["rz"]), (.8, h["rz"] - 1), (1.5, h["rz"] + .7), (2, h["rz"])],
           y=[(0, h["y"]), (.6, h["y"] - .15), (1.4, h["y"] + .12), (2, h["y"])], z=[(0, h["z"]), (2, h["z"])])
    c = h["claws"]
    r.claws((0, c), (.16, c + 1), (.31, c - .8), (.5, c + .7), (.7, c - 1.1), (.92, c + .9), (1.1, c - .5), (1.33, c + 1.1), (1.55, c - .8), (1.8, c + .5), (2, c), lag=.03)
    r.reach((0, h["reach"]), (.7, h["reach"] + .08), (1.4, h["reach"] - .06), (2, h["reach"]))
    r.spin((0, 0, "l"), (2, 360, "l"))
    r.glow((0, h["glow"]), (.5, h["glow"] + .025), (1, h["glow"]), (1.5, h["glow"] + .025), (2, h["glow"]))
    r.slack((0, h["slack"]), (.4, h["slack"] + .15), (.9, h["slack"] - .1), (1.5, h["slack"] + .12), (2, h["slack"]))
    r.new("throw", "once", .7)
    r.body(rx=[(0, h["rx"], "h"), (.05, h["rx"] + 3), (.13, -6, "h"), (.28, 5), (.44, -1), (.58, 0)], ry=[(0, h["ry"]), (.2, 0)], rz=[(0, h["rz"]), (.13, -2), (.35, .5), (.5, 0)],
           y=[(0, h["y"]), (.13, .5), (.3, -.35), (.5, 0)], z=[(0, h["z"], "h"), (.05, h["z"] + .7), (.13, -2.6, "h"), (.27, 1.1), (.44, -.2), (.58, 0)])
    r.claws((0, c, "h"), (.05, c - 7), (.13, 48, "h"), (.17, 42), (.24, 44), (.4, -4, "h"), (.44, 7), (.5, -1.5), (.56, 0))
    r.reach((0, h["reach"]), (.05, .5), (.13, 2, "h"), (.17, 1.6), (.24, 1.75), (.4, -.1, "h"), (.44, .2), (.5, 0))
    r.spin((0, 0), (.06, -10), (.5, 364), (.58, 360))
    r.slack((0, h["slack"]), (.13, -2), (.22, -1.2), (.4, 1), (.5, -.3), (.62, 0))
    r.glow((0, h["glow"]), (.12, 1.1), (.3, .94), (.55, 1))
    # The portal could not open: a dry clunk, the claws let go of nothing.
    r.new("miss", "once", .5)
    r.body(rx=[(0, 0, "h"), (.04, -3), (.1, 1.6), (.17, -1), (.28, .3), (.4, 0)], rz=[(0, 0, "h"), (.04, 2), (.1, -2.2), (.17, 1.3), (.26, -.5), (.38, 0)])
    r.claws((0, 0, "h"), (.04, 11, "h"), (.09, 2), (.14, 9, "h"), (.19, 1), (.24, 5, "h"), (.31, 0), lag=.022)
    r.front((0, 0, "h"), (.04, .8, "h"), (.08, .3), (.13, .6), (.25, -.08, "h"), (.29, 0))
    r.spin((0, 0), (.06, 16), (.13, -9), (.2, 6), (.28, 0))
    r.glow((0, 1, "h"), (.04, .86), (.09, .97), (.13, .88), (.3, 1.02), (.42, 1))
    r.slack((0, 0), (.04, 1), (.12, -.3), (.2, .5), (.32, 0))
    # Drawn from below, powers up and checks its claws.
    r.new("equip", "once", .85)
    r.body(rx=[(0, -38, "h"), (.24, 5), (.38, -1.6), (.5, .4), (.62, 0)], ry=[(0, 14, "h"), (.26, -2), (.42, 0)], rz=[(0, 16, "h"), (.25, -3), (.4, .8), (.52, 0)],
           y=[(0, -9, "h"), (.22, .8), (.36, -.3), (.5, 0)], z=[(0, 3), (.24, -.3), (.4, 0)])
    r.claws((0, -4), (.3, -4), (.37, 30, "h"), (.42, 25), (.54, 25), (.61, -3, "h"), (.65, 4), (.71, 0), lag=.02)
    r.front((0, 1.4), (.28, 1.4), (.37, -.1, "h"), (.41, .35), (.47, 0))
    r.spin((0, 0), (.3, 0), (.74, 363), (.8, 360))
    r.glow((0, .82), (.34, .82), (.38, 1.06), (.43, .9), (.5, 1.05), (.7, 1))
    r.slack((0, 1.2), (.28, 1.2), (.38, -.5), (.48, .3), (.62, 0))
    r.new("inspect", "once", 4)
    r.body(rx=[(0, 0), (.45, 9), (1.5, 7), (1.9, 12), (3, 9), (3.45, -1.5), (3.7, .3), (4, 0)], ry=[(0, 0), (.5, -24), (1.5, -20), (2, 24), (3, 20), (3.45, -1), (3.7, 0)],
           rz=[(0, 0), (.5, -24), (1.5, -20), (2, 26), (3, 22), (3.5, -1.5), (3.8, 0)], x=[(0, 0), (.5, .8), (1.5, .8), (2, -.6), (3, -.6), (3.5, 0)],
           y=[(0, 0), (.5, 1.6), (1.5, 1.4), (1.75, 1.9), (2.1, 1.5), (3, 1.4), (3.5, -.3), (3.8, 0)])
    r.claws((0, 0), (.7, 0), (.95, 34), (1.25, 34), (1.33, -3, "h"), (1.38, 4), (1.45, 0), (2.2, 0), (2.27, 16, "h"), (2.33, 13), (2.6, 13), (2.67, -2, "h"), (2.72, 0), lag=.07)
    r.reach((0, 0), (2.15, 0), (2.4, 1.4, "h"), (2.45, 1.2), (2.85, 1.2), (3, -.1, "h"), (3.05, 0))
    r.spin((0, 0), (1.6, 0), (1.7, -14), (2.7, 368), (2.85, 360))
    r.glow((0, 1), (.9, 1), (1.2, 1.06), (1.4, 1), (2.3, 1.08), (2.9, 1))
    r.slack((0, 0), (.95, -.4), (1.3, .5), (1.5, 0), (2.4, -1), (2.85, -.9), (3, .4), (3.2, 0))
    r.new("hurt", "once", .5)
    r.body(rx=[(0, 0, "h"), (.05, 7), (.16, -3), (.28, 1), (.42, 0)], ry=[(0, 0, "h"), (.05, 4), (.17, -1.5), (.3, 0)], rz=[(0, 0, "h"), (.05, -9), (.17, 3.5), (.3, -1), (.44, 0)],
           x=[(0, 0, "h"), (.05, .8), (.18, -.3), (.32, 0)], y=[(0, 0, "h"), (.06, -.9), (.2, .3), (.36, 0)])
    r.claws((0, 0, "h"), (.05, 13, "h"), (.1, -3, "h"), (.15, 7), (.22, -1), (.29, 0), lag=.02)
    r.slack((0, 0, "h"), (.05, 1.3), (.13, -.6), (.23, .5), (.35, 0))
    r.new("teleport", "once", .7)
    r.body(rx=[(0, 0, "h"), (.07, 5), (.22, -3), (.38, 1), (.55, 0)], rz=[(0, 0, "h"), (.08, 6), (.24, -4), (.4, 1.2), (.58, 0)], z=[(0, 0, "h"), (.06, -2.2), (.22, 1), (.38, -.2), (.55, 0)])
    r.claws((0, 0, "h"), (.07, 24), (.2, 5), (.3, 11), (.42, 0), (.5, 1.5), (.58, 0), lag=.03)
    r.spin((0, 0), (.6, 362, "l"), (.66, 360))
    r.glow((0, 1, "h"), (.06, 1.13), (.18, .93), (.32, 1.06), (.5, 1))
    r.slack((0, 0), (.07, -1.6), (.2, 1), (.32, -.5), (.45, .2), (.58, 0))
    # These two run while the light on the gun shows the first or the second portal.
    r.new("overlay_primary", "loop", 2)
    r.claws((0, 0), (1, 1.6), (2, 0), lag=0)
    r.glow((0, 1), (.5, 1.02), (1, 1), (1.5, 1.02), (2, 1))
    r.new("overlay_secondary", "loop", 2)
    r.claws((0, 1.6), (.9, .2), (1.1, .2), (2, 1.6), lag=0)
    r.glow((0, 1), (.2, 1.025), (.45, 1), (.65, 1.02), (1, 1), (2, 1))
    r.new("low_health", "loop", 2.6)
    r.body(rx=[(0, 0), (.7, 0), (.74, 1.6, "h"), (.8, -.8), (.88, 0), (2, 0), (2.04, -1.2, "h"), (2.12, 0), (2.6, 0)],
           rz=[(0, 0), (.7, 0), (.74, -2, "h"), (.8, 1.2), (.9, 0), (2, 0), (2.04, 1.6, "h"), (2.12, 0), (2.6, 0)])
    r.claws((0, 0), (.7, 0), (.75, 6, "h"), (.82, 0), (.88, 3, "h"), (.95, 0), (2, 0), (2.05, 5, "h"), (2.14, 0), (2.6, 0), lag=.03)
    r.glow((0, .97), (.7, .97), (.74, .84, "h"), (.79, 1), (.85, .88), (.95, .97), (2, .97), (2.04, .86, "h"), (2.1, .97), (2.6, .97))


def write(model, rig):
    """Puts the animations into a project. Nothing else about the project changes."""
    groups = {}
    for group in model["groups"]:
        groups.setdefault(group["name"], group["uuid"])
    model["animations"] = [a.json(groups) for a in rig.animations]
    return model["animations"]
