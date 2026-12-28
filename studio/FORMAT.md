# Gun package format

The animator (`index.html`) saves one zip per gun, named `<name>-<id>.zip`.

| File | What it is |
| --- | --- |
| `gun.json` | Start here: ID, name, description, artist, list of animations and the paths of all other files |
| `models/<id>.bbmodel` | The Blockbench model with all finished animations inside |
| `models/<id>_animations.json` | The same animations on their own |
| `textures/<id>.png` | The texture |
| `preview/video.mp4` | Turning preview, 1280×720 (`.webm` in browsers that cannot write MP4) |
| `preview/*.png` | `front`, `back`, `left`, `right`, `top`, `bottom`, `corner`, `corner_back`; 1024×1024, transparent |
| `sounds/*.ogg` | Copies of the gun's own sounds, only if it has some |
| `skin_catalog.json` | Lets the mod read the zip directly from the `portalmod_custom_guns` folder |
| `studio.json` | The editable project, for opening the zip in the animator again |

```json
{
  "format": "portal-gun",
  "format_version": 1,
  "id": "k3v9x0q7ab",
  "name": "My gun",
  "description": "Chosen by the artist",
  "artist": "Optional, or null",
  "created": "2026-12-26T20:00:00.000Z",
  "glows": true,
  "sounds": ["zap"],
  "particles": true,
  "animations": [{"name": "shoot", "length": 0.7, "loop": "once"}],
  "toggles": ["flip_panels"],
  "lights": true,
  "hands": true,
  "files": {
    "model": "models/k3v9x0q7ab.bbmodel",
    "animations": "models/k3v9x0q7ab_animations.json",
    "texture": "textures/k3v9x0q7ab.png",
    "video": "preview/video.mp4",
    "screenshots": {"front": "preview/front.png"},
    "thumbnail": "preview/corner.png"
  }
}
```

- The ID is 10 random characters from `0-9a-z`. It stays the same when the same gun is exported again. The site has the last word: refuse an ID that belongs to someone else's gun.
- `video` is `null` when the browser could not record one.
- Glowing textures, sounds and particles are all inside the `.bbmodel`, so a site only has to store that one file. `glows`, `sounds`, `particles`, `lights` and `hands` are there to show badges.
  - Glow: a second texture with Blockbench's render mode "Emissive". It lights up the faces that use it, or the whole gun as a glow map if no face does.
  - Sounds and particles: keyframes in the "Effects" row of an animation. The sound files are in `gun_sounds`, which Blockbench drops when it saves the project, so make changes in the animator.
- Springy, dangling and other behaviours are already baked into normal keyframes.

## Several guns at once

`readGunPackages(files)` takes any number of zips, and zips that hold gun zips. It gives one result per gun, either `{file, gun}` or `{file, error}`.

## Prompt for Base44

Paste this together with the contents of `read-gun-package.js`:

> Add an "Upload guns" page. It has a drop area and a file input with accept=".zip" and multiple. Install fflate and add the attached read-gun-package.js unchanged. Call readGunPackages(files, progress) and show a progress bar. Then list every result as a card: for a gun show the thumbnail, name, description, number of animations, badges for glows, hasSounds and hasParticles, and a tick box that is on; for an error show the file name and the error in red. An "Upload selected" button uploads the ticked guns one after another, showing for each card waiting, uploading, done or failed, with a "Try again" button on failed ones. One failure must not stop the others. For each gun: upload every returned file with the normal file upload, then save a Texture record with skin_id = id, name, description, framerate = 0, tintable = false, texture_url = texture, model_url = model, and the usual review status. Leave model_skin_id empty. Add new optional fields artist, video_url, thumbnail_url, screenshots (object of side to URL), animations (list), glows, has_sounds and has_particles (yes or no). If a Texture with that skin_id already exists: update it when it belongs to the same user, otherwise mark the card as failed with "This ID is already taken. Press New ID in the animator and export again." On the skin page, show the video first and then the screenshots.
