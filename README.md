# Framelift

Framelift is a client-side Fabric mod that raises the frame rate of Minecraft Java Edition without changing the picture. In a real 36-mod PvP pack for Minecraft 26.1 with Sodium, standing still in a field went from 1,256 to 1,829 FPS on the test PC.

It works next to [Sodium](https://modrinth.com/mod/sodium) and does not replace it. It only changes how draw calls reach the graphics card. It does not touch the window, the mouse, the keyboard, game logic or networking.

**Framelift is vibe coded.** An AI model (Claude) wrote all of the code, the tests, the icon and this page. It was measured and checked as described below, on one PC. Read the source if that matters to you, and keep a backup of your settings as with any new mod.

| Without Framelift | With Framelift |
|---|---|
| ![A field at noon, the FPS counter shows 1,319 FPS](docs/before.png) | ![The same field with the same picture, the FPS counter shows 1,853 FPS](docs/after.png) |

Both pictures come from the same run of that pack at 1920x1080, a few seconds apart, so the clouds have moved a little. The counter is the one from Sodium Extra.

## Changed in 1.1.0

Version 1.0.0 showed frames through a second window on top of the game (`flip_present`). Together with StableFPS, which reads the mouse on its own thread, that broke mouse movement. The whole feature is gone, and so is every other hook outside rendering. **If you have 1.0.0, replace it.**

Averages are lower than in 1.0.0 because of that, but the slowest frames are now faster than without the mod, where 1.0.0 made them slightly slower.

## Measured gains

Minecraft 26.1 with Sodium 0.8.9, Sodium Extra, ImmediatelyFast, Lithium, Entity Culling, StableFPS, Fabric API and about 30 other mods, 1920x1080, render distance 10, V-Sync off, Ryzen 7 9800X3D, RTX 5070 Ti, Windows 11.

| Scene | Off | On | 1% low | 0.1% low |
|---|---|---|---|---|
| Standing in a field at night | 1,256 FPS | 1,829 FPS | 675 to 908 | 397 to 426 |
| Moving along a fixed path | 1,218 FPS | 1,706 FPS | 635 to 890 | 344 to 444 |
| 64 mobs and 24 dropped items in view | 914 FPS | 1,617 FPS | 463 to 786 | 202 to 425 |

In all three scenes, 0 of 2,073,600 pixels differ between Framelift on and off.

### What each switch adds

Each row is one switch turned off while the others stay on, in the same pack.

| Switch | What it does | Field | Mobs and items |
|---|---|---|---|
| `terrain_indirect` | Keeps Sodium's terrain draw lists on the GPU and draws them with indirect calls | 0.235 ± 0.008 ms | 0.409 ± 0.011 ms |
| `shared_fences` | Uses one GPU fence per frame instead of one per buffer | 0.053 ± 0.002 ms | 0.088 ± 0.015 ms |
| `stream_vertices` | Writes entity, item and effect vertices into a mapped ring buffer | 0.013 ± 0.019 ms (noise) | 0.242 ± 0.006 ms |
| `skip_empty_blocks` | Skips preparing the moving-block renderer when no block moves | no FPS change here, but 0.05 ms less processor time and 264 to 102 KB less garbage per frame | no FPS change here, 573 to 248 KB less garbage per frame |

### Remove Nvidium

With Nvidium 0.4.3-beta13 in the same pack, the field reaches 1,526 FPS with Framelift. Without Nvidium it reaches 1,829. Nvidium asks the driver every frame whether its uploads are done, which took about 17% of the render thread, and it replaces the terrain drawing that `terrain_indirect` speeds up.

## Supported versions

Each version was started with a short automatic check: off and on in turn at 1920x1080, render distance 10, only Sodium installed.

| Minecraft | Jar | Sodium | Off | On | Gain |
|---|---|---|---|---|---|
| 1.21.6 | `framelift-1.1.0+mc1.21.8.jar` | 0.7.3 | 1,421 FPS | 1,491 FPS | 1.05x |
| 1.21.7 | `framelift-1.1.0+mc1.21.8.jar` | 0.7.3 | 1,455 FPS | 1,516 FPS | 1.04x |
| 1.21.8 | `framelift-1.1.0+mc1.21.8.jar` | 0.7.3 | 1,464 FPS | 1,512 FPS | 1.03x |
| 1.21.9 | `framelift-1.1.0+mc1.21.10.jar` | 0.7.3 | 1,488 FPS | 1,551 FPS | 1.04x |
| 1.21.10 | `framelift-1.1.0+mc1.21.10.jar` | 0.7.3 | 1,492 FPS | 1,522 FPS | 1.02x |
| 1.21.11 | `framelift-1.1.0+mc1.21.11.jar` | 0.8.15 | 1,447 FPS | 1,546 FPS | 1.07x |
| 26.1 | `framelift-1.1.0+mc26.1.jar` | 0.8.9 | 1,193 FPS | 1,586 FPS | 1.33x |
| 26.1.1 | `framelift-1.1.0+mc26.1.jar` | 0.8.9 | 1,188 FPS | 1,582 FPS | 1.33x |
| 26.1.2 | `framelift-1.1.0+mc26.1.jar` | 0.9.4 | 1,396 FPS | 1,516 FPS | 1.09x |

There is no jar for 1.21 to 1.21.5 or for 26.2 and newer. Without the removed feature, Framelift made those versions no faster, and some of them up to 18% slower. On 26.2 and newer, use Sodium with the game's own Vulkan renderer, which reached 1,777 to 1,921 FPS in earlier tests on the same PC.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.16 or newer for your Minecraft version.
2. Download the jar for your Minecraft version from [Releases](https://github.com/wxundup/framelift/releases). The table above says which jar fits.
3. Put it into the `mods` folder, next to Sodium. Fabric API is not needed.
4. In the video settings, turn V-Sync off and set the maximum frame rate to unlimited.

If the frame rate drops to 30 after a minute without input, set **Reduce FPS when** to **Minimized**. That limit is part of Minecraft, not of Framelift.

## Settings

With Sodium 0.8 or newer, the switches are on the Framelift page in Sodium's video settings. In every version they are in `config/framelift.properties`, which is read when the game starts.

## When it helps and when it does not

- The gain is largest when the graphics card is waiting for the processor. If your card is already fully busy, the gain is small.
- On a laptop with two graphics chips, first check that the game uses the fast one. Press F3 and look for its name on the right. If it says Intel or AMD Radeon Graphics, set your launcher's `javaw.exe` to high performance in the Windows graphics settings.
- `terrain_indirect` needs Sodium.
- Framelift was tested on an NVIDIA desktop card only. AMD, Intel, Linux and macOS are untested, and there is no laptop measurement of 1.1.0 yet.

Framelift does not lower the resolution or the render distance, does not upscale, does not generate or repeat frames, and does not remove effects. It does not touch game logic, input, the window or networking.

## Measure it on your PC

The released jars contain no measuring code. Build a measuring jar with `./gradlew build -Pmeasuring`, use it instead of the released one, and add `-Dframelift.smoke=5` to the JVM arguments of your launcher. The next world you open is measured for a minute, then the game writes `framelift-smoke.txt` with the graphics card, FPS, rendering time and GPU time, and closes. On 26.1, `-Dframelift.bench=full` runs the longer benchmark in a world of its own. Do not use the PC while it runs.

## Build

You need JDK 25.

```
./gradlew build
```

The jars are in `versions/<version>/build/libs`. `shared` holds the code that every version uses, `parts` holds the hooks that only fit some versions, and `versions/<version>/gradle.properties` lists the parts for each jar. `tools/launch.py` starts a real copy of the game with the measuring jar.

## License

[MIT](LICENSE). Framelift contains no code from Minecraft, Sodium or Nvidium. It is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft.
