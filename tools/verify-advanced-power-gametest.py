#!/usr/bin/env python3
"""Require full completion and compare each surviving exception with the pinned baseline."""
from collections import Counter
from pathlib import Path
import re
import sys


def failures(text):
    return Counter(re.findall(r"\[minecraft/LogTestReporter\]: eln:([\w_]+) failed\b", text))


def assertions(text, case):
    return Counter(re.findall(rf"\[{case}\] FAIL (.*)", text))


def verify(new_path, baseline_path, resolved=()):
    current = new_path.read_text(errors="replace")
    baseline = baseline_path.read_text(errors="replace")
    known = {"golden_descriptors", "golden_slots", "jei_every_item_reachable"}
    baseline_total, = re.findall(r"(\d+) GAME TESTS COMPLETE", baseline)
    current_total, = re.findall(r"(\d+) GAME TESTS COMPLETE", current)
    assert int(current_total) >= int(baseline_total), "Full GameTest suite shrank"
    prior, actual = failures(baseline), failures(current)
    fixed = set(resolved)
    assert set(prior) == known | fixed and not (actual - prior), (prior, actual)
    assert not set(actual) & fixed, f"Required fixes still failing: {set(actual) & fixed}"
    for case in actual:
        if case != "jei_every_item_reachable":
            expected = assertions(baseline, case)
            assert expected and assertions(current, case) == expected, case
            print(f"{case}: {sum(expected.values())} qualified historical assertions")
            continue
        assert re.findall(r"\[jei_every_item_reachable\] INFO jei: (.*)", current) == ["nibble_memory_chip: no page"]
        totals = re.findall(r"every EA item in JEI has a way to make it from vanilla: 1 unreachable of (\d+) listed, (\d+) ways",
                            "\n".join(assertions(current, case)))
        expected_totals = re.findall(r"every EA item in JEI has a way to make it from vanilla: 1 unreachable of (\d+) listed, (\d+) ways",
                                     "\n".join(assertions(baseline, case)))
        assert len(totals) == len(expected_totals) == 1
        assert all(int(new) >= int(old) for new, old in zip(totals[0], expected_totals[0]))
        print("JEI: only the qualified nibble_memory_chip gap remains")
    print(f"Completed {current_total} cases with {sum(actual.values())} historical exceptions.")


if __name__ == "__main__":
    candidate, prior, *resolved = sys.argv[1:]
    verify(Path(candidate), Path(prior), resolved)
