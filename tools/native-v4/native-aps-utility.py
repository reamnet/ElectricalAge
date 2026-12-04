#!/usr/bin/env python3
"""Start the packaged two-client APS utility acceptance session for an Ubuntu operator."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

plant_save = Path(os.environ.get("ELN_NATIVE_OUTPUT_ROOT", Path(__file__).resolve().parent)) / "native-advanced/server/world"
if plant_save.is_dir():
    os.environ["ELN_V4_RESUME_WORLD"] = str(plant_save)

from native_session import archive, builder, children, install, launch, observer, rcon, run, server, start_client, stop_server, wait_for


def stop_clients():
    for client in children:
        if client.poll() is None:
            client.terminate()
    for client in children:
        try:
            client.wait(timeout=15)
        except subprocess.TimeoutExpired:
            client.kill()
            client.wait(timeout=5)


def dedicated(log):
    child = launch(server, ["net.neoforged.fml.startup.Server", "--nogui"], "2G", 3, log_name=log)
    try:
        wait_for(child, "list", "players online", 120)
        return child
    except BaseException:
        if child.poll() is None:
            child.terminate()
            child.wait(timeout=20)
        raise


def connect_players():
    start_client(builder)
    start_client(observer)
    players = rcon("list")
    assert builder in players and observer in players, players


def stage(term_in, terminal, text):
    terminal.write(text + "\nPress Enter to continue or Ctrl-C to cancel.\n")
    terminal.flush()
    if term_in.readline() == "":
        raise RuntimeError("The APS native run requires either an operator terminal or same-archive acceptance evidence")


def hazards(settings, enabled):
    config = re.sub(r"(?ms)^\[electricalHazards\]\s*\n.*?(?=^\[|\Z)", "", settings.read_text())
    flag = str(enabled).lower()
    settings.write_text(config + "\n[electricalHazards]\n" +
                        "".join(f"{key} = {flag}\n" for key in ("contactArcEffects", "contactArcDamage", "batteryVentEffects")))


def main():
    evidence = run / "acceptance.json"
    with archive.open("rb") as stream:
        candidate = hashlib.file_digest(stream, "sha256").hexdigest()
    with open("/dev/tty", "r") as term_in, open("/dev/tty", "w", buffering=1) as terminal:
        terminal.write(f"APS native acceptance, SHA-256 {candidate}\nRecord evidence in {run}.\n")
        terminal.flush()
        install(server)
        settings = server / "config/eln-synced.toml"
        hazards(settings, True)
        child = dedicated("aps-initial")
        try:
            connect_players()
            stage(term_in, terminal, "Two packaged clients are ready. Follow docs/aps/TEST_PLAN.md for the survival utility build and hazard checks. "
                  "Save the initial readings, participant observations, and F2 captures before requesting the restart.")
            rcon("save-all flush")
        finally:
            stop_clients()
            stop_server(child, "APS initial server")
        hazards(settings, False)
        child = dedicated("aps-restarted")
        try:
            start_client(builder, "restart-builder")
            start_client(observer, "restart-observer")
            stage(term_in, terminal, f"Both clients rejoined with electrical effects disabled. Recheck the saved installation and repeat the contact check. Write {evidence} before continuing.")
        finally:
            stop_clients()
            stop_server(child, "APS restarted server")
    summary = json.loads(evidence.read_text())
    assert summary["sha256"] == candidate
    assert set(summary["players"]) == {builder, observer}



if __name__ == "__main__":
    main()
