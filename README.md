# CMPG-FORK

A fork of Sellingbakedpotatoes' **Customizable Portal Gun Skins**, the addon for PortalMod (Minecraft 1.16.5, Forge).
It adds animated custom portal guns and loads everything from this repository.

- **[Vanilla gun template](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/animated_gun_template.zip)**: a copy of PortalMod's gun with every animation, to build your own from
- **[Portal Innovations gun](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/innovations_animated.zip)**: a more mechanical example. Its animations are built into the mod
- **[Unit 05](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/unit_05.zip)**: an example with lamps, hands and a machine inside that really works.
- **[Flipside](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/flipside_toggles.zip)**: an example with toggles. Its white panels flip over to black.

Use the fork instead of the original mod, not next to it.

## With or without the mod on the server

Everything about how guns look works on every server, and nothing is needed there. Stands and guns on the ground need the mod on the server, too. If the server does not have it, the mod notices and turns only those off.

If a server **does** have this mod, all of its players need it as well. The same goes for a world you open to LAN.

### Gun stands

Five looks that all work the same: standard, dark, vintage, overgrown and heavy. The standard one is crafted from 3 iron ingots, 2 redstone and 1 smooth stone. Any stand together with black dye, a gold ingot, a vine or an iron block turns into the others. All of them are in the PortalMod creative tab.

Right-click with a portal gun (or PortalMod's interact key) to put it on, and again to take it. The claws open, close around the gun as far as it is wide, and two pistons lift it. Without a gun, the stand turns straight and folds down.

The gun shows the skin of the player who put it there, plays its animations, sounds and particles, lights up the blocks around it, and keeps its toggles, sliders, portals and colors.

Right-click with PortalMod's **wrench** for the settings:

- **Power**: what redstone or an antline indicator next to the stand does. *Fire Once* fires one portal per signal, *Keep Firing* fires as long as there is power, *Turn and Fire* turns and fires again and again like the first stand in Portal. The *Show* settings only show the gun: *Spinning*, *Still*, *Watches Players*, which aims at whoever is closest, or *Up and Down*, which moves between the two heights.
- **Power Off**: whether the portals of the stand stay or close when the power goes off.
- **Fires**: left portal, right portal, or both in turn.
- **Signal**: the stand powers **antlines** and **comparators** next to it when the gun *was taken* or while it *is here*. Good for doors that open once somebody takes the gun.
- **Taking**: *Gun for Everyone* gives each player without a portal gun their own copy and keeps the one on the stand.
- **Pick Up**: with a right-click, or also by just walking up to it.
- **Can Be Taken: No** locks the gun in place.
- **Height** and **Height With Power**: where the pistons stop. With different ones, redstone lifts and lowers the gun.
- Direction, tilt, size, how far it turns and how often it fires.
- **Grip and Copy...** opens a second page: move the gun forward, sideways and up, turn, tilt and roll it in the claws, and open the claws wider or close them tighter. A gun that is turned also fires that way. *Copy This Stand* and *Paste onto This Stand* bring all settings to other stands, except for the direction.

### Guns on the ground

Hold **G** with a portal gun: the gun shows where it will go. Scroll to turn it, Shift + scroll to roll, Ctrl + scroll to tilt, and let go to put it down. It lies on floors, hangs on walls and ceilings, and floats when nothing is in reach. Right-click to pick it up. The wrench opens sliders for its exact place, rotation and size, and can lock it in place. It keeps everything a gun on a stand keeps, its light too.

### Locking a skin to a gun

Hold a portal gun, pick a skin in the skin selector and press **Lock to Gun**. That gun keeps the skin, whatever you select later, so every gun you carry can have its own. Others see the skin of the gun in your hand. If the server has this mod, the skin stays on the gun no matter who holds it. Its toggles and sliders travel with it. *Unlock Gun* takes the lock off. Players who do not have the skin see the holder's own one.

## Animated guns

Name the animations in Blockbench after what they are for. All of them are optional.

| Animation | Plays when | If it is missing |
| --- | --- | --- |
| `shoot` | a portal is fired | PortalMod's recoil |
| `shoot_primary`, `shoot_secondary` | the first or second portal is fired | `shoot` |
| `miss` | the portal could not open there | |
| `lift` | something is picked up. Stays on the last frame until `drop` or `hold` | PortalMod's motion |
| `hold` | loops while something is carried | end of `lift` |
| `drop` | the held object is let go | |
| `throw` | it is thrown. Others see `drop` | `drop` |
| `fizzle` | portals are cleared by an emancipation grill | PortalMod's shake |
| `equip` | the gun is taken in the hand | |
| `inspect` | you press the inspect key, V by default. Only you see it | |
| `toggle.your_name` | you switch it on with the toggle wheel. See below | |
| `hurt` | you take damage | |
| `teleport` | you go through a portal or get teleported | |
| `idle` | nothing else fits. Loops | |
| `fidget` | now and then after standing still for 10 seconds | `idle` |
| `walk` | you walk | `idle` |
| `walk_back`, `strafe_left`, `strafe_right`, `sprint` | you move that way | `walk` |
| `sneak` | you sneak | `idle` |
| `sneak_walk` | you move while sneaking | `sneak` |
| `water` | you float in water or lava | `idle` |
| `swim` | you swim | `water` |
| `climb`, `ride`, `fly` | ladders, riding, creative flight | `idle` |
| `glide` | you use an elytra | `fly` |
| `jump` | you jump. Stays on the last frame, or loops, until you fall or land | |
| `fall` | you fall. Stays on the last frame, or loops, until you land | `jump` |
| `land` | you hit the ground after a jump or a fall | |
| `land_hard` | you fell about 6 blocks or more | `land` |
| `overlay` | always, on top of everything. For gears, fans and lights | |
| `overlay_primary`, `overlay_secondary` | the light on the gun shows that portal | |
| `low_health` | you have 30% health or less | |

- The movement animations, from `idle` to `land_hard`, play one at a time and fade into each other. Everything else plays on top and adds up.
- Animations move groups, with position, rotation and scale. Linear, smooth, bezier and step keyframes work, Molang does not.
- Animations are read from the `.bbmodel`. If it has none of these, the file in the catalog's `animations` field is used.
- `"first_person_scale"` in the catalog sets the size in your own hand. 1.5 is the size of PortalMod's gun.
- Guns with animations look exactly like in Blockbench. The original mod swaps left and right, so writing is backwards. Guns without animations are still drawn that way.

### Toggles

Anything on a gun can be made switchable: panels that flip to another colour, a scope that folds out, lights. Players hold
**B** for the toggle wheel, point at a toggle and let go. Tapping B keeps the wheel open, to click several.

- Add an animation called `toggle.flip_panels`. The wheel shows it as "Flip panels". It plays forwards when it is switched on and stays on the last frame, and plays backwards when it is switched off. The first frame should look like the gun at rest.
- Add `toggle.flip_panels.on` as well for something that loops while it is on.
- Parts that only exist while a toggle is on: scale them to 0 on the first frame.
- A gun can have 32 toggles. Several can be on at once, and they add up with all other animations.
- **Pick one:** put the same word and a slash in front of toggles that belong together, such as `toggle.song/lullaby` and `toggle.song/ode_to_joy`. Switching one on switches the others off. The wheel shows "Song: Lullaby", and formulas call it `q.toggle_song_lullaby`. Version 1.17.1 and older show them as normal toggles.
- They are remembered for every gun, also after a restart, in `portalmod/gun_toggles.properties`. Other players with this mod see them too.
- Guns without toggles need no changes. Version 1.9.1 and older ignore toggles and show the gun switched off.

### Light, hands and camera

Some groups do something because of their name. They need no cubes, the pivot is where they are, and they are animated
like every other group. The animator adds them with "Add light or hands".

| Group | What it does |
| --- | --- |
| `light.12.lamp` | lights up the world around it, in the color of the portal. 12 is how bright, up to 15 |
| `spotlight.14.torch` | lights up the spot the player looks at |
| `halo.10.core` | a soft shine, 10 pixels wide |
| `beam.40.torch` | a beam you can see, 40 pixels long, towards the front of the gun |
| `light.12.ff3020.lamp` | the same in your own color. This works for lights, spotlights, halos and beams. Without one they have the color of the portal |
| `color.lamp` | changes the color of the lights with the same last word, see below |
| `hand_right`, `hand_left` | the player's own arm with their skin, in first person. The pivot is the middle of the fist and the arm points to the front |
| `camera` | its rotation tilts the view of the player holding the gun, up to 20 degrees. Aiming stays the same |

- Lights, halos and beams follow their scale: 0 is off, 1 is on. To put a lamp on the toggle wheel, scale it from 0 to 1 in its toggle.
- A hand only shows while an animation that moves it is playing. Start and end that animation with the hand out of view.
- End the name with a word of your own, as above. Blockbench changes numbers at the end of a name when there are two of the same.
- Cubes named `glass` can have half see-through pixels.
- The light is worked out on every player's own computer, so everyone with this mod sees it, on any server. It is painted onto the blocks, so no chunk has to be built again. It stops at walls, but keeps no monsters away and melts no ice. Players and mobs get brighter, but not colored.
- A light without a color takes the color of a halo or beam that ends with the same name, such as `light.12.lamp` and `halo.9.ffd890.lamp`. A spotlight without either is warm white.
- `/gunlights off` turns the lights off for yourself, `/gunlights fast` shows fewer and simpler ones on slow computers, `/gunlights on` is normal.

### Physics

A group that moves for real, on top of all animations. The pivot is where it is attached, and the weight is in the middle of its cubes. The animator adds it with "Add light, hands or physics".

The name is the kind, then a letter for the axis if you want another one, then a number, then a word of your own: `dangle.charm`, `dangle.40.charm`, `hinge.z.40.sign`.

| Group | What it does | The number | Without one |
| --- | --- | --- | --- |
| `dangle.charm` | hangs down and swings, like a chain | most degrees away from where it is in the model | 180 |
| `balloon.red` | pulls upwards, like a balloon on a string | most degrees | 180 |
| `ribbon.scarf` | light, trails behind and flutters | most degrees | 100 |
| `spring.antenna` | bends and springs back | 1 is very soft, 10 is very stiff | 5 |
| `level.liquid` | stays upright and sloshes | most degrees | 180 |
| `hinge.x.sign` | swings both ways around one axis | most degrees | 90, around X |
| `flap.x.lid` | a lid that only opens upwards, when you land or tip the gun over | most degrees | 70, around X |
| `compass.needle` | its front turns north and wobbles | how strong the magnet is, 1 to 10 | 4, around Y |
| `wheel.z.fan` | spins up when the gun is shaken or shoots, and runs on | for how many seconds | 4, around Z |
| `gyro.core` | keeps its direction and follows slowly | how many seconds that takes | 2 |
| `slide.z.bolt` | slides back and forth and springs back | how many pixels | 2, along Z |
| `loose.screw` | falls and bounces around in a small space | how many pixels | 1 |
| `float.orb` | hovers and follows a little late | how many pixels | 3 |
| `jelly.slime` | is squashed and stretched | how much, in percent | 30 |

- Walking, looking around, shooting and every animation move them. They work for all players, on stands and for guns on the ground.
- Put one inside another for a chain or a long ribbon. A gun can have 48 of them.
- They do not bump into other parts. Use the number so that they do not go through the gun.
- In menus and in the animator, they stay as they are in the model. Version 1.19.0 only knows `dangle`, `spring` and `level`, and older ones leave them all still.
- **[Physics demo](https://raw.githubusercontent.com/MyloTheMaker/CMPG-FORK/main/skins/physics_demo.zip)** has one of each.

### Formulas: animations that react to the game

A keyframe can hold a formula instead of a number, in Blockbench and in the animator. The mod works it out in every frame:

| Formula | What it does |
| --- | --- |
| `q.speed * 5` | turns further the faster the player moves |
| `math.sin(q.life_time * 180) * 4` | swings back and forth once in 2 seconds |
| `q.yaw + 180` as rotation Y | a compass needle that points north |
| `q.distance * 90` | a wheel that rolls while walking |
| `q.is_sneaking ? 30 : 0` | folds down while sneaking |

One keyframe at 0 seconds in `overlay` is enough for something that always reacts. `q.` is short for `query.`, and angles are in degrees.

| | Values |
| --- | --- |
| The player | `health` (health points), `max_health` (health points when unhurt), `health_ratio` (health from 0 to 1), `armor` (armor points), `food` (hunger. Other players see 20), `xp_level` (experience level. Other players see 0), `air_ratio` (breath under water from 0 to 1), `since_hurt` (seconds since taking damage), `heart_rate` (beats per minute. Running, wounds and monsters make it faster), `heart_beats` (heartbeats so far), `is_on_fire` (burning), `is_first_person` (seen through the eyes of the player), `is_me` (you hold it, not another player) |
| Moving | `speed` (blocks per second. Walking is 4.3, sprinting 5.6), `forward_speed` (forwards, or backwards below 0), `side_speed` (to the right, or left below 0), `vertical_speed` (up, or down below 0), `distance` (blocks walked so far. For wheels), `fall_distance` (blocks fallen), `is_on_ground` (standing on something), `is_sneaking` (sneaking), `is_sprinting` (sprinting), `is_swimming` (swimming), `is_in_water` (in water), `is_climbing` (on a ladder), `is_flying` (creative flight), `is_gliding` (with an elytra), `is_riding` (riding) |
| Looking | `yaw` (direction. 0 is south, 180 is north. For compasses), `pitch` (looking down, or up below 0), `turn_speed` (degrees per second to the right), `look_speed` (degrees per second downwards), `target_distance` (blocks to what the player looks at) |
| Where | `x` (coordinate), `y` (height), `z` (coordinate), `dimension` (0 overworld, 1 nether, 2 end, 3 others), `light` (light level around the player), `temperature` (of the biome. Snow is below 0.15, desert 2), `nearest_player` (blocks to the nearest other player), `nearest_monster` (blocks to the nearest monster), `player_angle`, `monster_angle` (where they are. 0 is ahead, 90 to the right) |
| The world | `time_of_day` (0 midnight, 0.25 sunrise, 0.5 noon), `day` (days since the world began), `moon_phase` (0 is the full moon), `rain` (how much it rains), `thunder` (how much it storms) |
| The gun | `portal` (1 first portal, 2 second, 0 none yet), `shots` (portals fired. For counters), `since_shot` (seconds since the last shot), `since_equip` (seconds since it was drawn), `is_carrying` (carrying something) |
| Time | `anim_time` (seconds into this animation), `life_time` (seconds, always running), `clock_hour` (the real time, on the computer of whoever looks), `clock_minute` (real minutes), `clock_second` (real seconds), `clock_month` (real month), `clock_day` (real day of the month) |
| Toggles | `toggle_name` (0 to 1, how far that toggle is switched on) |
| Sliders | `slider_name` (0 to 1, set by the player) |

- Every `q.slider_name` in a formula gives the player a slider next to the toggle wheel, up to 8 for a gun. It starts in the middle, is saved, and other players see the result. One with `hue` in its name is painted as a rainbow. For a lamp the player can color: name it `light.12.ff0000.lamp`, add a group `color.lamp`, and give that `q.slider_hue * 360` as rotation X.
- `math.mod(q.heart_beats, 1)` goes from 0 to 1 with every heartbeat.
- Functions: `math.` with abs, acos, asin, atan, atan2, ceil, clamp, cos, exp, floor, hermite_blend, lerp, lerprotate, ln, max, min, mod, pi, pow, random, random_integer, round, sin, sqrt and trunc.
- Signs: `+ - * / ( )`, `< > <= >= == !=`, `&& || !` and `a ? b : c`.
- It works for the guns of all players. The server only tells everyone their own hunger and levels, so `food` is 20 and `xp_level` 0 for others.
- "Game values" in the animator has a slider for each of them, to try it out. In Blockbench, type for example `q.speed = 4` into the variable placeholders.
- A formula that can not be read counts as a missing number, and the game log says why. Version 1.12.0 and older ignore formulas.

### Lights that change color

Add a group called `color.lamp`. It paints every light, spotlight, halo and beam whose name ends with the same word, such as `light.12.lamp`, and every cube inside the group. It is animated like any other group, but it moves nothing:

| Channel | What it does |
| --- | --- |
| rotation X | goes round the rainbow, in degrees. 120 turns red into green. White stays white |
| position X, Y, Z | adds red, green and blue, from -255 to 255 |
| scale X | how colorful it is. 0 is gray, 1 is normal |
| scale Y | how bright it is |

`q.life_time * 60` as rotation X is a rainbow. In a toggle, it changes the color with the toggle wheel.

### Glow, sounds and particles

- **Glow:** add a second texture in Blockbench and set its render mode to **Emissive**. Faces that use it are fully bright at night. If no face uses it, it covers the whole gun as a glow map.
- **Sounds and particles:** put them in the "Effects" row of an animation. A sound can be one of the game's, such as `minecraft:block.note_block.bell`, or an Ogg Vorbis file packed in with the animator. A particle is one that needs no settings, such as `flame`, or coloured dust, such as `dust#ff2a9f`.
- Other players hear and see them too, if they have this mod and the gun.

### Volume

The toggle wheel has two bars in the corner: one for the sounds of your own gun, and one for all other guns. For guns without toggles, use `/gunvolume 50` and `/gunvolume others 20`. This only changes what you hear.

### Big guns

The mod leaves out what you can not see anyway: the sides of cubes that point away from you, and cubes that would be smaller than a pixel on your screen. For most guns that is about half of all sides, and far away much more.

- A side is only left out if its cube has all six sides and no see-through pixels.
- `/gunstats` shows how many guns, cubes and sides are drawn, and how long that takes in every frame. Good to compare guns.
- `/gundetail full` draws everything, `/gundetail auto` is normal.

### The refresh button

The refresh button in the skin selector asks the site for its approved guns and downloads what is new, without a restart.

### Multiplayer

Guns animate in third person, on you and on every other player. The server only needs PortalMod, not this mod. Each
player who wants to see the animations needs this mod, and the gun has to be in the skin pack or in their own
`portalmod_custom_guns` folder.

### Trying out your own gun

1. Open the skin selector and press **Gun Template**. It saves the template to `portalmod_custom_guns` in the game folder and opens it.
2. Edit the `.bbmodel` in Blockbench 5 or newer and save.
3. Reopen the skin selector. The gun reloads without restarting the game.

`portalmod_custom_guns` takes folders and zips in the skin pack format (`skin_catalog.json`, `models/`, `textures/`).

## The animator

`studio/index.html` is a page for animating a Blockbench gun: give parts a job (claw, gear, barrel…) or a behaviour (springy, dangling, follows another part…), press "Animate for me", change keyframes by hand and export one zip with the model, texture, animations, pictures and a video. The zip also works directly in `portalmod_custom_guns`. How a website reads it is in [studio/FORMAT.md](studio/FORMAT.md).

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
