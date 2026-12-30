# Framelift

Framelift is a client-side Fabric mod that raises the frame rate of Minecraft Java Edition on Windows without changing the picture. On the test PC, standing still in a field at 2560x1440 with Sodium went from 1,079 to 2,232 FPS.

It works next to [Sodium](https://modrinth.com/mod/sodium) and does not replace it. Sodium makes drawing the world cheap. Framelift removes the waiting that is left after that, mostly in the step where a finished frame is handed to Windows.

**Framelift is vibe coded.** An AI model (Claude) wrote all of the code, the tests, the icon and this page. It was measured and checked as described below, on one PC. Read the source if that matters to you, and keep a backup of your settings as with any new mod.

| Without Framelift | With Framelift |
|---|---|
| ![A field at noon, the FPS counter shows 943 FPS](docs/before.png) | ![The same field with the same picture, the FPS counter shows 2,027 FPS](docs/after.png) |

Both pictures come from the same run of Minecraft 26.1.1 with Sodium 0.8.9 at 1920x1080, a few seconds apart, so the clouds have moved a little. The counter is the one from Sodium Extra.

## Measured gains

Minecraft 26.1.1, Sodium 0.8.9, 2560x1440, render distance 10, V-Sync off, Ryzen 7 9800X3D, RTX 5070 Ti, Windows 11.

| Scene | Sodium alone | With Framelift | 1% low | 0.1% low |
|---|---|---|---|---|
| Standing in a field at night | 1,079 FPS | 2,232 FPS | 561 to 486 | 368 to 330 |
| Moving along a fixed path | 1,006 FPS | 2,067 FPS | 482 to 466 | 358 to 334 |
| 64 mobs and 24 dropped items in view | 769 FPS | 1,676 FPS | 442 to 420 | 286 to 305 |

The average roughly doubles. The slowest 1% of frames do not get faster, and in the still scene they take about 0.3 ms longer.

In all three scenes, 0 of 3,686,400 pixels differ between Framelift on and off.

### What each switch adds

Each row is one switch turned off while the others stay on.

| Switch | What it does | Field | Mobs and items |
|---|---|---|---|
| `flip_present` | Shows frames through a DXGI flip swapchain on a second thread instead of `SwapBuffers` | 0.275 ms per frame, 1,383 to 2,232 FPS | not measured separately |
| `terrain_indirect` | Keeps Sodium's terrain draw lists on the GPU and draws them with indirect calls | 0.099 ± 0.010 ms | 0.282 ± 0.015 ms |
| `shared_fences` | Uses one GPU fence per frame instead of one per buffer | 0.060 ± 0.005 ms | 0.070 ± 0.012 ms |
| `stream_vertices` | Writes entity, item and effect vertices into a mapped ring buffer | no entities in view | 0.046 ± 0.020 ms |

Three more ideas gave no measurable gain and were removed: reusing interface vertices, streaming rain, and skipping the setup for moving blocks.

## Supported versions

Every version below was started and played in with a short automatic check: Framelift off and on in turn at 1920x1080, render distance 10, with the Sodium version that fits.

| Minecraft | Jar | Off | On | Gain |
|---|---|---|---|---|
| 1.21 | `framelift-1.0.0+mc1.21.1.jar` | 1,098 FPS | 1,635 FPS | 1.49x |
| 1.21.1 | `framelift-1.0.0+mc1.21.1.jar` | 1,111 FPS | 1,925 FPS | 1.73x |
| 1.21.2 | `framelift-1.0.0+mc1.21.4.jar` | 1,135 FPS | 1,857 FPS | 1.64x |
| 1.21.3 | `framelift-1.0.0+mc1.21.4.jar` | 1,135 FPS | 1,870 FPS | 1.65x |
| 1.21.4 | `framelift-1.0.0+mc1.21.4.jar` | 1,136 FPS | 1,900 FPS | 1.67x |
| 1.21.5 | `framelift-1.0.0+mc1.21.5.jar` | 1,044 FPS | 1,665 FPS | 1.59x |
| 1.21.6 | `framelift-1.0.0+mc1.21.8.jar` | 1,086 FPS | 1,905 FPS | 1.75x |
| 1.21.7 | `framelift-1.0.0+mc1.21.8.jar` | 1,089 FPS | 1,907 FPS | 1.75x |
| 1.21.8 | `framelift-1.0.0+mc1.21.8.jar` | 1,071 FPS | 1,973 FPS | 1.84x |
| 1.21.9 | `framelift-1.0.0+mc1.21.10.jar` | 1,083 FPS | 1,980 FPS | 1.83x |
| 1.21.10 | `framelift-1.0.0+mc1.21.10.jar` | 1,073 FPS | 1,960 FPS | 1.83x |
| 1.21.11 | `framelift-1.0.0+mc1.21.11.jar` | 1,065 FPS | 1,904 FPS | 1.79x |
| 26.1 | `framelift-1.0.0+mc26.1.jar` | 932 FPS | 2,030 FPS | 2.18x |
| 26.1.1 | `framelift-1.0.0+mc26.1.jar` | 940 FPS | 2,030 FPS | 2.16x |
| 26.1.2 | `framelift-1.0.0+mc26.1.jar` | 1,070 FPS | 1,917 FPS | 1.79x |
| 26.2 | `framelift-1.0.0+mc26.2.jar` | 1,097 FPS | 1,763 FPS | 1.61x |
| 26.3 | `framelift-1.0.0+mc26.3.jar` | 1,099 FPS | 1,668 FPS | 1.52x |
| 26.4 | `framelift-1.0.0+mc26.4.jar` | 1,060 FPS | 1,581 FPS | 1.49x |
| 26.4.1 | `framelift-1.0.0+mc26.4.jar` | 1,077 FPS | 1,566 FPS | 1.45x |

The rows for 26.2 and newer were measured with the graphics API set to OpenGL. Without Sodium, 26.1.1 went from 933 to 1,371 FPS. With Sodium, Sodium Extra 0.8.7 and Nvidium 0.4.3-beta13 together, it went from 995 to 1,827 FPS.

**On Minecraft 26.3 and newer, use Vulkan instead.** The game has its own Vulkan renderer since 26.2, and Framelift only works on OpenGL. With Sodium alone, Vulkan reached 1,777 FPS on 26.2, 1,921 on 26.3 and 1,906 on 26.4.1. That is as fast as OpenGL with Framelift on 26.2, and faster on 26.3 and newer. Minecraft 26.4 picks Vulkan by itself, and Framelift then does nothing.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.16 or newer for your Minecraft version.
2. Download the jar for your Minecraft version from [Releases](https://github.com/wxundup/framelift/releases). The table above says which jar fits.
3. Put it into the `mods` folder, next to Sodium. Fabric API is not needed.
4. In the video settings, turn V-Sync off and set the maximum frame rate to unlimited.

On 1.21.2 and newer, if the frame rate drops to 30 after a minute without input, set **Reduce FPS when** to **Minimized**. That limit is part of Minecraft, not of Framelift.

## Settings

With Sodium 0.8 or newer, the switches are on the Framelift page in Sodium's video settings. In every version they are in `config/framelift.properties`, which is read when the game starts.

## When it helps and when it does not

- The gain is largest when the graphics card is waiting for the processor. If your card is already fully busy, the gain is small.
- `flip_present` needs 64-bit Windows and a graphics driver that can share textures between OpenGL and Direct3D 11. Without that, the game shows frames the normal way. The log says which one is used.
- `terrain_indirect` needs Sodium.
- Framelift was tested on an NVIDIA card only. AMD, Intel, Linux and macOS are untested.
- No laptop has been measured yet.

Framelift does not lower the resolution or the render distance, does not upscale, does not generate or repeat frames, and does not remove effects. It does not touch game logic, input or networking.

## Measure it on your PC

The jar for Minecraft 26.1 contains the benchmark behind the first two tables. Add this to the JVM arguments of your launcher and start the game:

```
-Dframelift.bench=full
```

The game makes its own world, runs for about five minutes and closes. The report and the comparison pictures are in the `framelift-bench` folder inside the game folder. Do not use the PC while it runs, and remove the argument afterwards.

In every other version, `-Dframelift.smoke=5` runs the short check in the next world you open. It writes `framelift-smoke.txt` and closes the game.

## Build

You need JDK 25.

```
./gradlew build
```

The jars are in `versions/<version>/build/libs`. `shared` holds the code that every version uses, `parts` holds the hooks that only fit some versions, and `versions/<version>/gradle.properties` lists the parts for each jar. `tools/launch.py` starts a real copy of the game with the built jar.

## License

[MIT](LICENSE). Framelift contains no code from Minecraft, Sodium or Nvidium. It is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft.
