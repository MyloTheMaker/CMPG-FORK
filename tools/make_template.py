#!/usr/bin/env python3
"""Builds the animated gun template (skins/animated_gun_template.zip and the copy inside the mod).

Shoot, fizzle, lift and drop are PortalMod's own portal gun motions written as Blockbench bezier keyframes. The motions
are quadratic or cubic, so the beziers follow them exactly. The other animations are small examples.
"""
import copy, io, json, math, pathlib, uuid, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "skins" / "portalmod_skin_override"
ID = "animated_gun_template"

# ---------------------------------------------------------------- PortalMod's curves: value and slope at a time

EASE = {
    "linear": (lambda x: x, lambda x: 1.0),
    "quadratic": (lambda x: 1 - (1 - x) ** 2, lambda x: 2 * (1 - x)),
    "cubic": (lambda x: 1 - (1 - x) ** 3, lambda x: 3 * (1 - x) ** 2),
    "back": (lambda x: 1 + 2.70158 * (x - 1) ** 3 + 1.70158 * (x - 1) ** 2,
             lambda x: 3 * 2.70158 * (x - 1) ** 2 + 2 * 1.70158 * (x - 1)),
}


class Curve:
    def __init__(self, start, *parts):  # parts: (ease, target, seconds)
        self.parts, time = [], 0.0
        for ease, target, seconds in parts:
            self.parts.append((ease, start, target, time, seconds))
            start, time = target, round(time + seconds, 4)
        self.times = [0.0] + [round(p[3] + p[4], 4) for p in self.parts]

    def at(self, time, side):
        """side +1: just after this time, -1: just before it"""
        for ease, start, end, begin, seconds in self.parts:
            inside = begin <= time < begin + seconds - 1e-6 if side > 0 else begin + 1e-6 < time <= begin + seconds + 1e-6
            if inside:
                x = (time - begin) / seconds
                value, slope = EASE[ease]
                return start + (end - start) * value(x), (end - start) * slope(x) / seconds
        return (self.parts[0][1] if time <= 0 else self.parts[-1][2]), 0.0


ZERO = Curve(0, ("linear", 0, 0.01))


def scaled(curve, factor):
    return Curve(curve.parts[0][1] * factor, *[(e, end * factor, s) for e, _, end, _, s in curve.parts])


def keyframes(channel, curves):
    axes = [c or ZERO for c in curves]
    times = sorted({t for c in curves if c for t in c.times})
    result = []
    for i, time in enumerate(times):
        before = (time - times[i - 1]) / 3 if i else 0.1
        after = (times[i + 1] - time) / 3 if i + 1 < len(times) else 0.1
        values = [c.at(time, 1)[0] for c in axes]
        result.append({
            "channel": channel,
            "data_points": [{a: str(round(v, 4) + 0.0) for a, v in zip("xyz", values)}],
            "uuid": uid(f"{channel}{time}{len(result)}{values}"),
            "time": time, "color": -1, "interpolation": "bezier", "bezier_linked": False,
            "bezier_left_time": [round(-before, 5)] * 3,
            "bezier_left_value": [round(-c.at(time, -1)[1] * before, 5) + 0.0 if i else 0.0 for c in axes],
            "bezier_right_time": [round(after, 5)] * 3,
            "bezier_right_value": [round(c.at(time, 1)[1] * after, 5) + 0.0 if i + 1 < len(times) else 0.0 for c in axes],
        })
    return result


def uid(text):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "cmpg-fork/" + ID + "/" + text))


# ---------------------------------------------------------------- model: the pack's portal gun, moved to where guns sit

model = json.loads((PACK / "models" / "portalgun.bbmodel").read_text())
SHIFT = (8, 0, 4.5)
move = lambda v: [round(a + b, 5) for a, b in zip(v, SHIFT)]
for element in model["elements"]:
    for key in ("from", "to", "origin"):
        element[key] = move(element[key])
groups = {g["name"]: g for g in model["groups"]}
for group in model["groups"]:
    group["origin"] = move(group["origin"])
# Pivots: "gun" turns around the hand, the claws open at the point where they meet the gun.
groups["gun"]["origin"] = [8, -1.8, 14]


# A gear on the back for the overlay animation: a mount that follows the slope of the shell, and the part that spins.
def add_group(name, parent, origin, rotation=(0, 0, 0)):
    group = copy.deepcopy(groups["shell"])
    group.update(name=name, uuid=uid("group " + name), origin=list(origin), rotation=list(rotation))
    model["groups"].append(group)
    groups[name] = group
    node = {"uuid": group["uuid"], "isOpen": True, "children": []}
    find(model["outliner"], groups[parent]["uuid"])["children"].append(node)


def find(nodes, wanted):
    for node in nodes:
        if isinstance(node, dict):
            found = node if node["uuid"] == wanted else find(node["children"], wanted)
            if found:
                return found


def add_cube(name, parent, low, high, angle):
    cube = {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0,
            "allow_mirror_modeling": True, "from": low, "to": high, "autouv": 0, "color": 4,
            "rotation": [0, 0, angle], "origin": GEAR, "type": "cube", "uuid": uid("cube " + name),
            "faces": {side: {"uv": GEAR_UV, "texture": 0} for side in ("north", "east", "south", "west", "up", "down")}}
    model["elements"].append(cube)
    find(model["outliner"], groups[parent]["uuid"])["children"].append(cube["uuid"])


GEAR = [8, 1.7, 11.8]
GEAR_UV = [9, 21, 10, 23]  # a plain grey part of the texture
add_group("gear_mount", "shell", GEAR, (12.5, 0, 0))
add_group("gear", "gear_mount", GEAR)
for index, angle in enumerate((0, 45, 90, 135)):
    x, y, z = GEAR
    add_cube(f"gear_tooth_{index + 1}", "gear", [x - 1.5, y - .3, z - .2], [x + 1.5, y + .3, z + .3], angle)
model["name"] = ID
model["model_identifier"] = ID

# ---------------------------------------------------------------- animations

DEG = math.degrees
CLAW = DEG(2.2689 - 1.5708)
CLAWS = Curve(0, ("cubic", CLAW, .1), ("quadratic", 0, .4))
CLAWS_OPEN = Curve(0, ("back", CLAW, .2))
CLAWS_CLOSE = Curve(CLAW, ("quadratic", 0, .4))
# Blockbench shows the gun mirrored compared to the game, which flips the sign of Y and Z rotations.
RECOIL_X = Curve(0, ("cubic", 30, .1), ("quadratic", 0, .4))
RECOIL_Y = Curve(0, ("quadratic", -15, .2), ("quadratic", 0, .3))
SHAKE = Curve(0, *[("linear", -v, .1) for v in (10, -10, 5, -5, 0)])
LIFT = Curve(0, ("cubic", 5, .1))
LOWER = Curve(5, ("quadratic", 0, .2))


def claws(curve):
    return {"clawLeft": {"rotation": (None, scaled(curve, LEFT), None)},
            "clawRight": {"rotation": (None, scaled(curve, -LEFT), None)},
            "clawTop": {"rotation": (scaled(curve, TOP), None, None)}}


LEFT, TOP = 1, 1

ANIMATIONS = {
    "shoot": ("once", {"gun": {"rotation": (RECOIL_X, RECOIL_Y, None)},
                       "grip": {"position": (None, None, Curve(0, ("cubic", 3, .1), ("quadratic", 0, .4)))},
                       **claws(CLAWS)}),
    "fizzle": ("once", {"gun": {"rotation": (None, None, SHAKE)}}),
    "lift": ("hold", {"gun": {"rotation": (scaled(LIFT, 1.5), scaled(LIFT, -1), scaled(LIFT, -.5))},
                      "grip": {"position": (None, None, Curve(0, ("cubic", 1, .1)))},
                      **claws(CLAWS_OPEN)}),
    "drop": ("once", {"gun": {"rotation": (scaled(LOWER, 1.5), scaled(LOWER, -1), scaled(LOWER, -.5))},
                      "grip": {"position": (None, None, Curve(1, ("cubic", 0, .3)))},
                      **claws(CLAWS_CLOSE)}),
}



def smooth(channel, *frames):
    """Smooth keyframes: (time, (x, y, z)), ..."""
    return [{"channel": channel, "data_points": [dict(zip("xyz", map(str, values)))], "uuid": uid(f"{channel}{time}{values}"),
             "time": time, "color": -1, "interpolation": "catmullrom"} for time, values in frames]


def linear(channel, *frames):
    return [{**frame, "interpolation": "linear"} for frame in smooth(channel, *frames)]


# The gun hangs back a little when you jump, floats up when you fall and dips when you land.
UP, DOWN = ((-4, 0, 0), (0, -.6, 0)), ((5, 0, 0), (0, .6, 0))
EXAMPLES = {
    "idle": ("loop", {"gun": smooth("rotation", (0, (0, 0, 0)), (1, (.8, 0, .4)), (2, (0, 0, 0)), (3, (-.8, 0, -.4)), (4, (0, 0, 0)))
                      + smooth("position", (0, (0, 0, 0)), (1, (0, .15, 0)), (2, (0, 0, 0)), (3, (0, -.15, 0)), (4, (0, 0, 0)))}),
    "jump": ("hold", {"gun": smooth("rotation", (0, (0, 0, 0)), (.15, UP[0])) + smooth("position", (0, (0, 0, 0)), (.15, UP[1]))}),
    "fall": ("loop", {"gun": smooth("rotation", (0, DOWN[0]), (.15, (5, 0, 1)), (.45, (5, 0, -1)), (.6, DOWN[0]))
                      + smooth("position", (0, DOWN[1]), (.6, DOWN[1]))}),
    "land": ("once", {"gun": smooth("rotation", (0, DOWN[0]), (.1, (-6, 0, 0)), (.4, (0, 0, 0)))
                      + smooth("position", (0, DOWN[1]), (.1, (0, -1, 0)), (.4, (0, 0, 0)))}),
    "overlay": ("loop", {"gear": linear("rotation", (0, (0, 0, 0)), (3, (0, 0, 360)))}),
}

animations = []
for name, (loop, bones) in {**ANIMATIONS, **EXAMPLES}.items():
    animators, length = {}, 0.0
    for bone, channels in bones.items():
        frames = channels if isinstance(channels, list) else [
            k for channel, curves in channels.items() for k in keyframes(channel, curves)]
        for frame in frames:
            frame["uuid"] = uid(name + bone + frame["uuid"])
        length = max([length] + [f["time"] for f in frames])
        animators[groups[bone]["uuid"]] = {"name": bone, "type": "bone", "rotation_global": False,
                                           "quaternion_interpolation": False, "keyframes": frames}
    animations.append({"uuid": uid(name), "name": name, "loop": loop, "override": False, "length": length,
                       "snapping": 20, "selected": False, "group_name": "", "scope": 0, "anim_time_update": "",
                       "blend_weight": "", "start_delay": "", "loop_delay": "", "animators": animators})
model["animations"] = animations

# ---------------------------------------------------------------- files, in the same layout as the skin pack

catalog = [{
    "skin_id": ID, "name": "Animated Gun Template",
    "description": "All the animations to build your own gun from.",
    "framerate": 0, "tintable": False, "texture": f"textures/{ID}.png", "model": f"models/{ID}.bbmodel",
    "animations": f"models/{ID}_animations.json",
}]
readme = """ANIMATED PORTAL GUN TEMPLATE

1. Open models/animated_gun_template.bbmodel in Blockbench (version 5 or newer) and switch to the Animate tab.
2. Change the model, the texture and the animations.
3. Save the project and reopen the skin selector in Minecraft. The gun reloads by itself.

The animations are found by name:
  shoot    a portal is fired
  fizzle   portals are cleared by an emancipation grill
  lift     something is picked up. It stays on the last frame (or loops) until drop starts
  drop     the held object is let go

  idle     always loops while you stand or walk
  jump     you jump. It stays on the last frame (or loops) until you fall or land
  fall     you fall. It stays on the last frame (or loops) until you land
  land     you hit the ground after a jump or a fall
  overlay  never stops, whatever else is playing. Made for gears, fans and lights

Good to know:
- Animations move groups, so put every moving part in a group. Group names are up to you.
- Every animation is optional. Without fall, jump stays until you land. Without jump or land, idle keeps playing.
- Idle, jump, fall and land fade into each other. The other animations play on top of them and add up.
- For a gear that never jerks, turn it by exactly 360 degrees (or 720, 1080, ...) with linear keyframes.
- Shoot, fizzle, lift and drop replace PortalMod's own motion for that action, including the recoil of the whole gun.
  Delete one of them to get PortalMod's recoil for that action back.
- Position, rotation and scale work, with linear, smooth, bezier and step keyframes. Use plain numbers, not Molang.
- Like PortalMod's own animations, they play in your first person view. Overlay plays everywhere.
- Cubes named "color" take the portal color, cubes named "accent" take the accent color.

To make another gun, copy this folder inside portalmod_custom_guns, rename the files and change skin_id, name and
the three paths in skin_catalog.json.

animated_gun_template_animations.json holds the same animations in a separate file, as in the skin pack. It is only
read when the .bbmodel has no gun animations of its own.
"""
files = {
    "skin_catalog.json": json.dumps(catalog, indent=2),
    f"models/{ID}.bbmodel": json.dumps(model, separators=(",", ":")),
    f"models/{ID}_animations.json": json.dumps(animations, indent=2),
    f"textures/{ID}.png": (PACK / "textures" / "portalgun.png").read_bytes(),
    "README.txt": readme,
}
buffer = io.BytesIO()
with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as archive:
    for name, data in files.items():
        info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
        info.external_attr = 0o644 << 16
        archive.writestr(info, data, zipfile.ZIP_DEFLATED)
for target in (ROOT / "skins" / f"{ID}.zip", ROOT / "src/main/resources" / f"{ID}.zip"):
    target.write_bytes(buffer.getvalue())
    print("wrote", target.relative_to(ROOT), len(buffer.getvalue()), "bytes")
