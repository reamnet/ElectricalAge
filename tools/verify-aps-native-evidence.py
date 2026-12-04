#!/usr/bin/env python3
"""Check same-archive native utility acceptance evidence recorded by the players."""
import hashlib
import json
from pathlib import Path
import sys

CHECKS = {
    "plant", "renewable_storage", "automatic_transfers", "overhead_feeder", "distribution",
    "multicore", "protection_lockout", "energy_isolation", "scada_diagnostics", "unauthorized_player",
    "paid_inventory", "chunk_reload", "dedicated_restart", "vent_effect", "contact_damage", "audible_playback",
}


def verify(archive, folder):
    record = folder / "acceptance.json"
    if not record.exists():
        raise SystemExit(f"Missing same-archive player acceptance at {record}. See docs/aps/TEST_PLAN.md.")
    report = json.loads(record.read_text())
    with archive.open("rb") as stream:
        sha256 = hashlib.file_digest(stream, "sha256").hexdigest()
    assert report["sha256"] == sha256, "Native acceptance used a different production archive"
    assert len(set(report["players"])) >= 2, "Multiplayer acceptance requires two players"
    assert report["normal_player_placement"] is True, "Native placement and wiring are required"
    assert set(report["checks"]) == CHECKS
    visual = set()
    for case, result in report["checks"].items():
        assert result["pass"] is True and result["observation"].strip(), case
        assert result["evidence"], case
        for name in result["evidence"]:
            evidence = (folder / name).resolve()
            assert evidence.is_relative_to(folder.resolve()) and evidence.is_file() and evidence.stat().st_size, name
            if evidence.suffix.lower() == ".png":
                with evidence.open("rb") as image:
                    assert image.read(8) == b"\x89PNG\r\n\x1a\n", name
                visual.add(name)
    assert len(visual) >= 3, "Include client screenshots of the utility installation"
    print(f"Native operator acceptance {len(CHECKS)} checks using {len(set(report['players']))} clients.")
    print(f"Recorded evidence {folder.resolve()}")


if __name__ == "__main__":
    verify(*(Path(arg) for arg in sys.argv[1:]))
