# CMPG-FORK

A fork of Sellingbakedpotatoes' **Customizable Portal Gun Skins**, the addon for PortalMod (Minecraft 1.16.5, Forge).
It adds animated custom portal guns and loads everything from this repository.

**[Download the animated gun template](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/animated_gun_template.zip)**

Use it instead of the original mod, not next to it.

## Animated guns

Name the animations in Blockbench after what they are for:

| Animation | Plays when |
| --- | --- |
| `shoot` | a portal is fired |
| `fizzle` | portals are cleared by an emancipation grill |
| `lift` | something is picked up. Stays on the last frame, or loops, until `drop` |
| `drop` | the held object is let go |
| `idle` | always, while you stand or walk. Loops |
| `jump` | you jump. Stays on the last frame, or loops, until you fall or land |
| `fall` | you fall. Stays on the last frame, or loops, until you land |
| `land` | you hit the ground after a jump or a fall |
| `overlay` | always, whatever else is playing. For gears, fans and lights. Loops |

`jumping`, `falling`, `landing` and `constant` work as names too.

- Each animation is optional. `shoot`, `fizzle`, `lift` and `drop` replace PortalMod's own motion for that action, recoil included.
- `idle`, `jump`, `fall` and `land` fade into each other. Everything else plays on top and adds up.
- They play in your first person view. `overlay` also plays in third person and in menus.
- Animations move groups, with position, rotation and scale. Linear, smooth, bezier and step keyframes work, Molang does not.
- Animations are read from the `.bbmodel`. If it has none of these, the file in the catalog's `animations` field is used.
- Guns without animations look and behave exactly like in the original mod.

### Trying out your own gun

1. Open the skin selector and press **Gun Template**. It saves the template to `portalmod_custom_guns` in the game folder and opens it.
2. Edit the `.bbmodel` in Blockbench 5 or newer and save.
3. Reopen the skin selector. The gun reloads without restarting the game.

`portalmod_custom_guns` takes folders and zips in the skin pack format (`skin_catalog.json`, `models/`, `textures/`).

## The skins folder

| File | Used for |
| --- | --- |
| `portalmod_skin_override/` | the skin pack |
| `portalmod_skin_override.zip` | the same pack zipped, which is what the mod downloads. Built automatically |
| `featured` | the Featured tab |
| `portal_skins.json`, `portal_entitlements.json` | portal color skins and who owns them |
| `site_sync.json` | what the last sync got from the site |

The **Sync skins** action copies the approved skins from [the site](https://portal-skin-forge.base44.app/api-skins) every
10 minutes. Skins added to the folder by hand are kept.

## Building

`./gradlew build` with Java 8, the jar ends up in `build/libs`. The Build action does the same and also tests the mod in
the real game. `tools/make_template.py` rebuilds the template.
