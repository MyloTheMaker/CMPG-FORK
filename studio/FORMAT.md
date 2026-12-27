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
  "animations": [{"name": "shoot", "length": 0.7, "loop": "once"}],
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
- Springy, dangling and other behaviours are already baked into normal keyframes.

## Prompt for Base44

Paste this together with the contents of `read-gun-package.js`:

> Add an "Upload gun package" button to the skin upload page that takes one .zip. Install fflate and add the attached read-gun-package.js unchanged. Call readGunPackage(file) and show its error message if it throws. Then show a preview page with the name, description, animation list, screenshots and video. When the user confirms, upload every returned file with the normal file upload and save a Texture record: skin_id = id, name, description, framerate = 0, tintable = false, texture_url = texture, model_url = model, and the usual review status. Leave model_skin_id empty. Add new optional fields artist, video_url, thumbnail_url, screenshots (object of side to URL) and animations (list). If a Texture with that skin_id already exists: update it when it belongs to the same user, otherwise refuse with "This ID is already taken. Press New ID in the animator and export again." On the skin page, show the video first and then the screenshots.
