<img src="shared/resources/assets/swiftframe/icon.png" width="128" alt="SwiftFrame icon: Steve running with a trail of frames behind him">

# SwiftFrame

SwiftFrame is a client-side Fabric mod for Minecraft Java Edition. It draws frames faster, blurs movement, and keeps your aim smooth when your FPS are lower than your monitor's refresh rate.

**More FPS.** Minecraft and Sodium send the graphics card many small commands every frame. SwiftFrame keeps those lists on the card and sends fewer commands. In a 36-mod PvP pack on 26.1, a field went from 1,256 to 1,829 FPS on the test PC. The picture stays the same. This part is on by default, on 1.21.6 to 1.21.11 and 26.1.

**Motion blur.** SwiftFrame works out how far each pixel moved since the last frame, from the camera, the mobs and the item in your hand, and blurs it along that path. It uses only the current picture, so it adds no frame of delay and leaves no ghost trails. A sword swing at 60 FPS reads as one movement instead of a few separate swords. It costs about 0.3 ms per frame. Off by default.

**Extra frames.** When your FPS are below your refresh rate, SwiftFrame shows the last picture again at every refresh, turned to where your mouse points now. At 30 FPS on a 180 Hz monitor, the view turned 180 times per second. Walking, mobs and your hand keep the game's FPS. Off by default.

| Without motion blur | With motion blur |
|---|---|
| ![A sword in the middle of a swing, sharp](docs/swing-without.png) | ![The same moment of the swing, the sword is blurred along its path](docs/swing-with.png) |

Both pictures show the same point of the swing at 60 FPS.

SwiftFrame works next to [Sodium](https://modrinth.com/mod/sodium) and does not replace it. It does not change game logic or networking, and it never moves the mouse or presses anything. Extra frames read the mouse position and nothing else.

**SwiftFrame is vibe coded.** An AI model (Claude) wrote all of the code, the tests and this page. It was measured and checked as described below, on one PC. Read the source if that matters to you, and keep a backup of your settings as with any new mod.

## Changed in 1.2.0

- The mod is now called SwiftFrame. It was called Framelift before. Delete the old `framelift` jar, because the game does not start with both. The settings files have new names too, so changes you made in `config/framelift.properties` have to be made again.
- Motion blur and extra frames are new. Both are off until you turn them on.
- SwiftFrame has a settings screen in [Mod Menu](https://modrinth.com/mod/modmenu), with a preview of your settings at 30, 60 and 120 FPS.
- There are jars for 1.21 to 1.21.5 and for 26.2 to 26.4.

## Changed in 1.1.0

Version 1.0.0 showed frames through a second window on top of the game (`flip_present`). Together with StableFPS, which reads the mouse on its own thread, that broke mouse movement. The whole feature is gone, and so is every other hook outside rendering. **If you have 1.0.0, replace it.**

Averages are lower than in 1.0.0 because of that, but the slowest frames are now faster than without the mod, where 1.0.0 made them slightly slower.

## Measured gains

| Without SwiftFrame | With SwiftFrame |
|---|---|
| ![A field at noon, the FPS counter shows 1,319 FPS](docs/before.png) | ![The same field with the same picture, the FPS counter shows 1,853 FPS](docs/after.png) |

Both pictures come from the same run of that pack at 1920x1080, a few seconds apart, so the clouds have moved a little. The counter is the one from Sodium Extra.

Minecraft 26.1 with Sodium 0.8.9, Sodium Extra, ImmediatelyFast, Lithium, Entity Culling, StableFPS, Fabric API and about 30 other mods, 1920x1080, render distance 10, V-Sync off, Ryzen 7 9800X3D, RTX 5070 Ti, Windows 11.

| Scene | Off | On | 1% low | 0.1% low |
|---|---|---|---|---|
| Standing in a field at night | 1,256 FPS | 1,829 FPS | 675 to 908 | 397 to 426 |
| Moving along a fixed path | 1,218 FPS | 1,706 FPS | 635 to 890 | 344 to 444 |
| 64 mobs and 24 dropped items in view | 914 FPS | 1,617 FPS | 463 to 786 | 202 to 425 |

With motion blur and extra frames off, in all three scenes, 0 of 2,073,600 pixels differ between SwiftFrame on and off.

### What each switch adds

Each row is one switch turned off while the others stay on, in the same pack.

| Switch | What it does | Field | Mobs and items |
|---|---|---|---|
| `terrain_indirect` | Keeps Sodium's terrain draw lists on the GPU and draws them with indirect calls | 0.235 ± 0.008 ms | 0.409 ± 0.011 ms |
| `shared_fences` | Uses one GPU fence per frame instead of one per buffer | 0.053 ± 0.002 ms | 0.088 ± 0.015 ms |
| `stream_vertices` | Writes entity, item and effect vertices into a mapped ring buffer | 0.013 ± 0.019 ms (noise) | 0.242 ± 0.006 ms |
| `skip_empty_blocks` | Skips preparing the moving-block renderer when no block moves | no FPS change here, but 0.05 ms less processor time and 264 to 102 KB less garbage per frame | no FPS change here, 573 to 248 KB less garbage per frame |

### Remove Nvidium

With Nvidium 0.4.3-beta13 in the same pack, the field reaches 1,526 FPS with SwiftFrame. Without Nvidium it reaches 1,829. Nvidium asks the driver every frame whether its uploads are done, which took about 17% of the render thread, and it replaces the terrain drawing that `terrain_indirect` speeds up.

## Supported versions

Motion blur, extra frames and the settings screen work on every version from 1.21 to 1.21.11 and from 26.1 to 26.4.1. The FPS switches exist only where they help. Version 1.1.0 was measured with them off and on in turn at 1920x1080, render distance 10, with only Sodium installed. 1.2.0 did not change them.

| Minecraft | Jar | Sodium | Off | On | Gain |
|---|---|---|---|---|---|
| 1.21.6 | `swiftframe-1.2.0+mc1.21.8.jar` | 0.7.3 | 1,421 FPS | 1,491 FPS | 1.05x |
| 1.21.7 | `swiftframe-1.2.0+mc1.21.8.jar` | 0.7.3 | 1,455 FPS | 1,516 FPS | 1.04x |
| 1.21.8 | `swiftframe-1.2.0+mc1.21.8.jar` | 0.7.3 | 1,464 FPS | 1,512 FPS | 1.03x |
| 1.21.9 | `swiftframe-1.2.0+mc1.21.10.jar` | 0.7.3 | 1,488 FPS | 1,551 FPS | 1.04x |
| 1.21.10 | `swiftframe-1.2.0+mc1.21.10.jar` | 0.7.3 | 1,492 FPS | 1,522 FPS | 1.02x |
| 1.21.11 | `swiftframe-1.2.0+mc1.21.11.jar` | 0.8.15 | 1,447 FPS | 1,546 FPS | 1.07x |
| 26.1 | `swiftframe-1.2.0+mc26.1.jar` | 0.8.9 | 1,193 FPS | 1,586 FPS | 1.33x |
| 26.1.1 | `swiftframe-1.2.0+mc26.1.jar` | 0.8.9 | 1,188 FPS | 1,582 FPS | 1.33x |
| 26.1.2 | `swiftframe-1.2.0+mc26.1.jar` | 0.9.4 | 1,396 FPS | 1,516 FPS | 1.09x |

| Minecraft without FPS switches | Jar |
|---|---|
| 1.21, 1.21.1 | `swiftframe-1.2.0+mc1.21.1.jar` |
| 1.21.2, 1.21.3, 1.21.4 | `swiftframe-1.2.0+mc1.21.4.jar` |
| 1.21.5 | `swiftframe-1.2.0+mc1.21.5.jar` |
| 26.2 | `swiftframe-1.2.0+mc26.2.jar` |
| 26.3 | `swiftframe-1.2.0+mc26.3.jar` |
| 26.4, 26.4.1 | `swiftframe-1.2.0+mc26.4.jar` |

On these versions the FPS switches made the game no faster, and some of them up to 18% slower, so the jars leave them out.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.16 or newer for your Minecraft version.
2. Download the jar for your Minecraft version from [Releases](https://github.com/wxundup/swiftframe/releases). The table above says which jar fits.
3. Put it into the `mods` folder, next to Sodium. Fabric API is not needed.
4. In the video settings, turn V-Sync off and set the maximum frame rate to unlimited.

If the frame rate drops to 30 after a minute without input, set **Reduce FPS when** to **Minimized**. That limit is part of Minecraft, not of SwiftFrame.

## Settings

Open Mod Menu, pick SwiftFrame and press the settings button. Motion blur and extra frames are also in `config/swiftframe-motion.properties`.

With Sodium 0.8 or newer, the FPS switches are on the SwiftFrame page in Sodium's video settings. In every version they are in `config/swiftframe.properties`, which is read when the game starts.

## When it helps and when it does not

- The gain is largest when the graphics card is waiting for the processor. If your card is already fully busy, the gain is small.
- On a laptop with two graphics chips, first check that the game uses the fast one. Press F3 and look for its name on the right. If it says Intel or AMD Radeon Graphics, set your launcher's `javaw.exe` to high performance in the Windows graphics settings.
- `terrain_indirect` needs Sodium.
- SwiftFrame was tested on an NVIDIA desktop card only. AMD, Intel, Linux and macOS are untested, and there is no laptop measurement of 1.1.0 yet.

Limits of motion blur and extra frames:

- Extra frames need Windows and OpenGL, and only work in first person. Minecraft 26.4 starts with Vulkan, so change the graphics API in the video settings first. Motion blur works with both.
- While extra frames run, motion blur covers only turning the view. Mobs and the item in your hand are not blurred until your FPS reach your refresh rate again.
- On a fast turn at low FPS, extra frames stretch the edge of the picture, because the game has not drawn what is there yet.
- Plants that stand inside a moving mob's box blur along with the mob.
- Full screen, AMD and Intel cards, and a real 30 Hz monitor are untested.

SwiftFrame does not lower the resolution or the render distance, does not upscale and does not remove effects.

## Sources

Extra frames follow Kim et al., "Post-Render Warp with Late Input Sampling Improves Aiming Under High Latency Conditions" (NVIDIA, HPG 2020). Motion blur follows McGuire et al. 2012 and Guertin et al. 2013. The code is SwiftFrame's own.

## Measure it on your PC

The released jars contain no measuring code. Build a measuring jar with `./gradlew build -Pmeasuring`, use it instead of the released one, and add `-Dswiftframe.smoke=5` to the JVM arguments of your launcher. The next world you open is measured for a minute, then the game writes `swiftframe-smoke.txt` with the graphics card, FPS, rendering time and GPU time, and closes. On 26.1, `-Dswiftframe.bench=full` runs the longer benchmark in a world of its own. Do not use the PC while it runs.

## Build

You need JDK 25.

```
./gradlew build
```

The jars are in `versions/<version>/build/libs`. `shared` holds the code that every version uses, `parts` holds the hooks that only fit some versions, and `versions/<version>/gradle.properties` lists the parts for each jar. `tools/launch.py` starts a real copy of the game with the measuring jar.

## License

[MIT](LICENSE). SwiftFrame contains no code from Minecraft, Sodium or Nvidium. It is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft.
