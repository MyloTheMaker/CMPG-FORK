#!/usr/bin/env python3
"""Animates the Portal Innovations gun and builds src/main/resources/built_in_guns.zip from it.

The mod plays these animations on the skin "innovations" as long as the skin pack's own copy has none.
"""
import copy, json, pathlib, random, zipfile
from gun_animations import Rig, mechanical, write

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
    def kick(self, *keys): self.a.add("Barrel", "position", z=keys)

    def hum(self):
        random.seed(4)
        for wire in ("WireTop", "WireRight", "WireLeft"):
            shake = [(round(i * .1, 2), *[round(random.choice((-1, 1)) * random.uniform(*span), 3) for span in ((.12, .34), (.02, .2))]) for i in range(1, 80)]
            self.a.add(wire, "rotation", *[[(0, 0)] + [(k[0], k[axis]) for k in shake] + [(8, 0)] for axis in (1, 2)])

    def glow(self, *keys): self.swell("color", keys, (0, 9, 0), (0, 0, 0))

    def slack(self, *keys):  # shorter and bowed outwards when the front comes closer
        for bone, (x, y, length) in {"WireTop": (2.6, 0, 12), "WireRight": (2.2, 1.2, 14), "WireLeft": (2.2, -1.2, 14)}.items():
            self.a.add(bone, "scale", z=[(k[0], 1 - k[1] / length, *k[2:]) for k in keys], neutral=1.0)
            self.a.add(bone, "rotation", *[[(k[0], f * k[1], *k[2:]) for k in keys] if f else None for f in (x, y)])


r = Innovations()

mechanical(r)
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
