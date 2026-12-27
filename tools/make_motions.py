#!/usr/bin/env python3
"""Writes the ready-made motions of gun_animations.py as data for the animation studio (studio/index.html)."""
import json, pathlib, re
from gun_animations import Rig, mechanical


class Recorder(Rig):
    def new(self, name, loop, length):
        self.m = {"loop": loop, "length": length}
        self.motions = getattr(self, "motions", {})
        self.motions[name] = self.m

    def body(self, rx=None, ry=None, rz=None, x=None, y=None, z=None):
        self.m["rot"], self.m["pos"] = [rx or 0, ry or 0, rz or 0], [x or 0, y or 0, z or 0]

    def claws(self, *keys, lag=.012): self.m["claw"], self.m["lag"] = keys, lag
    def front(self, *keys): self.m["front"] = keys
    def reach(self, *keys): self.m["reach"] = keys
    def spin(self, *keys): self.m["spin"] = keys
    def kick(self, *keys): self.m["kick"] = keys
    def slack(self, *keys): self.m["slack"] = keys
    def glow(self, *keys): self.m["glow"] = keys
    def hum(self): self.m["hum"] = 1


r = Recorder()
mechanical(r)
text = json.dumps(r.motions, separators=(",", ":"))
page = pathlib.Path(__file__).resolve().parent.parent / "studio" / "index.html"
if page.is_file():
    html = page.read_text()
    page.write_text(re.sub(r"(const MOTIONS = ).*?;\n", lambda m: m.group(1) + text + ";\n", html, count=1))
print(len(r.motions), "motions", len(text), "bytes")
