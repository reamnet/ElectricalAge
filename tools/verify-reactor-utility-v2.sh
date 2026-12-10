#!/usr/bin/env bash
# Run the V2 production gates from a clean local checkout. Evidence is retained even if a gate fails.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
checkout="$PWD"
if [[ -n "$(git status --porcelain=v1)" ]]; then
    printf "Commit tracked changes before production verification.\n" >&2
    exit 1
fi
git merge-base --is-ancestor 74c545dee0fe HEAD
if [[ -r "${ELN_JAVA_ENV:-$HOME/.config/eln/java-env.sh}" ]]; then
    source "${ELN_JAVA_ENV:-$HOME/.config/eln/java-env.sh}"
fi

aps_root="$(dirname "$checkout")/ElectricalAge-advanced-power-systems-v1"
aps_run="${ELN_RUV2_APS_RESULTS:-$aps_root/.gradle/eln-advanced-power-systems-v1/run.74c545dee0fe.uF7mkQ}"
baseline="$aps_run/eln-26.3-0.1.0-port.jar"
fixtures="$(realpath "${ELN_NUCLEAR_FIXTURES:-$(dirname "$checkout")/ElectricalAge-nuclear}")"
resolved_baseline_case='gui_packets_reject_bad_values_energyconverterelntoother'
root="$checkout/.gradle/eln-reactor-utility-refinement-v2"
mkdir -p "$root"
results="$(mktemp -d "$root/run.$(git rev-parse --short=12 HEAD).XXXXXX")"
summary="$results/SUMMARY.txt"
artifact="$results/eln-26.3-0.1.0-port.jar"
source_commit="$(git rev-parse HEAD)"
gradle=(./gradlew --offline --no-parallel --max-workers=2)
verify=(python3 tools/verify-reactor-utility-v2.py)
printf 'Reactor and Utility Refinement V2\nSource %s\nAPS baseline %s\nResults %s\n' "$source_commit" "$baseline" "$results" | tee "$summary"
failures=()
stage() {
    local name="$1" status=0
    shift
    "$@" > "$results/$name.log" 2>&1 || status=$?
    printf '%s exit %s\n' "$name" "$status" | tee -a "$summary"
    printf '%s\n' "$status" > "$results/$name.exit"
    # The APS comparator checks the complete transcript and its known inherited exceptions.
    if (( status )) && [[ "$name" != dedicated-full && "$name" != packaged-full ]]; then failures+=("$name"); fi
}
generated() {
    git status --porcelain=v1 -- src/generated/resources
    [[ -z "$(git status --porcelain=v1 -- src/generated/resources)" ]]
}
confirmed_cases() {
    local log="$1" list="$2" id
    local -a ids
    IFS=, read -r -a ids <<< "$list"
    for id in "${ids[@]}"; do
        grep -Fq "[$id] PASS " "$log" || return 1
    done
}

stage clean-build "${gradle[@]}" :clean :assemble
if [[ ! -s build/libs/eln-26.3-0.1.0-port.jar ]]; then exit 1; fi
cp build/libs/eln-26.3-0.1.0-port.jar "$artifact"
stage archive "${verify[@]}" archive "$artifact" "$baseline"
cat "$results/archive.log" >> "$summary"
selection='nuclear_*,aps*,forkpatch_pole_attachment*,forkpatch_distribution*,forkpatch_load_bank*,wp11_exporter*,wp11_legacy_exporter_save,gui_packets_reject_bad_values_energyconverterelntoother,recipes_no_two_alike'
v2_cases='nuclear_operator_spent_output_cause,nuclear_operator_linked_controls,nuclear_operator_continuous_fuel,nuclear_operator_pending_fuel_reload,nuclear_industrial_plant_grade_1,nuclear_industrial_plant_grade_2,nuclear_industrial_plant_grade_3,aps02_scada_reactor_private_telemetry,aps_fault_indicator_mounted_service_isolation,forkpatch_load_bank_transactional_packets_and_config_tool,gui_packets_reject_bad_values_energyconverterelntoother,recipes_no_two_alike'
stage dedicated-focused "${gradle[@]}" runGameTestServer "-PelnGameTests=$selection"
stage dedicated-reports confirmed_cases "$results/dedicated-focused.log" "$v2_cases"
stage packaged-focused "${verify[@]}" packaged "$artifact" "$fixtures" "$results/packaged-focused" "$selection" off
stage packaged-reports confirmed_cases "$results/packaged-focused.log" "$v2_cases"
stage sandbox-enabled "${verify[@]}" packaged "$artifact" "$fixtures" "$results/sandbox-enabled" 'nuclear_operator_hazards,nuclear_operator_sandbox_repair,nuclear_operator_manual_supply,nuclear_hazard_adapter*' on
stage sandbox-effects-disabled "${verify[@]}" packaged "$artifact" "$fixtures" "$results/sandbox-effects-disabled" 'nuclear_operator_hazards' effects-off
stage sandbox-disabled "${verify[@]}" packaged "$artifact" "$fixtures" "$results/sandbox-disabled" 'nuclear_operator_hazards,nuclear_operator_sandbox_repair,nuclear_operator_manual_supply,nuclear_hazard_adapter*' off
cc_cases='aps02_cc_tweaked_capability_and_authorized_control,aps03_battery_computercraft_telemetry,aps04_cc_inverter_telemetry,aps05_cc_board_readings'
stage optional-computercraft "${gradle[@]}" -PelnComputerCraftRuntime runGameTestServer "-PelnGameTests=$cc_cases"
stage optional-computercraft-reports confirmed_cases "$results/optional-computercraft.log" "$cc_cases"
optional_cache="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1/maven.modrinth"
stage packaged-optional "${verify[@]}" packaged "$artifact" "$fixtures" "$results/packaged-optional" "$cc_cases" off \
    "$optional_cache"/gu7yAYhd/dNPuF2s9/*/gu7yAYhd-dNPuF2s9.jar \
    "$optional_cache"/jade/26.3.5+neoforge/*/jade-26.3.5+neoforge.jar \
    "$optional_cache"/curios/17.0.0-beta.3+26.3/*/curios-17.0.0-beta.3+26.3.jar
stage packaged-optional-reports confirmed_cases "$results/packaged-optional.log" "$cc_cases"

export ELN_NUCLEAR_FIXTURES="$fixtures" ELN_NATIVE_OUTPUT_ROOT="$results"
export ELN_NATIVE_X11_CLICKS="${ELN_NATIVE_X11_CLICKS:-1}"
industrial_world="${ELN_RUV2_INDUSTRIAL_WORLD:-$root/evidence/baseline/server/world}"
stage native-industrial env ELN_V4_RESUME_WORLD="$industrial_world" \
    python3 tools/native-v4/native-reactor-industrial.py "$artifact" native-industrial
if [[ -n "${ELN_RUV2_PROGRESSION_WORLD:-}" ]]; then
    stage native-progression env ELN_V4_RESUME_WORLD="$ELN_RUV2_PROGRESSION_WORLD" \
        python3 tools/native-v4/native-reactor-progression.py "$artifact" native-progression
else
    stage native-progression env -u ELN_V4_RESUME_WORLD \
        python3 tools/native-v4/native-reactor-progression.py "$artifact" native-progression
fi
if [[ -n "${ELN_RUV2_NATIVE_EVIDENCE:-}" && -n "${ELN_RUV2_SANDBOX_EVIDENCE:-}" && -n "${ELN_RUV2_RESTART_EVIDENCE:-}" ]]; then
    stage native "${verify[@]}" evidence "$artifact" "$ELN_RUV2_NATIVE_EVIDENCE" \
        "$ELN_RUV2_SANDBOX_EVIDENCE" "$ELN_RUV2_RESTART_EVIDENCE"
else
    if [[ -n "${ELN_RUV2_NATIVE_WORLD:-}" ]]; then
        stage native-normal env ELN_V4_RESUME_WORLD="$ELN_RUV2_NATIVE_WORLD" \
            python3 tools/native-v4/native-reactor-utility-v2.py "$artifact" native-normal
    else
        stage native-normal env -u ELN_V4_RESUME_WORLD python3 tools/native-v4/native-reactor-utility-v2.py "$artifact" native-normal
    fi
    if [[ -f "$results/native-normal/reactor-utility-results.json" ]]; then
        stage native-sandbox env ELN_RUV2_SANDBOX=1 ELN_V4_RESUME_WORLD="$results/native-normal/server/world" \
            python3 tools/native-v4/native-reactor-utility-v2.py "$artifact" native-sandbox
        stage native-restart env ELN_RUV2_RESTART=1 ELN_V4_RESUME_WORLD="$results/native-normal/server/world" \
            python3 tools/native-v4/native-reactor-utility-v2.py "$artifact" native-restart
        stage native "${verify[@]}" evidence "$artifact" "$results/native-normal" "$results/native-sandbox" "$results/native-restart"
    fi
fi

if [[ -n "${ELN_RUV2_FUEL_EVIDENCE:-}" && -n "${ELN_RUV2_FUEL_RESTART_EVIDENCE:-}" ]]; then
    stage native-fuel-report "${verify[@]}" fuel-evidence "$artifact" "$ELN_RUV2_FUEL_EVIDENCE" "$ELN_RUV2_FUEL_RESTART_EVIDENCE"
else
    if [[ -n "${ELN_RUV2_FUEL_WORLD:-}" ]]; then
        stage native-fuel env ELN_V4_RESUME_WORLD="$ELN_RUV2_FUEL_WORLD" \
            python3 tools/native-v4/native-reactor-fuel.py "$artifact" native-fuel
    else
        stage native-fuel env -u ELN_V4_RESUME_WORLD python3 tools/native-v4/native-reactor-fuel.py "$artifact" native-fuel
    fi
    if [[ -f "$results/native-fuel/fuel-results.json" ]]; then
        stage native-fuel-restart env ELN_RUV2_RESTART=1 ELN_V4_RESUME_WORLD="$results/native-fuel/server/world" \
            python3 tools/native-v4/native-reactor-fuel.py "$artifact" native-fuel-restart
        stage native-fuel-report "${verify[@]}" fuel-evidence "$artifact" "$results/native-fuel" "$results/native-fuel-restart"
    fi
fi

if [[ -n "${ELN_RUV2_DESTRUCTION_EVIDENCE:-}" && -n "${ELN_RUV2_MODULE_RESTART_EVIDENCE:-}" && -n "${ELN_RUV2_DISABLED_EVIDENCE:-}" ]]; then
    stage destruction-fluid-report "${verify[@]}" destruction-fluid-evidence "$artifact" "$ELN_RUV2_DESTRUCTION_EVIDENCE" \
        "$ELN_RUV2_MODULE_RESTART_EVIDENCE" "$ELN_RUV2_DISABLED_EVIDENCE"
else
    module_world="${ELN_RUV2_MODULE_WORLD:-$results/native-normal/server/world}"
    stage destruction-fluid-native env ELN_V4_RESUME_WORLD="$module_world" \
        python3 tools/native-v4/native-reactor-destruction-fluid.py "$artifact" destruction-fluid-native
    stage destruction-fluid-disabled env ELN_RUV2_DESTRUCTION=disabled ELN_V4_RESUME_WORLD="$module_world" \
        python3 tools/native-v4/native-reactor-destruction-fluid.py "$artifact" destruction-fluid-disabled
    if [[ -f "$results/destruction-fluid-native/destruction-fluid-results.json" ]]; then
        stage destruction-fluid-restart env ELN_RUV2_DESTRUCTION=restart ELN_V4_RESUME_WORLD="$results/destruction-fluid-native/server/world" \
            python3 tools/native-v4/native-reactor-destruction-fluid.py "$artifact" destruction-fluid-restart
        stage destruction-fluid-report "${verify[@]}" destruction-fluid-evidence "$artifact" "$results/destruction-fluid-native" \
            "$results/destruction-fluid-restart" "$results/destruction-fluid-disabled"
    fi
fi

stage junit-and-build-checks "${gradle[@]}" :build :cad:test :fluidcore:test
if [[ -d build/test-results/test ]]; then
    cp -a build/test-results/test "$results/root-test-results"
    cp -a cad/build/test-results/test "$results/cad-test-results"
    cp -a fluidcore/build/test-results/test "$results/fluidcore-test-results"
fi
stage dedicated-full "${gradle[@]}" runGameTestServer
stage regression python3 tools/verify-advanced-power-gametest.py "$results/dedicated-full.log" "$aps_run/dedicated-full.log" "$resolved_baseline_case"
stage packaged-full "${verify[@]}" packaged "$artifact" "$fixtures" "$results/packaged-full" '*' off
stage packaged-regression python3 tools/verify-advanced-power-gametest.py "$results/packaged-full.log" "$aps_run/dedicated-full.log" "$resolved_baseline_case"
stage datagen "${gradle[@]}" runClientData
stage generated generated
stage rebuild "${gradle[@]}" --no-build-cache :clean :jar
stage reproducible cmp "$artifact" build/libs/eln-26.3-0.1.0-port.jar
stage source-clean test -z "$(git status --porcelain=v1)"
stage source-unchanged test "$(git rev-parse HEAD)" = "$source_commit"
sha256sum "$artifact" | tee "$results/SHA256SUMS" | tee -a "$summary"
if (( ${#failures[@]} )); then
    printf 'Failed gates %s\n' "${failures[*]}" | tee -a "$summary"
    exit 1
fi
