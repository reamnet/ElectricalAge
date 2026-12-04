#!/usr/bin/env python3
"""Run the packaged APS hazard policy checks with explicit server settings."""
import runpy
from pathlib import Path
import sys

helper, jar, mode = sys.argv[1:]
assert mode in ("on", "off")
helper = Path(helper).resolve(strict=True)
name = f"final-aps-hazards-{mode}"
expected_dir = helper.parent / name / "config"
settings = ("[electricalHazards]\n" +
            "".join(f"{key} = {str(mode == 'on').lower()}\n" for key in
                    ("contactArcEffects", "contactArcDamage", "batteryVentEffects")))
# Extend the established packaged runner at its subprocess boundary. It creates
# the fresh run directory before launch, and supplies the isolated runtime.
import subprocess
launch = subprocess.call


def with_aps_settings(*args, **kwargs):
    assert Path(kwargs["cwd"]) == expected_dir.parent
    expected_dir.mkdir()
    (expected_dir / "eln-synced.toml").write_text(settings)
    options = args[0]
    options[1:1] = [f"-Deln.aps.testHazards={mode}"]
    return launch(*args, **kwargs)


subprocess.call = with_aps_settings
sys.argv = [str(helper), name, jar, "aps05_hazard_profile,aps03_battery_protection_and_restart"]
runpy.run_path(str(helper), run_name="__main__")
