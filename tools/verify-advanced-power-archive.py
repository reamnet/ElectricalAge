#!/usr/bin/env python3
"""Check APS V1 production provenance against Nuclear Controls V4 and APS-04."""
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile

NUCLEAR = "699f09e50edbddf3409aadf1acbfa416d9f64dfa"
NUCLEAR_SHA256 = "4b17afdd642c959cb4d7e5f943f14cbafb74baab1ad308b45456f4f1e354b613"
APS04 = "ce901c405e0d6ec38c9f813e575bcbb5715e6763"
DONOR = "aac66a367484d6a838f48b823bd08ae30142146d"


def git(*args, worktree="."):
    return subprocess.check_output(["git", "-C", str(worktree), *args], text=True).strip()


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def without_fixed_voltage_badge(asset):
    vertices = []
    active = ""
    kept = []
    removed = 0
    for line in asset.decode().splitlines(keepends=True):
        tokens = line.split()
        if tokens:
            if tokens[0] == "o":
                active = tokens[1]
            elif tokens[0] == "vt":
                vertices.append(tuple(map(float, tokens[1:3])))
            elif tokens[0] == "f" and active == "case":
                u, v = zip(*(vertices[int(ref.split("/")[1]) - 1] for ref in tokens[1:]))
                if (min(u), min(v), max(u), max(v)) == (.25, .625, .625, .75):
                    removed += 1
                    continue
        kept.append(line)
    assert removed == 2
    return "".join(kept).encode()


def verify(archive, baseline, donor):
    assert digest(baseline) == NUCLEAR_SHA256, baseline
    assert git("rev-parse", "HEAD", worktree=donor) == DONOR
    assert not git("branch", "--show-current", worktree=donor) and not git("status", "--porcelain", worktree=donor)
    donor_license = git("show", f"{DONOR}:LICENSE.md", worktree=donor)
    assert "LGPL V3.0" in donor_license and "Attribution-NonCommercial-ShareAlike 3.0" in donor_license
    head = git("rev-parse", "HEAD")
    identities = Path("src/main/resources/eln-ids.json")
    current = json.loads(identities.read_text())
    aps04 = json.loads(git("show", f"{APS04}:{identities}"))
    qualified = json.loads(git("show", f"{NUCLEAR}:{identities}"))
    for old in (qualified, aps04):
        assert all(current.get(key) == value for key, value in old.items()), "Registry identity changed"
    added = {row["name"] for key, row in current.items() if key not in qualified}
    def duplicate_paths(rows):
        counts = Counter(row["name"] for row in rows.values())
        return {name: count for name, count in counts.items() if count > 1}
    assert duplicate_paths(current) == duplicate_paths(aps04), "New repeated path in registry map"

    with ZipFile(archive) as candidate, ZipFile(baseline) as nuclear:
        paths = set(candidate.namelist())
        assert len(paths) == len(candidate.namelist()) and candidate.testzip() is None
        assert b"commit=" + head[:12].encode() + b"\n" in candidate.read("eln-build.properties")
        assert b"commit=" + NUCLEAR[:12].encode() + b"\n" in nuclear.read("eln-build.properties")
        assert json.loads(candidate.read("eln-ids.json")) == current
        assert json.loads(nuclear.read("eln-ids.json")) == qualified
        assert candidate.read("META-INF/neoforge.mods.toml")
        assert not [name for name in paths if name.startswith(("world/", "run/", "logs/")) or name.endswith("server.properties")]
        retained = {path for path in nuclear.namelist() if re.match(r"(?:data/eln/|assets/eln/(?:items|blockstates)/)", path)}
        assert not (retained - paths), sorted(retained - paths)
        retired = re.findall(r"^\| `eln:([a-z0-9_]+)` \| `eln:\w+@\d+`",
                             Path("docs/gameplay-refinement-v4-removals.md").read_text(), re.MULTILINE)
        assert len(set(retired)) == 22
        for item in retired:
            assert f"assets/eln/items/{item}.json" in paths
            assert f"data/eln/recipe/{item}.json" not in paths
        for item in added:
            assert candidate.read(f"assets/eln/items/{item}.json"), item
            assert candidate.read(f"data/eln/recipe/{item}.json"), item
        for phase in range(1, 6):
            notice = candidate.read(f"assets/eln/licenses/aps0{phase}-donor.txt").decode()
            assert DONOR in notice and "3.0" in notice and "Electrical Age team" in notice
            assert "LGPL" in notice or "GNU Lesser General Public License" in notice
        assert "FeExportControl" in Path("docs/aps/CODE_REUSE.md").read_text()
        for model in ("breakerbox50", "smdb", "smdbtall", "mdb", "busway800"):
            folder = f"assets/eln/model/{model}"
            for path in sorted(name for name in paths if name.startswith(folder + "/") and not name.endswith("/")):
                donor_asset = donor / "src/main/resources" / path
                source_asset = donor_asset.read_bytes()
                if model in {"smdb", "smdbtall", "mdb"} and path.endswith(".obj"):
                    source_asset = without_fixed_voltage_badge(source_asset)
                assert candidate.read(path) == source_asset, path
            assert f"{model}/{model}.obj" in candidate.read("assets/eln/model/index.txt").decode().splitlines()
        for path in ("META-INF/LICENSE.md", "META-INF/licenses/LGPL-3.0.txt", "META-INF/licenses/GPL-3.0.txt"):
            assert candidate.read(path), path
    print(f"Registry {len(current)} identities; all {len(aps04)} APS-04 and {len(qualified)} Nuclear Controls V4 records preserved.")
    print(f"Checked {len(added)} APS item/recipe pairs, {len(retained)} retained resources, 22 retirements and five donor notices.")
    print(f"Source {head}\nNuclear Controls V4 {NUCLEAR}\nDonor {DONOR}")
    print(f"Archive {archive}\nArchive entries {len(paths)}\nSHA-256 {digest(archive)}")


if __name__ == "__main__":
    verify(*(Path(arg).resolve(strict=True) for arg in sys.argv[1:]))
