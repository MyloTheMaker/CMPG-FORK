#!/usr/bin/env python3
"""Copies the approved skins of the PortalCraft Texture Forge site into skins/portalmod_skin_override and zips them.

It produces the same pack as the site's own /pack page. Runs every 10 minutes in .github/workflows/sync-skins.yml.
Skins that somebody added to the folder by hand are kept.

  sync_skins.py            sync with the site, then build the zip
  sync_skins.py --zip      only build the zip
"""
import json, pathlib, re, sys, time, urllib.parse, urllib.request, zipfile

SITE = "https://portal-skin-forge.base44.app"  # the data shown on SITE/api-skins
API = SITE + "/api/apps/69f4b89c93a77477e1a8f2eb/entities/"
SKINS = pathlib.Path(__file__).resolve().parent.parent / "skins"
PACK = SKINS / "portalmod_skin_override"
STATE = SKINS / "site_sync.json"
PAGE = 500
MAX_FILE = 16 * 1024 * 1024
SAFE_ID = re.compile(r"[A-Za-z0-9_\-]{1,128}")
SAFE_FILE = re.compile(r"[A-Za-z0-9_\-. ()]{1,128}")


def get(url):
    if urllib.parse.urlsplit(url).scheme != "https":
        raise ValueError("not an https address")
    request = urllib.request.Request(url, headers={"User-Agent": "CMPG-FORK skin sync"})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                data = response.read(MAX_FILE + 1)
            if len(data) > MAX_FILE:
                raise ValueError("file is too large")
            return data
        except OSError:
            if attempt == 2:
                raise
            time.sleep(3 * (attempt + 1))


def records(entity):
    result, seen = [], set()
    while True:
        page = json.loads(get(f"{API}{entity}?sort=-created_date&limit={PAGE}&skip={len(result)}"))
        if not isinstance(page, list):
            raise SystemExit(f"Unexpected answer for {entity}, nothing was changed")
        fresh = [r for r in page if r.get("id") not in seen]
        seen.update(r.get("id") for r in fresh)
        result += fresh
        if len(page) < PAGE or not fresh:
            return result


def dump(data):
    return (json.dumps(data, indent=2, ensure_ascii=False) + "\n").encode()


def write(path, data):
    if not path.is_file() or path.read_bytes() != data:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)


def animations(model):
    found = json.loads(model).get("animations")
    return dump(found if isinstance(found, list) else [])


def sync():
    old = json.loads(STATE.read_text()) if STATE.is_file() else {}
    old_files, old_ids = old.get("files", {}), set(old.get("skins", []))
    catalog_file = PACK / "skin_catalog.json"
    old_catalog = json.loads(catalog_file.read_text()) if catalog_file.is_file() else []

    # The newest upload wins if two approved skins share an ID.
    skins = {}
    for skin in records("Texture"):
        if skin.get("status") == "approved":
            if SAFE_ID.fullmatch(skin.get("skin_id") or "") and skin.get("texture_url"):
                skins.setdefault(skin["skin_id"], skin)
            else:
                print("skipped, unusable skin ID or no texture:", repr(skin.get("skin_id")))
    if not skins or len(skins) < len(old_ids) / 2:
        raise SystemExit(f"The site only returned {len(skins)} skins (last time {len(old_ids)}), nothing was changed")

    files, failed = {}, []

    def fetch(path, url, check):
        """Uploads never change under the same address, so files that are already here are not downloaded again."""
        target = PACK / path
        if not (target.is_file() and old_files.get(path) == url):
            data = get(url)
            check(data)
            write(target, data)
        files[path] = url

    def is_png(data):
        if data[:8] != b"\x89PNG\r\n\x1a\n":
            raise ValueError("not a PNG")

    def is_model(data):
        if not isinstance(json.loads(data), dict):
            raise ValueError("not a Blockbench model")

    def keep_old(paths):
        for path in paths:
            if path in old_files and (PACK / path).is_file():
                files[path] = old_files[path]

    catalog, old_entries = [], {e.get("skin_id"): e for e in old_catalog}
    for skin_id, skin in sorted(skins.items(), key=lambda item: ((item[1].get("name") or "").lower(), item[0])):
        framerate = int(skin.get("framerate") or 0)
        texture = f"textures/{skin_id}{'_anim' if framerate > 0 else ''}.png"
        entry = {"skin_id": skin_id, "name": skin.get("name") or skin_id, "description": skin.get("description") or "",
                 "framerate": framerate, "tintable": bool(skin.get("tintable")), "texture": texture}
        try:
            fetch(texture, skin["texture_url"], is_png)
            if skin.get("model_url"):
                model_id = skin.get("model_skin_id") or skin_id
                if not SAFE_ID.fullmatch(model_id):
                    raise ValueError("unusable model ID")
                model, separate = f"models/{model_id}.bbmodel", f"models/{model_id}_animations.json"
                if model not in files:
                    fetch(model, skin["model_url"], is_model)
                    write(PACK / separate, animations((PACK / model).read_bytes()))
                    files[separate] = skin["model_url"]
                entry["model"], entry["animations"] = model, separate
            catalog.append(entry)
        except (OSError, ValueError) as error:
            failed.append(skin_id)
            print(f"could not fetch {skin_id}: {error}")
            if skin_id in old_entries:
                catalog.append(old_entries[skin_id])
                keep_old([old_entries[skin_id].get(k) for k in ("texture", "model", "animations")])

    if len(failed) > len(skins) / 4:
        raise SystemExit("Too many downloads failed, nothing was committed")

    for hidden in records("BannedTexture"):  # PortalMod's own textures the site also puts into its pack
        path = f"textures/{hidden.get('name')}.png"
        if hidden.get("texture_url") and SAFE_FILE.fullmatch(hidden.get("name") or "") and path not in files:
            try:
                fetch(path, hidden["texture_url"], is_png)
            except (OSError, ValueError) as error:
                print(f"could not fetch hidden texture {hidden['name']}: {error}")
                keep_old([path])

    if old_ids:
        catalog += [e for e in old_catalog if e.get("skin_id") not in skins and e.get("skin_id") not in old_ids]
    in_use = {e.get(k) for e in catalog for k in ("texture", "model", "animations")} | set(files)
    for path in old_files if old_files else [str(p.relative_to(PACK)) for p in PACK.glob("*/*")]:
        if path not in in_use:
            (PACK / path).unlink(missing_ok=True)

    write(catalog_file, dump(catalog))
    write(STATE, dump({"skins": sorted(skins), "files": dict(sorted(files.items()))}))
    print(f"{len(skins)} skins, {sum('model' in e for e in catalog)} with a model, {len(failed)} failed")


def build_zip():
    target, temporary = SKINS / "portalmod_skin_override.zip", SKINS / "pack.tmp"
    with zipfile.ZipFile(temporary, "w", zipfile.ZIP_DEFLATED) as archive:
        for path in sorted(p for p in PACK.rglob("*") if p.is_file()):
            info = zipfile.ZipInfo(str(path.relative_to(SKINS)), (2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            archive.writestr(info, path.read_bytes(), zipfile.ZIP_DEFLATED)
        if STATE.is_file():  # tells the mod's refresh button which uploads are already in here
            info = zipfile.ZipInfo(f"{PACK.name}/{STATE.name}", (2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            archive.writestr(info, STATE.read_bytes(), zipfile.ZIP_DEFLATED)
    if target.is_file() and target.read_bytes() == temporary.read_bytes():
        temporary.unlink()
    else:
        temporary.replace(target)
        print("zip updated:", target.stat().st_size, "bytes")


if __name__ == "__main__":
    if "--zip" not in sys.argv:
        sync()
    build_zip()
