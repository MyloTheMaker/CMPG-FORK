#!/usr/bin/env python3
"""Animates the Portal Innovations gun and builds src/main/resources/built_in_guns.zip from it.

The mod plays these animations on the skin "innovations" as long as the skin pack's own copy has none.
"""
import copy, json, pathlib, random, zipfile
from gun_animations import Rig, actions, movement, write

ROOT = pathlib.Path(__file__).resolve().parent.parent
model = json.loads((ROOT / "tools/innovations.bbmodel").read_text())


class Innovations(Rig):
    name, BODY = "innovations", "Back"

    def claws(self, *keys, lag=.012):  # one linkage, slightly out of step
        for i, bone in enumerate(("ClawTop2", "ClawLeft2", "ClawRight2")):
            end = self.a.length
            self.a.add(bone, "rotation", x=[(round(min(k[0] + lag * i, end), 4) if 0 < k[0] < end else k[0], k[1] * (1 - .03 * i), *k[2:]) for k in keys])

    def front(self, *keys): self.a.add("Front", "position", z=keys)
    def reach(self, *keys): self.a.add("Middle", "position", z=[(k[0], -k[1], *k[2:]) for k in keys])
    def spin(self, *keys): self.a.add("Barrel", "rotation", z=keys)
    def glow(self, *keys): self.swell("color", keys, (0, 9, 0), (0, 0, 0))

    def slack(self, *keys):  # shorter and bowed outwards when the front comes closer
        for bone, (x, y, length) in {"WireTop": (2.6, 0, 12), "WireRight": (2.2, 1.2, 14), "WireLeft": (2.2, -1.2, 14)}.items():
            self.a.add(bone, "scale", z=[(k[0], 1 - k[1] / length, *k[2:]) for k in keys], neutral=1.0)
            self.a.add(bone, "rotation", *[[(k[0], f * k[1], *k[2:]) for k in keys] if f else None for f in (x, y)])


r = Innovations()


def shoot(name, side):
    """Discharge, the front slams back, the emitter spins down and the sleeve returns with a clunk."""
    r.new(name, "once", .7)
    r.body(rx=[(0, 0, "h"), (.055, 17), (.12, 14.5), (.33, -2.2), (.46, .9), (.6, -.25), (.7, 0)],
           ry=[(0, 0, "h"), (.055, 1.5 * side), (.33, -.3 * side), (.5, 0)], rz=[(0, 0, "h"), (.055, -2 * side), (.33, .6 * side), (.46, -.2 * side), (.6, 0)],
           y=[(0, 0, "h"), (.045, .5), (.31, -.15), (.45, .05), (.6, 0)], z=[(0, 0, "h"), (.045, 2.6), (.11, 2.2), (.31, -.35), (.45, .12), (.6, 0)])
    r.front((0, 0, "h"), (.04, 3, "h"), (.06, 2.6), (.085, 2.9), (.14, 2.8), (.29, -.12, "h"), (.325, .35), (.37, -.08), (.42, 0))
    r.reach((0, 0), (.05, -.8, "h"), (.09, -.5), (.3, 0, "h"), (.33, -.18), (.38, 0))
    r.a.add("Barrel", "position", z=[(0, 0, "h"), (.035, 1.6, "h"), (.07, 1.2), (.2, -.25, "h"), (.24, .1), (.29, 0)])
    r.spin((0, 0), (.05, 20 * side, "l"), (.3, 270 * side, "l"), (.52, 363 * side), (.6, 360 * side))
    r.claws((0, 0, "h"), (.05, 46, "h"), (.075, 40), (.1, 43), (.17, 41), (.31, -3, "h"), (.345, 4), (.39, -1), (.44, 0))
    r.slack((0, 0, "h"), (.045, 3), (.1, 2.3), (.16, 2.7), (.29, -.3, "h"), (.35, .7), (.43, -.2), (.52, 0))
    r.glow((0, 1, "h"), (.03, 1.09), (.12, .9), (.4, 1.03), (.6, 1))


shoot("shoot", 1)
shoot("shoot_primary", 1)
shoot("shoot_secondary", -1)
# The power drops out, everything rattles, then it boots again.
r.new("fizzle", "once", .9)
r.body(rx=[(0, 0, "h"), (.05, -2), (.11, 1), (.17, -1.5), (.23, 1), (.38, -3.5), (.56, -3), (.68, 1.2), (.78, -.3), (.9, 0)],
       rz=[(0, 0, "h"), (.05, 7), (.11, -8), (.17, 6), (.23, -5), (.3, 3), (.38, -1.5), (.56, .4), (.68, 0)],
       x=[(0, 0, "h"), (.06, .3), (.12, -.3), (.18, .25), (.3, 0)], y=[(0, 0, "h"), (.06, -.2), (.12, .1), (.18, -.3), (.38, -.7), (.56, -.6), (.68, .15), (.8, 0)])
r.front((0, 0, "h"), (.04, .9, "h"), (.08, .2), (.13, .8, "h"), (.18, .3), (.24, .7), (.36, 1.1), (.57, 1), (.64, -.1, "h"), (.68, .15), (.74, 0))
r.claws((0, 0, "h"), (.04, 14, "h"), (.08, 3), (.12, 17, "h"), (.17, 5), (.22, 12), (.36, -5, "h"), (.4, -3), (.56, -4), (.66, 9), (.76, -1.5), (.84, 0), lag=.02)
r.spin((0, 0, "h"), (.06, -14), (.12, 8), (.2, -20), (.34, -24), (.56, -24), (.65, 5, "h"), (.7, -2), (.76, 0))
r.slack((0, 0), (.05, 1.2), (.11, -.4), (.17, 1), (.23, -.2), (.36, 1.2), (.57, 1), (.65, -.3), (.74, .2), (.84, 0))
r.glow((0, 1, "h"), (.04, .86), (.08, .99), (.12, .82), (.17, .95), (.26, .8), (.56, .8), (.62, 1.07), (.67, .96), (.74, 1.03), (.9, 1))
# The claws unlock, open against the load and settle while the gun reaches out.
r.new("lift", "hold", .6)
r.body(rx=[(0, 0), (.07, -1.5), (.2, 6.3), (.34, 3.9), (.48, 4.6), (.6, 4.5)], rz=[(0, 0), (.2, 1.2), (.34, .4), (.6, .6)],
       y=[(0, 0), (.07, -.2), (.2, .55), (.34, .28), (.5, .35)], z=[(0, 0), (.07, -.2), (.2, .6), (.34, .35), (.5, .4)])
r.claws((0, 0), (.05, -4, "h"), (.08, -2.5), (.21, 33), (.26, 24.5), (.32, 28.5), (.4, 26.5), (.5, 27))
r.reach((0, 0), (.06, -.4), (.18, 1.55, "h"), (.23, 1.15), (.3, 1.35), (.4, 1.3))
r.spin((0, 0), (.08, -8), (.42, 364), (.5, 360))
r.slack((0, 0), (.06, .4), (.18, -1.4), (.24, -.8), (.32, -1.2), (.42, -1.1))
r.glow((0, 1), (.2, 1.08), (.34, 1.03), (.5, 1.05))
# The clamps let go, the mid section locks and the gun bobs up without the weight.
r.new("drop", "once", .6)
r.body(rx=[(0, 4.5, "h"), (.09, 7), (.26, -1.8), (.4, .6), (.52, 0)], rz=[(0, .6), (.09, -.8), (.26, .3), (.4, 0)],
       y=[(0, .35, "h"), (.09, .8), (.27, -.3), (.42, .08), (.54, 0)], z=[(0, .4), (.09, .5), (.27, -.1), (.42, 0)])
r.claws((0, 27, "h"), (.045, 36), (.17, -3, "h"), (.2, 6), (.25, -1.5), (.3, 1.2), (.36, 0))
r.reach((0, 1.3), (.05, 1.5), (.19, -.45, "h"), (.23, .1), (.28, -.12), (.34, 0))
r.spin((0, 0), (.06, 7), (.19, -11, "h"), (.25, 4), (.31, -1.5), (.38, 0))
r.slack((0, -1.1), (.05, -1.3), (.19, .8), (.27, -.3), (.36, .15), (.46, 0))
r.glow((0, 1.05), (.1, 1.08), (.28, .97), (.5, 1))
actions(r)
# Weight in the hands, a servo that seats the claws again and the sleeve finding its stop.
r.new("idle", "loop", 6)
r.body(rx=[(0, 0), (1.5, .7), (3, -.15), (4.5, .55), (6, 0)], ry=[(0, 0), (1.5, .25), (4.5, -.25), (6, 0)], rz=[(0, 0), (1.5, .35), (4.5, -.35), (6, 0)],
       y=[(0, 0), (1.4, .18), (2.9, -.04), (4.3, .16), (6, 0)])
r.claws((0, 0), (2.1, 0), (2.22, 5, "h"), (2.26, 4.3), (2.7, 4.3), (2.8, -1, "h"), (2.84, .6), (2.9, 0), (6, 0), lag=.05)
r.front((0, 0), (4.6, 0), (4.72, .35, "h"), (4.76, .28), (5, .28), (5.09, -.05, "h"), (5.13, 0), (6, 0))
r.slack((0, 0), (1.5, .12), (3, 0), (4.6, .1), (4.72, .4), (5, .35), (5.09, -.1), (5.2, .08), (6, 0))
movement(r)
# The weight stays behind.
r.new("jump", "hold", .35)
r.body(rx=[(0, 0, "h"), (.09, -6.5), (.22, -2.4), (.35, -3.2)], y=[(0, 0, "h"), (.09, -1.4), (.22, -.5), (.35, -.7)], z=[(0, 0, "h"), (.09, .4), (.22, .15), (.35, .2)])
r.front((0, 0), (.07, .7, "h"), (.1, .45), (.24, .3), (.35, .35))
r.claws((0, 0), (.08, -5, "h"), (.12, 1), (.2, -2.5), (.3, -1.5))
r.slack((0, 0), (.08, 1.1), (.18, .2), (.27, .6), (.35, .45))
# Weightless, the claws float open and the air rattles the linkages.
r.new("fall", "loop", .8)
r.body(rx=[(0, 4.2), (.2, 4.7), (.4, 4), (.6, 4.6), (.8, 4.2)], ry=[(0, 0), (.2, .3), (.6, -.3), (.8, 0)], rz=[(0, .4), (.2, -.5), (.6, .6), (.8, .4)],
       y=[(0, .8), (.25, .92), (.5, .78), (.8, .8)], z=[(0, -.15), (.8, -.15)])
r.claws((0, 8), (.09, 10.5), (.17, 7.5), (.28, 9.8), (.38, 7), (.49, 10.8), (.6, 8.2), (.7, 9.4), (.8, 8), lag=.03)
r.reach((0, .35), (.12, .45), (.2, .3), (.36, .45), (.46, .28), (.62, .42), (.8, .35))
r.slack((0, -.5), (.1, -.1), (.2, -.7), (.31, -.2), (.42, -.65), (.53, -.15), (.66, -.6), (.8, -.5))
# The arms give, everything loose hits its stop and bounces once.
r.new("land", "once", .65)
r.body(rx=[(0, 4.2, "h"), (.08, -8.5), (.24, 2.2), (.38, -.8), (.52, .2), (.65, 0)], rz=[(0, .4), (.08, 1), (.24, -.4), (.38, 0)],
       y=[(0, .8, "h"), (.08, -2.1), (.25, .45), (.4, -.15), (.55, 0)], z=[(0, -.15), (.08, .3), (.25, 0)])
r.front((0, 0), (.07, 1.1, "h"), (.11, .5), (.16, .7), (.27, -.08, "h"), (.31, .1), (.37, 0))
r.claws((0, 8), (.07, -6, "h"), (.105, 13), (.16, -3, "h"), (.2, 5), (.26, -1), (.32, 0), lag=.018)
r.slack((0, -.5), (.08, 1.8), (.18, -.6), (.28, .7), (.38, -.25), (.5, 0))
# Machine hum: the chamber pulses, the wires tremble, the emitter clicks on a quarter turn every two seconds.
r.new("overlay", "loop", 8)
turns = [(0, 0)]
for i in range(4):
    t, angle = 2 * i + 1, 90 * i
    turns += [(t, angle), (t + .05, angle - 5), (t + .24, angle + 94, "h"), (t + .28, angle + 88.5), (t + .33, angle + 90)]
r.spin(*turns, (8, 360))
r.glow(*[(i, 1 + .025 * (i % 2)) for i in range(9)])
random.seed(4)
for wire in ("WireTop", "WireRight", "WireLeft"):
    shake = [(round(i * .1, 2), *[round(random.choice((-1, 1)) * random.uniform(*span), 3) for span in ((.12, .34), (.02, .2))]) for i in range(1, 80)]
    r.a.add(wire, "rotation", *[[(0, 0)] + [(k[0], k[axis]) for k in shake] + [(8, 0)] for axis in (1, 2)])

before = copy.deepcopy(model)
animations = write(model, r)
assert {k: v for k, v in model.items() if k != "animations"} == before
catalog = [{"skin_id": "innovations", "name": "Portal Innovations Gun", "description": "From a different mod", "framerate": 0, "tintable": False,
            "texture": "textures/innovations.png", "model": "models/innovations.bbmodel", "animations": "models/innovations_animations.json"}]
compact = lambda data: json.dumps(data, separators=(",", ":"))
files = {"skin_catalog.json": json.dumps(catalog, indent=2), "models/innovations.bbmodel": compact(model),
         "models/innovations_animations.json": compact(animations), "textures/innovations.png": (ROOT / "tools/innovations.png").read_bytes()}
for target in ("src/main/resources/built_in_guns.zip", "skins/innovations_animated.zip"):
    with zipfile.ZipFile(ROOT / target, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, data in files.items():
            info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            archive.writestr(info, data, zipfile.ZIP_DEFLATED)
    print("wrote", target, len(animations), "animations", (ROOT / target).stat().st_size, "bytes")
