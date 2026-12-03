#!/usr/bin/env python3
"""Inspect a production candidate's provenance, retained content and new controls assets."""
from pathlib import Path
import json
import re
import sys
from zipfile import ZipFile

from importlib.util import spec_from_file_location, module_from_spec

spec = spec_from_file_location("gameplay_verifier", Path(__file__).with_name("verify-gameplay-v4-archive.py"))
verifier = module_from_spec(spec)
spec.loader.exec_module(verifier)

BASELINE = "14d4a27bb90ad94f8625d6ca9baef963a599c071"
BASELINE_HASH = "d651763bafd78c126a86707f7392b50898aecab6b1238378ca73394bd1d3b0cf"
STATIONS = ("advanced_board", "rod_panel", "alarm_panel", "power_meter", "emergency_station", "monitor")


def verify(archive, baseline):
    assert verifier.sha256(baseline) == BASELINE_HASH, baseline
    revision = verifier.git("rev-parse", "HEAD")
    expected = json.loads(verifier.git("show", f"{BASELINE}:src/main/resources/eln-ids.json"))
    with ZipFile(archive) as candidate, ZipFile(baseline) as prior:
        names = candidate.namelist()
        assert len(names) == len(set(names))
        assert candidate.testzip() is None
        assert b"commit=" + revision[:12].encode() + b"\n" in candidate.read("eln-build.properties")
        assert json.loads(candidate.read("eln-ids.json")) == expected
        assert candidate.read("META-INF/neoforge.mods.toml")
        assert not [name for name in names if name.startswith(("world/", "logs/", "run/")) or name.endswith("server.properties")]
        prior_data = {name for name in prior.namelist() if name.startswith("data/eln/")}
        assert prior_data
        for path in sorted(prior_data):
            assert candidate.read(path) == prior.read(path), path
        index = candidate.read("assets/eln/model/index.txt").decode().splitlines()
        language = json.loads(candidate.read("assets/eln/lang/en_us.json"))
        for station in STATIONS:
            item = f"nuclear_{station}"
            resources = (
                f"assets/eln/items/{item}.json",
                f"assets/eln/models/item/{item}_3d.json",
                f"assets/eln/textures/item/{item}.png",
                f"assets/eln/blockstates/{item}.json",
                f"assets/eln/model/{item}/tex.png",
                f"assets/eln/model/{item}/{item}.obj",
                f"data/eln/recipe/{item}.json",
                f"data/eln/advancement/recipes/misc/{item}.json",
            )
            for path in resources:
                assert candidate.read(path), path
            assert f"{item}/{item}.obj" in index and f"block.eln.{item}" in language
            recipe = json.loads(candidate.read(resources[-2]))
            assert recipe["result"]["id"] == f"eln:{item}"
        assets = set(prior.namelist())
        retired = re.findall(r"^\| `eln:([a-z0-9_]+)` \| `eln:\w+@\d+`",
                             Path("docs/gameplay-refinement-v4-removals.md").read_text(), re.MULTILINE)
        assert len(set(retired)) == 22
        for item in retired:
            assert f"assets/eln/items/{item}.json" in assets.intersection(names)
            assert f"data/eln/recipe/{item}.json" not in names
            assert f"data/eln/advancement/recipes/misc/{item}.json" not in names
        for name in ("alarm", "click"):
            assert candidate.read(f"assets/eln/sounds/nuclear_control_{name}.ogg").startswith(b"OggS")
    print(f"Preserved {len(expected)} descriptor records and {len(prior_data)} Gameplay V4 data files.")
    print(f"Verified all {len(STATIONS)} operator station kits, CAD resources, recipe unlocks and control sounds.")
    print(f"Archive entries {len(names)}")
    print(f"Source {revision}")
    print(f"SHA-256 {verifier.sha256(archive)}")
    print(f"Bytes {archive.stat().st_size}")
    print(f"Archive {archive}")


if __name__ == "__main__":
    verify(*(Path(name).resolve(strict=True) for name in sys.argv[1:]))
