"""Verify the V4 archive against its pinned integration and expected art changes."""
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile


INTEGRATION = "6afbfdea2424a187f7b22e3ab32badb27dff1daa"
INTEGRATION_SHA256 = "1b11f0eb46817a30cbf51c80d48ec33eb710de3f6aeaef9c5561ac93c5efbaa3"
ART = {
    "assets/eln/gui/nuclear_control_panel.json",
    "assets/eln/textures/item/nuclear_annunciator.png",
    "assets/eln/textures/item/nuclear_control_panel.png",
    "assets/eln/textures/item/nuclear_reactor.png",
    "assets/eln/textures/item/twelve_circuit_american_breaker_panel.png",
}
for name in ("nuclearreactor", "nuclearcontrolpanel", "nuclearannunciator"):
    ART.add(f"assets/eln/model/{name}/{name}.obj")
    ART.add(f"assets/eln/model/{name}/tex.png")


def sha256(path):
    with path.open("rb") as handle:
        return hashlib.file_digest(handle, "sha256").hexdigest()


def git(*args):
    return subprocess.check_output(("git", *args), text=True).strip()


def main(archive, baseline):
    assert sha256(baseline) == INTEGRATION_SHA256, baseline
    revision = git("rev-parse", "HEAD")
    expected = json.loads(git("show", f"{INTEGRATION}:src/main/resources/eln-ids.json"))
    retired = re.findall(
        r"^\| \x60eln:([a-z0-9_]+)\x60 \| \x60eln:\w+@\d+\x60",
        Path("docs/gameplay-refinement-v4-removals.md").read_text(),
        re.MULTILINE,
    )
    assert len(retired) == 22 and len(set(retired)) == 22, retired
    with ZipFile(archive) as candidate, ZipFile(baseline) as prior:
        names = candidate.namelist()
        assert candidate.testzip() is None
        assert len(set(names)) == len(names), Counter(names).most_common(4)
        assert b"commit=" + revision[:12].encode() + b"\n" in candidate.read("eln-build.properties")
        assert json.loads(candidate.read("eln-ids.json")) == expected
        assert candidate.read("META-INF/neoforge.mods.toml")
        assert not [name for name in names if name.startswith(("world/", "logs/", "run/")) or name.endswith("server.properties")]

        assert all(candidate.read(path) != prior.read(path) for path in ART), "Updated art equals the integrated asset"
        nuclear_data = {name for name in prior.namelist() if name.startswith("data/eln/") and "nuclear" in name and name.endswith(".json")}
        assert nuclear_data
        assert all(candidate.read(name) == prior.read(name) for name in nuclear_data)
        for name in retired:
            assert f"assets/eln/items/{name}.json" in names, name
            assert f"data/eln/recipe/{name}.json" not in names, name
            assert f"data/eln/advancement/recipes/misc/{name}.json" not in names, name
    print(f"Preserved {len(expected)} legacy descriptor records and {len(nuclear_data)} nuclear data assets.")
    print(f"Verified {len(ART)} replaced assets and {len(retired)} retired items with retained item models.")
    print(f"Archive entries {len(names)}")
    print(f"Source {revision}")
    print(f"SHA-256 {sha256(archive)}")
    print(f"Bytes {archive.stat().st_size}")
    print(f"Archive {archive}")


if __name__ == "__main__":
    main(*(Path(name).resolve(strict=True) for name in sys.argv[1:]))
