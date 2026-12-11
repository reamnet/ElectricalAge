"""Shared packaged server and native-client setup for the V4 acceptance scenarios."""
import base64
import importlib.machinery
import json
import math
import os
import re
from pathlib import Path
import shutil
import subprocess
import sys
import time

script_dir = Path(__file__).resolve().parent
evidence = Path(os.environ.get("ELN_NATIVE_OUTPUT_ROOT", script_dir)).resolve()
original = Path(os.environ.get("ELN_NUCLEAR_FIXTURES", script_dir.parent / "ElectricalAge-nuclear")).resolve()
qualified = original / "build/nuclear-stage08"
run = evidence / (sys.argv[2] if len(sys.argv) > 2 else "native")
run.mkdir()
archive = Path(sys.argv[1]).resolve(strict=True)
port, rcon_port = 26262, 26263
password = "eln-sync-disposable"
os.environ.update(MCTEST_RCON_HOST="127.0.0.1", MCTEST_RCON_PORT=str(rcon_port), MCTEST_RCON_PASSWORD=password)
tool = importlib.machinery.SourceFileLoader("mctest", str(original / "tools/mctest/mctest")).load_module()
runtime = Path(os.environ.get("ELN_PACKAGE_RUNTIME", original / "build/nuclear-queue-b/package-runtime.json"))
args = json.loads(runtime.read_text())
cp_idx = args.index("-cp") + 1
libraries = [part for part in args[cp_idx].split(os.pathsep) if "/guideme/" not in part]
args[cp_idx] = os.pathsep.join(libraries)
patched_minecraft, = [Path(part).stem for part in libraries if Path(part).name.startswith("minecraft-patched-")]
neo_version = patched_minecraft.removeprefix("minecraft-patched-")
base = [a for a in args if a != "-Xmx2G" and not a.startswith("-XX:ActiveProcessorCount=")]
server = run / "server"
server.mkdir()
resume = os.environ.get("ELN_V4_RESUME_WORLD")
world = Path(resume) if resume else qualified / "live-server/world"
shutil.copytree(world, server / "world", ignore=shutil.ignore_patterns("session.lock"))
shutil.copyfile(qualified / "live-server/eula.txt", server / "eula.txt")
(server / "config").mkdir()
shutil.copyfile(qualified / "live-server/config/eln-synced.toml", server / "config/eln-synced.toml")
settings = {
    "server-ip": "127.0.0.1", "server-port": str(port), "rcon.port": str(rcon_port),
    "enable-rcon": "true", "rcon.password": password, "online-mode": "false",
    "level-name": "world", "view-distance": "4", "simulation-distance": "3",
    "difficulty": "peaceful", "enforce-secure-profile": "false", "spawn-protection": "0", "white-list": "false",
}
(server / "server.properties").write_text("".join(f"{key}={value}\n" for key,value in settings.items()))

def configure_fuel_duration(ticks):
    config = server / "config/eln-synced.toml"
    text = config.read_text()
    setting = f"reactorFuelDurationTicks = {ticks}"
    if re.search(r"(?m)^\s*reactorFuelDurationTicks\s*=", text):
        text = re.sub(r"(?m)^\s*reactorFuelDurationTicks\s*=.*$", setting, text)
    elif "[nuclear]" in text:
        text = text.replace("[nuclear]", "[nuclear]\n" + setting, 1)
    else:
        text += "\n[nuclear]\n" + setting + "\n"
    config.write_text(text)

def install(where):
    mods = where / "mods"
    mods.mkdir()
    shutil.copyfile(archive, mods / "eln.jar")

def launch(where, lines, heap, cpu=2, log_name="launch"):
    program = where / f"{log_name}.txt"
    program.write_text("\n".join(lines) + "\n")
    with (where / f"{log_name}.log").open("x") as log:
        return subprocess.Popen(base[:1] + [f"-Xmx{heap}", f"-XX:ActiveProcessorCount={cpu}"] + base[1:] +
                                ["@" + str(program)], cwd=where, stdout=log, stderr=subprocess.STDOUT,
                                env={**os.environ, "DISPLAY": ":0", "LP_NUM_THREADS": "2"})

def rcon(command):
    output = tool.rcon_exec(command,timeout=5)
    print(command, output, flush=True)
    return output

def stop_server(process, name):
    if process.poll() is None:
        try:
            rcon("stop")
        except (OSError, RuntimeError) as error:
            print(f"{name}: RCON closed during stop: {error}", flush=True)
    try:
        status = process.wait(timeout=45)
    except subprocess.TimeoutExpired:
        process.terminate()
        status = process.wait(timeout=15)
    if status:
        raise RuntimeError(f"{name} exited with {status}")

def wait_for(process, command, wanted, limit):
    until = time.monotonic() + limit
    while time.monotonic() <= until:
        if process is not None and process.poll() is not None:
            raise RuntimeError(f"Process exited with {process.returncode}, wanted {wanted}")
        try:
            value=tool.rcon_exec(command, timeout=2)
        except (OSError, RuntimeError):
            value=""
        if wanted in value:
            return
        time.sleep(1)
    raise RuntimeError(f"Timed out waiting for {wanted}")

def powershell(path, values=None):
    encoded = base64.b64encode(path.read_text().encode("utf-16le")).decode()
    env = os.environ.copy()
    if values:
        env.update(values)
        env["WSLENV"] = ":".join(filter(None, [env.get("WSLENV", ""), *values.keys()]))
    return subprocess.check_output(["powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded],
                                   env=env, text=True, timeout=30)

def minecraft_windows():
    windows = powershell(original / "build/nuclear-stage05i/enum.ps1")
    return {line.split()[0] for line in windows.splitlines() if "Minecraft NeoForge" in line and "Multiplayer" in line}

def keys(window, actions):
    if os.environ.get("ELN_NATIVE_X11_CLICKS") == "1" and any(action.startswith("CLICK:") for action in actions):
        pending = []
        focused = False
        for action in actions:
            if not action.startswith("CLICK:"):
                pending.append(action)
                continue
            if pending or not focused:
                windows_keys(window, pending)
                pending.clear()
                focused = True
            active = subprocess.check_output(["xdotool", "getactivewindow"], text=True).strip()
            x, y, click = action[6:].split(",")
            subprocess.run(["xdotool", "mousemove", "--window", active, x, y], check=True)
            time.sleep(.15)
            shifted = click == "shiftleft"
            if shifted:
                subprocess.run(["xdotool", "keydown", "Shift_L"], check=True)
                time.sleep(.15)
            try:
                subprocess.run(["xdotool", "click", "3" if click == "right" else "1"], check=True)
            finally:
                if shifted:
                    subprocess.run(["xdotool", "keyup", "Shift_L"], check=True)
            time.sleep(.2)
        if pending:
            windows_keys(window, pending)
        return
    windows_keys(window, actions)


def windows_keys(window, actions):
    powershell(qualified / "window-input.ps1", {
        "ELN_NUCLEAR_PLAYER": window, "ELN_NUCLEAR_CLICK": "",
        "ELN_NUCLEAR_SEQUENCE": json.dumps(actions),
    })

def capture(name, window, label, actions=()):
    screenshots = run / name / "screenshots"
    existing = set(screenshots.glob("*.png"))
    keys(window, [*actions, "{F2}"])
    for _ in range(20):
        new = sorted(set(screenshots.glob("*.png")) - existing)
        if new:
            shutil.copyfile(new[-1], run / f"{name}-{label}.png")
            return
        time.sleep(0.5)
    raise RuntimeError(f"No native screenshot for {name}: {label}")

children = []


def start_client(name, instance_name=None):
    instance = run / (instance_name or name)
    instance.mkdir()
    install(instance)
    for jar in ("jei-26.3-neoforge-31.12.0.65.jar", "mezz_config-26.3-neoforge-0.6.8-standalone.jar"):
        shutil.copyfile(qualified / jar, instance / "mods" / jar)
    options = (qualified / f"live-{name}/options.txt").read_text().splitlines()
    limited = {"renderDistance": "4", "maxFps": "24", "fullscreen": "false", "pauseOnLostFocus": "false"}
    for i, line in enumerate(options):
        key = line.partition(":")[0]
        if key in limited:
            options[i] = f"{key}:{limited[key]}"
    (instance / "options.txt").write_text("\n".join(options) + "\n")
    asset_cache = Path(os.environ["GRADLE_USER_HOME"]) / "caches/neoformruntime/assets"
    child = launch(instance, ["net.neoforged.fml.startup.Client", "--version", neo_version,
                              "--assetIndex", "34", "--assetsDir", str(asset_cache),
                              "--quickPlayMultiplayer", f"127.0.0.1:{port}", "--username", name,
                              "--width", "864", "--height", "486"], "2G")
    children.append(child)
    wait_for(child, "list", name, 180)
    return child

def packed(pos):
    return " ".join(map(str, pos))


def hit(pos, dx=0, dy=0, dz=0):
    return (pos[0] + .5 + .5 * dx, pos[1] + .5 + .5 * dy, pos[2] + .5 + .5 * dz)


def position(name, feet, target):
    x, y, z = feet
    dx, dy, dz = target[0] - x, target[1] - (y + 1.62), target[2] - z
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = math.degrees(math.atan2(-dy, math.hypot(dx, dz)))
    rcon(f"tp {name} {x:.4f} {y:.4f} {z:.4f} {yaw:.4f} {pitch:.4f}")


def use(name, window, feet, target, actions):
    position(name, feet, target)
    keys(window, actions)


def stock(name, slot, item):
    rcon(f"item replace entity {name} hotbar.{slot-1} with {item}")


def check_block(pos, expected):
    command = f"execute if block {packed(pos)} {expected}"
    wait_for(None, command, "Test passed", 8)
    assert "Test passed" in rcon(command), command




builder = "Stage08A"
observer = "Stage08C"
