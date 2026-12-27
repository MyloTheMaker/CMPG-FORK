#!/usr/bin/env python3
"""Builds the gun template: a copy of PortalMod's gun with every animation the mod knows.

Shoot, fizzle, lift and drop are PortalMod's own motions. Those are quadratic or cubic, so the beziers follow them
exactly. The rest is made up to go with them.
"""
import base64, json, math, pathlib, zipfile
from gun_animations import Rig, actions, movement, write

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "skins" / "portalmod_skin_override"
ID = "animated_gun_template"

# ---------------------------------------------------------------- the pack's portal gun, moved to where guns sit

model = json.loads((PACK / "models" / "portalgun.bbmodel").read_text())
move = lambda v: [round(a + b, 5) for a, b in zip(v, (8, 0, 4.5))]
for element in model["elements"]:
    for key in ("from", "to", "origin"):
        element[key] = move(element[key])
groups = {g["name"]: g for g in model["groups"]}
for group in model["groups"]:
    group["origin"] = move(group["origin"])
# PortalMod turns the whole gun around this point.
groups["gun"]["origin"] = [8, 1.48, 12]
model["name"] = model["model_identifier"] = ID


class Vanilla(Rig):
    name, BODY, turn, shift = ID, "gun", .85, .6
    held = dict(rx=7.5 / .85, ry=-5 / .85, rz=-2.5 / .85, y=0, z=0, claws=math.degrees(2.2689 - 1.5708), reach=-2, slack=0, glow=1)

    def claws(self, *keys, lag=.012):
        for i, (bone, axis, side) in enumerate((("clawTop", "x", 1), ("clawLeft", "y", 1), ("clawRight", "y", -1))):
            end = self.a.length
            self.a.add(bone, "rotation", **{axis: [(round(min(k[0] + lag * i, end), 4) if 0 < k[0] < end else k[0], k[1] * side, *k[2:]) for k in keys]})

    def front(self, *keys): self.a.add("grip", "position", z=[(k[0], k[1] * .5, *k[2:]) for k in keys])
    def reach(self, *keys): self.front(*[(k[0], -k[1], *k[2:]) for k in keys])
    def glow(self, *keys): self.swell("tube", keys, (8, 1.5, 5.1), groups["tube"]["origin"])

    def exact(self, x=None, y=None, z=None):
        self.a.add("gun", "rotation", x, y, z)


r = Vanilla()
CUBIC, QUADRATIC, BACK, STOP = (0, 1), (0, 2 / 3), (0, 4.70158 / 3), (0, 0)
CLAW = r.held["claws"]


def out_and_back(value, out, back):  # fast out, slower back
    return [(0, 0, CUBIC), (out, value, QUADRATIC), (back, 0)]


for name in ("shoot", "shoot_primary", "shoot_secondary"):
    r.new(name, "once", .5)
    r.exact(x=out_and_back(30, .1, .5), y=[(0, 0, QUADRATIC), (.2, -15, QUADRATIC), (.5, 0)])
    r.a.add("grip", "position", z=out_and_back(3, .1, .5))
    r.claws(*out_and_back(CLAW, .1, .5), lag=0)
r.new("fizzle", "once", .5)
r.exact(z=[(i / 10, v, "l") for i, v in enumerate((0, -10, 10, -5, 5, 0))])
r.new("lift", "hold", .2)
r.exact(*[[(0, 0, CUBIC), (.1, v)] for v in (7.5, -5, -2.5)])
r.a.add("grip", "position", z=[(0, 0, CUBIC), (.1, 1)])
r.claws((0, 0, BACK), (.2, CLAW), lag=0)
r.new("drop", "once", .4)
r.exact(*[[(0, v, QUADRATIC), (.2, 0)] for v in (7.5, -5, -2.5)])
r.a.add("grip", "position", z=[(0, 1, CUBIC), (.3, 0)])
r.claws((0, CLAW, QUADRATIC), (.4, 0), lag=0)
actions(r)
r.new("idle", "loop", 4)
r.body(rx=[(0, 0), (1, .9), (3, -.6), (4, 0)], rz=[(0, 0), (1.2, .5), (2.9, -.5), (4, 0)], y=[(0, 0), (1, .28), (3, -.2), (4, 0)])
r.claws((0, 0), (1.5, 1.5), (3, 0), (4, 0), lag=.1)
movement(r)
r.new("jump", "hold", .35)
r.body(rx=[(0, 0, "h"), (.09, -8), (.22, -3.5), (.35, -4.5)], y=[(0, 0, "h"), (.09, -1.5), (.22, -.7), (.35, -.9)])
r.claws((0, 0), (.09, -5), (.2, 2), (.3, 0))
r.new("fall", "loop", .8)
r.body(rx=[(0, 5), (.4, 6), (.8, 5)], rz=[(0, 1), (.4, -1), (.8, 1)], y=[(0, 1), (.4, 1.2), (.8, 1)])
r.claws((0, 12), (.15, 15), (.3, 11), (.5, 14.5), (.65, 11.5), (.8, 12), lag=.03)
r.new("land", "once", .5)
r.body(rx=[(0, 5, "h"), (.08, -9), (.23, 2), (.36, -.5), (.5, 0)], rz=[(0, 1), (.1, 0)], y=[(0, 1, "h"), (.08, -2.2), (.24, .4), (.38, 0)])
r.claws((0, 12), (.07, -4, "h"), (.12, 11), (.2, -1), (.3, 0))
# Always running. The place for gears, fans and lights, here it is only a faint pulse.
r.new("overlay", "loop", 2)
r.glow((0, 1), (1, 1.05), (2, 1))
animations = write(model, r)

# ---------------------------------------------------------------- files, in the same layout as the skin pack

catalog = [{
    "skin_id": ID, "name": "Vanilla Gun Template",
    "description": "PortalMod's gun with every animation, to build your own from.",
    "framerate": 0, "tintable": False, "texture": f"textures/{ID}.png", "model": f"models/{ID}.bbmodel",
    "animations": f"models/{ID}_animations.json", "first_person_scale": 1.5,
}]
readme = """VANILLA GUN TEMPLATE

1. Open models/animated_gun_template.bbmodel in Blockbench (version 5 or newer) and switch to the Animate tab.
2. Change the model, the texture and the animations.
3. Save the project and reopen the skin selector in Minecraft. The gun reloads by itself.

The animations are found by name. Every one of them is optional, delete what you do not need.

THE GUN (each replaces PortalMod's own motion for that action, including the recoil)
  shoot                    a portal is fired
    shoot_primary            the first portal, otherwise shoot plays
    shoot_secondary          the second portal, otherwise shoot plays
  miss                     the portal could not open there
  lift                     something is picked up. It stays on the last frame until drop, or until hold takes over
  hold                     loops while something is carried
  drop                     the held object is let go
    throw                    it is thrown, otherwise drop plays (others always see drop)
  fizzle                   portals are cleared by an emancipation grill
  equip                    the gun is taken in the hand
  inspect                  the inspect key is pressed, V by default (only you see it)

THE PLAYER
  hurt                     you take damage
  teleport                 you go through a portal, or get teleported

MOVEMENT (one at a time, they fade into each other)
  idle                     loops while nothing else fits
  fidget                   once in a while after standing still for 10 seconds
  walk                     otherwise idle plays
    walk_back, strafe_left, strafe_right, sprint     otherwise walk plays
  sneak                    otherwise idle plays
    sneak_walk               otherwise sneak plays
  water                    floating in water or lava, otherwise idle plays
    swim                     otherwise water plays
  climb, ride, fly         ladders, riding, creative flight, otherwise idle plays
    glide                    elytra, otherwise fly plays
  jump, fall               stay on the last frame, or loop, until you land
  land                     you hit the ground
    land_hard                after about 6 blocks or more, otherwise land plays

OVERLAYS (loop on top of everything else, made for gears, fans and lights)
  overlay                  always
  overlay_primary          while the light on the gun shows the first portal
  overlay_secondary        while it shows the second portal
  low_health               at 30% health or less

Good to know:
- Animations move groups, so put every moving part in a group. Group names are up to you.
- Position, rotation and scale work, with linear, smooth, bezier and step keyframes. Use plain numbers, not Molang.
- For a gear that never jerks, turn it by exactly 360 degrees (or 720, 1080, ...) with linear keyframes.
- Everybody with this mod and this gun sees the animations, in third person as well.
- Cubes named "color" take the portal color, cubes named "accent" take the accent color.
- "first_person_scale" in skin_catalog.json is the size in your own hand. 1.5 is the size of PortalMod's gun.

To make another gun, copy this folder inside portalmod_custom_guns, rename the files and change skin_id, name and
the three paths in skin_catalog.json.

animated_gun_template_animations.json holds the same animations in a separate file, as in the skin pack. It is only
read when the .bbmodel has no gun animations of its own.
"""
texture = (PACK / "textures" / "default.png").read_bytes()

model["textures"][0]["source"] = "data:image/png;base64," + base64.b64encode(texture).decode()
compact = lambda data: json.dumps(data, separators=(",", ":"))
files = {
    "skin_catalog.json": json.dumps(catalog, indent=2),
    f"models/{ID}.bbmodel": compact(model),
    f"models/{ID}_animations.json": compact(animations),
    f"textures/{ID}.png": texture,
    "README.txt": readme,
}
for target in (f"skins/{ID}.zip", f"src/main/resources/{ID}.zip"):
    with zipfile.ZipFile(ROOT / target, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, data in files.items():
            info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            archive.writestr(info, data, zipfile.ZIP_DEFLATED)
    print("wrote", target, len(animations), "animations", (ROOT / target).stat().st_size, "bytes")
