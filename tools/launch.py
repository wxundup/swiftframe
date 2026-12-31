"""Starts a real Minecraft release with Fabric, the measuring build of SwiftFrame and other mods, and measures it.
Build that jar first with: gradlew build -Pmeasuring

    python tools/launch.py 1.21.11 --mods sodium.jar           short check: off and on in turn, then a pixel comparison
    python tools/launch.py 26.1.1 --mods sodium.jar --bench full     the full benchmark (Minecraft 26.1 only)

Game files are downloaded from Mojang and Fabric into run/games. The short check needs a world in run/world, which the
server of each version upgrades once.
"""
import argparse, concurrent.futures, ctypes, json, os, pathlib, shutil, subprocess, time, urllib.request, zipfile
from ctypes import wintypes

ROOT = pathlib.Path(__file__).resolve().parent.parent
GAMES = ROOT / "run" / "games"
ASSETS = pathlib.Path.home() / ".gradle/caches/fabric-loom/assets"
ZULU = pathlib.Path("C:/Program Files/Zulu")
JARS = {"1.21": "1.21.1", "1.21.1": "1.21.1", "1.21.2": "1.21.4", "1.21.3": "1.21.4", "1.21.4": "1.21.4", "1.21.5": "1.21.5",
        "1.21.6": "1.21.8", "1.21.7": "1.21.8", "1.21.8": "1.21.8", "1.21.9": "1.21.10", "1.21.10": "1.21.10", "1.21.11": "1.21.11",
        "26.1": "26.1", "26.1.1": "26.1", "26.1.2": "26.1", "26.2": "26.2", "26.3": "26.3", "26.4": "26.4", "26.4.1": "26.4"}


def get(url):
    with urllib.request.urlopen(url, timeout=60) as r:
        return r.read()


def fetch(url, path):
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        # Several versions can be prepared at once, so every process writes to a file of its own.
        tmp = path.with_name(f"{path.name}.{os.getpid()}.part")
        tmp.write_bytes(get(url))
        try:
            tmp.replace(path)
        except PermissionError:
            if not path.exists():
                raise
            tmp.unlink()
    return path


def maven(base, name):
    group, artifact, version, *rest = name.split(":")
    file = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}{'-' + rest[0] if rest else ''}.jar"
    return base.rstrip("/") + "/" + file, GAMES / "libraries" / file


def install(version, loader):
    manifest = json.loads(get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
    info = json.loads(fetch(next(v["url"] for v in manifest["versions"] if v["id"] == version), GAMES / f"{version}.json").read_text("utf8"))
    fabric = json.loads(fetch(f"https://meta.fabricmc.net/v2/versions/loader/{version}/{loader}/profile/json", GAMES / f"{version}-fabric-{loader}.json").read_text("utf8"))
    jobs = [(info["downloads"]["client"]["url"], GAMES / f"{version}.jar")]
    seen, paths = set(), []
    for lib in fabric["libraries"]:
        url, path = maven(lib["url"], lib["name"])
        seen.add(tuple(lib["name"].split(":")[:2]))
        jobs.append((url, path)); paths.append(path)
    for lib in info["libraries"]:
        rules = lib.get("rules", [])
        allowed = not rules or any(r["action"] == "allow" and r.get("os", {}).get("name", "windows") == "windows" for r in rules)
        parts = lib["name"].split(":")
        if not allowed or tuple(parts[:2]) in seen or (len(parts) > 3 and ("arm64" in parts[3] or "x86" in parts[3].split("-"))):
            continue
        a = lib["downloads"]["artifact"]
        path = GAMES / "libraries" / a["path"]
        jobs.append((a["url"], path)); paths.append(path)
    index = info["assetIndex"]
    objects = json.loads(fetch(index["url"], ASSETS / "indexes" / f"{index['id']}-swiftframe.json").read_text("utf8"))["objects"]
    # Sounds are not needed to check a picture.
    jobs += [(f"https://resources.download.minecraft.net/{o['hash'][:2]}/{o['hash']}", ASSETS / "objects" / o["hash"][:2] / o["hash"])
             for n, o in objects.items() if not n.endswith(".ogg")]
    todo = [j for j in dict(jobs and [(p, u) for u, p in jobs]).items() if not j[0].exists()]
    with concurrent.futures.ThreadPoolExecutor(24) as pool:
        list(pool.map(lambda j: fetch(j[1], j[0]), todo))
    return info, fabric["mainClass"], paths, f"{index['id']}-swiftframe"


def world(version, info):
    """The client asks before it opens an older world, so the server of the same version upgrades a copy first."""
    done = GAMES / "worlds" / version
    if not done.exists():
        jar = fetch(info["downloads"]["server"]["url"], GAMES / f"{version}-server.jar")
        home = GAMES / "servers" / version
        shutil.rmtree(home, ignore_errors=True); home.mkdir(parents=True)
        shutil.copytree(ROOT / "run" / "world", home / "world")
        (home / "eula.txt").write_text("eula=true")
        port = 20000 + os.getpid() % 20000
        (home / "server.properties").write_text(f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nview-distance=10\n")
        java = ZULU / f"zulu-{info['javaVersion']['majorVersion']}" / "bin/java.exe"
        server = subprocess.Popen([str(java), "-Xmx2G", "-jar", str(jar), "nogui"], cwd=home, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        seen = []
        for line in server.stdout:
            seen.append(line)
            if b"Done (" in line:
                server.stdin.write(b"stop\n")
                server.stdin.flush()
        if server.wait() or not any(b"Done (" in x for x in seen):
            raise SystemExit(b"".join(seen[-30:]).decode("utf8", "replace"))
        (home / "world" / "session.lock").unlink(missing_ok=True)
        done.parent.mkdir(exist_ok=True)
        shutil.copytree(home / "world", done)
    return done


def place(pid, x, y):
    """Moves the game's window without giving it the focus, so that the desktop stays usable."""
    user32, moved = ctypes.windll.user32, []

    @ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HWND, wintypes.LPARAM)
    def each(window, _):
        owner = wintypes.DWORD()
        user32.GetWindowThreadProcessId(window, ctypes.byref(owner))
        if owner.value == pid and user32.IsWindowVisible(window) and user32.GetWindowTextLengthW(window):
            user32.SetWindowPos(window, wintypes.HWND(-1), x, y, 0, 0, 0x0001 | 0x0010)
            moved.append(window)
        return True

    user32.EnumWindows(each, 0)
    return bool(moved)


def main():
    a = argparse.ArgumentParser()
    a.add_argument("version"); a.add_argument("--mods", nargs="*", default=[]); a.add_argument("--smoke", type=float, default=3)
    a.add_argument("--prop", action="append", default=[]); a.add_argument("--size", default="1920x1080"); a.add_argument("--loader", default="0.20.1")
    a.add_argument("--option", action="append", default=[]); a.add_argument("--limit", type=int); a.add_argument("--prepare", action="store_true"); a.add_argument("--pos", default="-1920,91"); a.add_argument("--bench"); a.add_argument("--without", action="store_true")
    a.add_argument("--pack", type=pathlib.Path, help="unpacked modpack with mods and config folders"); a.add_argument("--jvm", action="append", default=[])
    o = a.parse_args()
    o.limit = o.limit or (600 if o.bench else 70)
    info, main_class, paths, index = install(o.version, o.loader)
    save_from = world(o.version, info)
    if o.prepare:
        return
    game = GAMES / "dir" / o.version
    mods = game / "mods"
    shutil.rmtree(mods, ignore_errors=True); mods.mkdir(parents=True)
    if not o.without:
        built = sorted((ROOT / "versions" / JARS[o.version] / "build/libs").glob("swiftframe-measuring-*.jar"))
        shutil.copy(next(j for j in built if "sources" not in j.name), mods)
    for m in o.mods:
        shutil.copy(m, mods)
    shutil.rmtree(game / "config", ignore_errors=True)
    if o.pack:
        for folder in ("mods", "config", "resourcepacks"):
            if (o.pack / folder).is_dir():
                shutil.copytree(o.pack / folder, game / folder, dirs_exist_ok=True)
    save = game / "saves" / "swiftframe"
    shutil.rmtree(save, ignore_errors=True); shutil.copytree(save_from, save)
    with zipfile.ZipFile(GAMES / f"{o.version}.jar") as z:
        data = json.loads(z.read("version.json"))["world_version"]
    opts = {"version": str(data), "onboardAccessibility": "false", "pauseOnLostFocus": "false", "enableVsync": "false", "maxFps": "260", "renderDistance": "10", "graphicsPreset": '"custom"', "simulationDistance": "12",
            "tutorialStep": "none", "skipMultiplayerWarning": "true", "guiScale": "3", "joinedFirstServer": "true", "inactivityFpsLimit": '"minimized"', "soundCategory_master": "0.0"}
    opts.update(x.split("=", 1) for x in o.option)
    (game / "options.txt").write_text("".join(f"{k}:{v}\n" for k, v in opts.items()))
    report = game / "swiftframe-smoke.txt"
    if o.bench:
        o.smoke = 0
        o.prop.append(f"swiftframe.bench={o.bench}")
        if o.pos:
            o.prop.append(f"swiftframe.pos={o.pos}")
        o.pos = ""
        shutil.rmtree(game / "swiftframe-bench", ignore_errors=True)
    report.unlink(missing_ok=True)
    java = info["javaVersion"]["majorVersion"]
    w, h = o.size.split("x")
    props = [f"-D{p}" for p in o.prop] + ([f"-Dswiftframe.smoke={o.smoke}"] if o.smoke else [])
    natives = [f"-Djava.library.path={game / 'natives'}", f"-Dorg.lwjgl.system.SharedLibraryExtractPath={game / 'natives'}"]
    command = [str(ZULU / f"zulu-{java}" / "bin/java.exe"), "-Xmx4G", *o.jvm, *(["--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow"] if java > 21 else []),
               *natives, *props, f"-Dfabric.gameJarPath={GAMES / (o.version + '.jar')}", "-cp", ";".join(map(str, [*paths, GAMES / f"{o.version}.jar"])), main_class,
               "--username", "Bench", "--uuid", "0" * 32, "--accessToken", "0", "--version", o.version, "--gameDir", str(game), "--assetsDir", str(ASSETS), "--assetIndex", index,
               "--width", w, "--height", h, *([] if o.bench else ["--quickPlaySingleplayer", "swiftframe"])]
    log = game / "console.log"
    with open(log, "wb") as out:
        process = subprocess.Popen(command, cwd=game, stdout=out, stderr=subprocess.STDOUT)
        until, placed = time.time() + o.limit, 0
        while process.poll() is None and time.time() < until:
            # The game centres its window again while it starts.
            if o.pos and placed < 12 and place(process.pid, *map(int, o.pos.split(","))):
                placed += 1
            time.sleep(0.25)
        code = process.poll()
        if code is None:
            process.kill()
            code = "timeout"
    if o.bench:
        report = next(iter(sorted((game / "swiftframe-bench").glob("*.txt"))), report)
    text = log.read_text("utf8", "replace").splitlines()
    print(f"=== {o.version} exit {code if code == 'timeout' else hex(code)}{' without SwiftFrame' if o.without else ''}")
    print(report.read_text("utf8") if report.exists() else "no report\n" + "\n".join(text[-8:]))
    for line in text:
        if any(w in line for w in ("Using graphics backend", "Fast frame", "Presenting ", "Mixin apply", "InjectionError", "swiftframe.")) and "\tat " not in line:
            print("  log:", line[:260])


main()
