#!/usr/bin/env bash
# Qualify the pinned combined integration using the local toolchain and Stage 08 fixtures.
set -euo pipefail
checkout="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)"
cd "$checkout"

expected_branch=integration/upstream-26.3-nuclear-sync-20261202
profile=integration
if [[ ${1:-} == --gameplay-v4 ]]; then
    profile=gameplay-v4
    expected_branch=feature/gameplay-refinement-v4
    shift
elif [[ ${1:-} == --nuclear-controls-v4 ]]; then
    profile=nuclear-controls-v4
    expected_branch=feature/nuclear-advanced-controls-v4
    shift
elif [[ ${1:-} == --advanced-power-systems-v1 ]]; then
    profile=advanced-power-systems-v1
    expected_branch=feature/advanced-power-systems-v1
    shift
fi
if (( $# )); then
    printf 'Usage: %s [--gameplay-v4 | --nuclear-controls-v4 | --advanced-power-systems-v1]\n' "$0" >&2
    exit 2
fi
integration_commit=6afbfdea2424a187f7b22e3ab32badb27dff1daa
gameplay_commit=14d4a27bb90ad94f8625d6ca9baef963a599c071
gameplay_hash=d651763bafd78c126a86707f7392b50898aecab6b1238378ca73394bd1d3b0cf
gameplay_archive="${ELN_GAMEPLAY_BASELINE_ARCHIVE:-$(dirname "$checkout")/ElectricalAge-gameplay-refinement-v4/.gradle/eln-gameplay-v4/run.14d4a27bb90a.p20gXa/eln-26.3-0.1.0-port.jar}"
aps_baseline_commit=699f09e50edbddf3409aadf1acbfa416d9f64dfa
aps_baseline_hash=4b17afdd642c959cb4d7e5f943f14cbafb74baab1ad308b45456f4f1e354b613
aps_baseline_results="${ELN_APS_BASELINE_RESULTS:-$(dirname "$checkout")/ElectricalAge-nuclear-advanced-controls-v4/.gradle/eln-nuclear-controls-v4/run.699f09e50edb.r8Ag0n}"
aps_donor="${ELN_APS_DONOR:-$(dirname "$checkout")/ElectricalAge-APS-donor}"
aps_tests='aps_*,aps02_*,aps03_*,aps04_*,aps05_*,wp11_exporter*,wp11_legacy_exporter_save,awg_shared_multicore_route,forkpatch_multicore*,modular_busbar*,modular_transformer*'
aps_cc_tests='aps02_cc_tweaked_capability_and_authorized_control,aps03_battery_computercraft_telemetry,aps04_cc_inverter_telemetry,aps05_cc_board_readings'
cutoff=dc48f79343f609e4225c2624e5d84e020abed884
baseline_commit=437b86530536d231a92e14c5212c9a2e29083dce
baseline_hash=c5f2439dc12d6abf9916588865e20cc8222a943d7e4134f669aa8e871241c400
evidence="$(dirname "$checkout")/eln-sync-20261202"
v4_drivers="${ELN_V4_ACCEPTANCE_DIR:-$checkout/tools/native-v4}"
baseline_archive="$(dirname "$checkout")/ElectricalAge-sync-nuclear-final/.gradle/eln-release/run.6afbfdea2424.HVp0NV/eln-26.3-0.1.0-port.jar"
qualified_integration="${ELN_V4_BASELINE_ARCHIVE:-$baseline_archive}"
original="$(dirname "$checkout")/ElectricalAge-nuclear"
stage08="$original/build/nuclear-stage08"
jar_name=eln-26.3-0.1.0-port.jar
source "$HOME/.config/eln/java-env.sh"
export PYTHONDONTWRITEBYTECODE=1

source_commit="$(git rev-parse HEAD)"
if [[ "$(git branch --show-current)" != "$expected_branch" ]] ||
   ! git merge-base --is-ancestor "$cutoff" "$source_commit" ||
   [[ -n "$(git status --porcelain=v1)" ]]; then
    printf 'Use the clean %s branch.\n' "$expected_branch" >&2
    exit 2
fi
if [[ "$profile" != integration ]] && ! git merge-base --is-ancestor "$integration_commit" "$source_commit"; then
    printf 'The branch must descend from qualified integration %s.\n' "$integration_commit" >&2
    exit 2
fi

if [[ "$profile" == nuclear-controls-v4 ]] && ! git merge-base --is-ancestor "$gameplay_commit" "$source_commit"; then
    printf 'The branch must descend from qualified Gameplay V4 %s.\n' "$gameplay_commit" >&2
    exit 2
fi
if [[ "$profile" == advanced-power-systems-v1 ]] && ! git merge-base --is-ancestor "$aps_baseline_commit" "$source_commit"; then
    printf 'The branch must descend from qualified Nuclear Controls V4 %s.\n' "$aps_baseline_commit" >&2
    exit 2
fi
results="$checkout/.gradle/eln-release"
if [[ "$profile" == gameplay-v4 ]]; then results="$checkout/.gradle/eln-gameplay-v4"; fi
if [[ "$profile" == nuclear-controls-v4 ]]; then results="$checkout/.gradle/eln-nuclear-controls-v4"; fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then results="$checkout/.gradle/eln-advanced-power-systems-v1"; fi
mkdir -p "$results"
exec 9>"$results/qualification.lock"
flock -n 9 || { printf 'A release verification is already running.\n' >&2; exit 2; }
if [[ ! -e "$results/ElectricalAge-nuclear" ]]; then
    ln -s -- "$original" "$results/ElectricalAge-nuclear"
fi
[[ "$(realpath -- "$results/ElectricalAge-nuclear")" == "$original" ]]
run_dir="$(mktemp -d "$results/run.${source_commit:0:12}.XXXXXX")"
summary="$run_dir/SUMMARY.txt"
artifact="$run_dir/$jar_name"
gradle=(./gradlew --offline --no-parallel --max-workers=2)
failed=()
printf 'Release verification (%s)\nSource %s\nUpstream cutoff %s\nRun %s\n' "$profile" "$source_commit" "$cutoff" "$run_dir" | tee "$summary"
if [[ "$profile" == gameplay-v4 ]]; then
    printf 'Qualified integration baseline %s\n' "$integration_commit" >> "$summary"
fi
if [[ "$profile" == nuclear-controls-v4 ]]; then
    printf 'Qualified Gameplay V4 baseline %s\n' "$gameplay_commit" >> "$summary"
fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then
    printf 'Qualified Nuclear Controls V4 baseline %s\nBaseline SHA-256 %s\n' "$aps_baseline_commit" "$aps_baseline_hash" >> "$summary"
fi
grep -E '^(minecraft_version|neo_version)=' gradle.properties >> "$summary"
java -version >> "$summary" 2>&1

stage() {
    local label="$1" status=0
    shift
    printf '%s  %s\n' "$(date -Is)" "$label"
    { date -Is; free -h; df -h "$checkout"; } >> "$run_dir/resources.log"
    "$@" > "$run_dir/$label.log" 2>&1 || status=$?
    printf '%s\n' "$status" > "$run_dir/$label.exit"
    printf '%s\t%s\n' "$label" "$status" >> "$run_dir/exit-codes.tsv"
    printf '  %s exit %s\n' "$label" "$status" >> "$summary"
    return "$status"
}
required() {
    local label="$1"
    if ! stage "$@"; then failed+=("$label"); fi
}
skip() {
    printf '  %s skipped (%s)\n' "$1" "$2" >> "$summary"
    printf '%s\tSKIPPED\n' "$1" >> "$run_dir/exit-codes.tsv"
    failed+=("$1")
}
validate_baseline() {
    local ref
    ref="$(git rev-parse refs/heads/feature/nuclear-power-expansion)" || return
    [[ "$ref" == "$baseline_commit" ]] || return 1
    printf '%s  %s\n' "$baseline_hash" "$stage08/$jar_name" "$baseline_hash" \
        "$evidence/previous-production/$jar_name" | sha256sum --check -
}
validate_gameplay_baseline() {
    [[ "$(git rev-parse refs/heads/feature/gameplay-refinement-v4)" == "$gameplay_commit" ]] || return 1
    printf '%s  %s\n' "$gameplay_hash" "$gameplay_archive" | sha256sum --check -
}
validate_aps_baseline() {
    printf '%s  %s\n' "$aps_baseline_hash" "$aps_baseline_results/$jar_name" | sha256sum --check - || return
    local status
    for status in dedicated-gate packaged-gate artifact-checksum reproducibility; do
        [[ $(cat "$aps_baseline_results/$status.exit") == 0 ]] || return 1
    done
}
snapshot_generated() {
    find src/generated/resources -type f -print0 | LC_ALL=C sort -z | xargs -0 sha256sum
}
full_gate() {
    local mode="$1" label="$2" log="$run_dir/$2.log"
    if [[ "$profile" == advanced-power-systems-v1 ]]; then
        python3 "$checkout/tools/verify-advanced-power-gametest.py" "$log" "$aps_baseline_results/$label.log" || return
    else
        python3 "$run_dir/gate-full-gametest.py" "$log" || return
    fi
    python3 - "$mode" "$log" "$run_dir/$label.exit" <<'PY'
from pathlib import Path
import re
import sys

mode, log, status = sys.argv[1:]
text = Path(log).read_text(errors="replace")
total, = re.findall(r"(\d+) GAME TESTS COMPLETE", text)
required_failures = re.findall(r"(\d+) required tests? failed", text)
failed = int(required_failures[-1]) if required_failures else 0
reported = set(re.findall(r"\[minecraft/LogTestReporter\]: eln:([\w_]+) failed\b", text))
assert len(reported) == failed, (reported, failed)
raw = int(Path(status).read_text())
if mode == "dedicated" and failed:
    assert raw == 1 and f"finished with non-zero exit value {failed}" in text, (raw, failed)
else:
    assert raw == failed, (raw, failed)
recipes, = re.findall(r"0 clashes among (\d+) recipes", text)
assert re.search(r"\[jei_every_item_reachable\] (?:PASS|FAIL) every EA item in JEI", text)
print(f"{int(total) - failed}/{total} GameTests. Zero crafting collisions across {recipes} recipes.")
PY
}
unit_totals() {
    python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET

for label, directory in [
    ("Root JUnit", "build/test-results/test"),
    ("CAD", "cad/build/test-results/test"),
    ("Fluid core", "fluidcore/build/test-results/test"),
]:
    reports = [ET.parse(p).getroot() for p in Path(directory).glob("TEST-*.xml")]
    assert reports, directory
    count, failures, errors, skipped = (
        sum(int(report.get(key, "0")) for report in reports)
        for key in ("tests", "failures", "errors", "skipped")
    )
    assert count and failures == errors == 0, (label, count, failures, errors)
    print(f"{label} {count - skipped} passed, {skipped} skipped")
PY
}
exact_games() {
    local label="$1" count="$2" log="$run_dir/$1.log"
    grep -qE "=+ $count GAME TESTS COMPLETE" "$log" &&
        grep -qF "All $count required tests passed" "$log" || return
    printf '%s passed %s required GameTests\n' "$label" "$count"
}
focused_games() {
    local label="$1" filter="$2"
    shift 2
    required "$label" "${gradle[@]}" "$@" runGameTestServer "-PelnGameTests=$filter"
    required "$label-count" count_focused_games "$label"
}
count_focused_games() {
    python3 - "$run_dir/$1.log" <<'PY'
from pathlib import Path
import re
import sys

text = Path(sys.argv[1]).read_text(errors="replace")
total, = re.findall(r"(\d+) GAME TESTS COMPLETE", text)
assert int(total) > 0 and f"All {total} required tests passed" in text
print(f"{total} focused GameTests passed")
PY
}
computer_craft_readings() {
    local label="$1" id
    count_focused_games "$label" || return
    for id in ${aps_cc_tests//,/ }; do
        grep -Fq "[$id] PASS " "$run_dir/$label.log" || return
    done
}
source_still_clean() {
    [[ "$(git rev-parse HEAD)" == "$source_commit" && -z "$(git status --porcelain=v1)" ]]
}

v4_native() {
    local helper="$1" scenario="$2"
    shift 2
    local file
    for file in native_session.py "$helper" "$@"; do
        [[ -r "$v4_drivers/$file" ]] || { printf 'Missing native acceptance driver %s\n' "$v4_drivers/$file"; return 2; }
        cp -- "$v4_drivers/$file" "$run_dir/$file"
    done
    env -u ELN_V4_RESUME_WORLD -u ELN_NATIVE_V4_ICON_ONLY \
        ELN_NATIVE_CABLES=1 ELN_NATIVE_V4_ORIENTATIONS=1 ELN_NATIVE_V4_CORNERS=1 ELN_NATIVE_V4_DEVICES=1 \
        ELN_NATIVE_OUTPUT_ROOT="$run_dir" ELN_NUCLEAR_FIXTURES="$original" \
        python3 "$run_dir/$helper" "$artifact" "$scenario"
}

# Run the established helpers in a private output directory. Stage 08 inputs stay read-only.
cp -- "$evidence/"{test-package.py,native-smoke.py,gate-full-gametest.py} "$run_dir/"
required stage08-baseline validate_baseline
if [[ "$profile" == nuclear-controls-v4 ]]; then required gameplay-v4-baseline validate_gameplay_baseline; fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then required nuclear-controls-v4-baseline validate_aps_baseline; fi
required clean-build "${gradle[@]}" -PtestHeap=3g :clean :build :cad:test --rerun :fluidcore:test --rerun
if [[ $(cat "$run_dir/clean-build.exit") == 0 ]]; then
    required unit-results unit_totals
    if [[ -f "build/libs/$jar_name" ]]; then
        cp -- "build/libs/$jar_name" "$artifact"
        if [[ "$profile" == advanced-power-systems-v1 ]]; then
            required archive python3 "$checkout/tools/verify-advanced-power-archive.py" "$artifact" "$aps_baseline_results/$jar_name" "$aps_donor"
        elif [[ "$profile" == nuclear-controls-v4 ]]; then
            required archive python3 "$checkout/tools/verify-nuclear-controls-archive.py" "$artifact" "$gameplay_archive"
        elif [[ "$profile" == gameplay-v4 ]]; then
            required archive python3 "$checkout/tools/verify-gameplay-v4-archive.py" "$artifact" "$qualified_integration"
        else
            required archive python3 "$evidence/inspect-archive.py" "$artifact"
        fi
        sha256sum "$artifact" > "$run_dir/SHA256SUMS"
    else
        skip archive 'clean build did not produce a runtime JAR'
    fi
else
    skip unit-results 'clean build failed'
    skip archive 'clean build failed'
fi

if [[ "$profile" == nuclear-controls-v4 ]]; then
    required dedicated-advanced "${gradle[@]}" runGameTestServer '-PelnGameTests=nuclear_operator*'
    required dedicated-advanced-count exact_games dedicated-advanced 7
fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then
    focused_games dedicated-aps "$aps_tests"
    focused_games optional-absent 'aps02_*,aps05_*' -I "$checkout/tools/aps-no-guideme.gradle"
    required optional-computercraft "${gradle[@]}" -PelnComputerCraftRuntime runGameTestServer "-PelnGameTests=$aps_cc_tests"
    required optional-computercraft-count computer_craft_readings optional-computercraft
fi
stage dedicated-full "${gradle[@]}" runGameTestServer || true
required dedicated-gate full_gate dedicated dedicated-full

if [[ -f "$run_dir/archive.exit" && $(cat "$run_dir/archive.exit") == 0 ]]; then
    nuclear_selection="$(cat "$stage08/nuclear-selection.txt")"
    nuclear_count=65
    if [[ "$profile" != integration ]]; then
        nuclear_selection+=",nuclear_reactor_sided_item_ports,nuclear_reactor_unprimed_native_pump_fill"
        nuclear_count=67
    fi
    hazard_selection=nuclear_hazard_adapter
    hazard_count=2
    if [[ "$profile" == nuclear-controls-v4 || "$profile" == advanced-power-systems-v1 ]]; then
        nuclear_selection+=",nuclear_operator*"
        nuclear_count=73
        hazard_selection+=",nuclear_operator_hazards"
        hazard_count=3
    fi
    required packaged-nuclear python3 "$run_dir/test-package.py" final-nuclear "$artifact" "$nuclear_selection"
    required packaged-nuclear-count exact_games packaged-nuclear "$nuclear_count"
    for setting in hazards-enabled hazards-disabled hazards-markers-disabled hazards-both-disabled; do
        required "$setting" python3 "$run_dir/test-package.py" "final-$setting" "$artifact" "$hazard_selection"
        required "$setting-count" exact_games "$setting" "$hazard_count"
    done
    if [[ "$profile" == advanced-power-systems-v1 ]]; then
        required native-advanced v4_native native-nuclear-controls.py native-advanced native-reactor-v4.py
        required native-multiplayer env ELN_NATIVE_CABLES=1 python3 "$run_dir/native-smoke.py" "$artifact" native-final
        required v4-native-awg v4_native native-awg-shared-smoke.py native-v4-awg native_awg_devices.py
        required v4-native-outlets v4_native native-outlet-smoke.py native-v4-outlets
        if [[ -z ${ELN_APS_NATIVE_EVIDENCE:-} ]]; then
            required native-utility-session v4_native native-aps-utility.py native-aps
        fi
        required native-aps python3 "$checkout/tools/verify-aps-native-evidence.py" "$artifact" "${ELN_APS_NATIVE_EVIDENCE:-$run_dir/native-aps}"
        required packaged-aps python3 "$run_dir/test-package.py" final-aps "$artifact" "$aps_tests"
        required packaged-aps-count count_focused_games packaged-aps
        for hazard in on off; do
            required "aps-hazards-$hazard" python3 "$checkout/tools/run-aps-packaged-hazards.py" \
                "$run_dir/test-package.py" "$artifact" "$hazard"
            required "aps-hazards-$hazard-count" exact_games "aps-hazards-$hazard" 3
        done
    elif [[ "$profile" == nuclear-controls-v4 ]]; then
        required native-advanced v4_native native-nuclear-controls.py native-advanced native-reactor-v4.py
    else
        required native-multiplayer env ELN_NATIVE_CABLES=1 python3 "$run_dir/native-smoke.py" "$artifact" native-final
    fi
    if [[ "$profile" == gameplay-v4 ]]; then
        required v4-native-awg v4_native native-awg-shared-smoke.py native-v4-awg native_awg_devices.py
        required v4-native-outlets v4_native native-outlet-smoke.py native-v4-outlets
        required v4-native-fans v4_native native-fan-v4.py native-v4-fans
        required v4-native-reactor v4_native native-reactor-v4.py native-v4-reactor
    fi
    stage packaged-full python3 "$run_dir/test-package.py" final-packaged-full "$artifact" || true
    required packaged-gate full_gate packaged packaged-full
else
    skip packaged-regressions 'a provenance-checked JAR is required'
    skip native-multiplayer 'a provenance-checked JAR is required'
fi

snapshot_generated > "$run_dir/generated-before.sha256"
required datagen-first "${gradle[@]}" runClientData
snapshot_generated > "$run_dir/generated-first.sha256"
required datagen-second "${gradle[@]}" runClientData
snapshot_generated > "$run_dir/generated-second.sha256"
required datagen-first-comparison cmp "$run_dir/generated-before.sha256" "$run_dir/generated-first.sha256"
required datagen-second-comparison cmp "$run_dir/generated-first.sha256" "$run_dir/generated-second.sha256"
printf 'Generated files hashed %s\n' "$(wc -l < "$run_dir/generated-before.sha256")" >> "$summary"
required source-before-rebuild source_still_clean

if [[ -f "$run_dir/archive.exit" && $(cat "$run_dir/archive.exit") == 0 ]] && source_still_clean; then
    required clean-rebuild "${gradle[@]}" --no-build-cache :clean :jar
    if [[ $(cat "$run_dir/clean-rebuild.exit") == 0 ]]; then
        required reproducibility cmp "$artifact" "build/libs/$jar_name"
        required artifact-checksum sha256sum --check "$run_dir/SHA256SUMS"
    else
        skip reproducibility 'clean rebuild failed'
    fi
else
    skip reproducibility 'a provenance-checked JAR and clean source are required'
fi
required source-after-qualification source_still_clean
required stage08-baseline-after validate_baseline
if [[ "$profile" == nuclear-controls-v4 ]]; then required gameplay-v4-baseline-after validate_gameplay_baseline; fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then required nuclear-controls-v4-baseline-after validate_aps_baseline; fi

for log in archive unit-results dedicated-advanced-count dedicated-gate packaged-gate packaged-nuclear-count hazards-enabled-count \
    hazards-disabled-count hazards-markers-disabled-count hazards-both-disabled-count dedicated-aps-count optional-absent-count \
    optional-computercraft-count packaged-aps-count aps-hazards-on-count aps-hazards-off-count native-aps; do
    [[ ! -f "$run_dir/$log.log" ]] || cat "$run_dir/$log.log" >> "$summary"
done
if [[ "$profile" == nuclear-controls-v4 && -f "$run_dir/native-advanced.exit" ]]; then
    printf 'Native evidence %s\n' "$run_dir/native-advanced" >> "$summary"
    grep -E '^Native turbine produced|^V3 world reactor' "$run_dir/native-advanced.log" >> "$summary" || true
    if [[ -f "$run_dir/native-advanced/operating-tick-rate.txt" ]]; then
        cat "$run_dir/native-advanced/operating-tick-rate.txt" >> "$summary"
    fi
fi
if (( ${#failed[@]} )); then
    printf 'Release gates failed or could not run: %s\n' "${failed[*]}" >> "$summary"
    cat "$summary"
    exit 1
fi
if [[ "$profile" == advanced-power-systems-v1 ]]; then
    printf 'All release gates passed with the qualified Nuclear Controls V4 exceptions, where present.\n' >> "$summary"
else
    printf 'All release gates passed with the documented Stage 08 exceptions, where present.\n' >> "$summary"
fi
cat "$summary"
