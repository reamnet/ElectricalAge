#!/usr/bin/env python3
"""Bounded, local-only Codex queue for reviewed Electrical Age nuclear tasks."""
import argparse
import datetime as dt
import fcntl
import json
import os
from pathlib import Path
import re
import shlex
import signal
import subprocess
import sys
import time
import urllib.request

ID = re.compile(r"[a-z0-9][a-z0-9-]{0,47}\Z")
TEST = re.compile(r"[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)+\Z")
QUEUE = re.compile(r"[a-z][a-z0-9]*(?:-[a-z0-9]+)*\Z")
DATA = re.compile(r"src/(?:main|generated)/resources/data/")


def git(cwd, *args, check=True):
    return subprocess.run(["git", *args], cwd=cwd, check=check,
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE)


def g(cwd, *args):
    return git(cwd, *args).stdout.decode().strip()


def changes(cwd):
    raw = git(cwd, "status", "--porcelain=v1", "-z", "--untracked-files=all", "--no-renames").stdout
    return [(os.fsdecode(x[:2]), os.fsdecode(x[3:])) for x in raw.split(b"\0") if x]


def stop_group(p):
    for sig, delay in [(signal.SIGTERM, 1), (signal.SIGKILL, 0)]:
        try:
            os.killpg(p.pid, sig)
        except ProcessLookupError:
            return
        if delay:
            time.sleep(delay)


def timed(cmd, cwd, env, logfile, seconds):
    if seconds <= 0:
        return 124
    with logfile.open("ab") as out:
        out.write(("\n$ " + shlex.join(cmd[:12]) + " [see task-prompt.txt for prompt]\n").encode())
        out.flush()
        p = subprocess.Popen(cmd, cwd=cwd, env=env, stdout=out, stderr=subprocess.STDOUT,
                             stdin=subprocess.DEVNULL, start_new_session=True)
        try:
            return p.wait(timeout=max(1, seconds))
        except subprocess.TimeoutExpired:
            out.write(b"\nRUNNER: task deadline exceeded\n")
            return 124
        finally:
            stop_group(p)
            p.wait()


# Deliberately restrictive: literal file paths only. No general asset paths,
# binary files, client/renderer/model code, build scripts or asset generators.
# Localization is the sole exception under assets/ (JSON language strings).
VISUAL = re.compile(r"(?:render|texture|sprite|icon|model|mesh|geometry|shader|animation|particle|screen|client|cad|asset|sound|gui|visual)", re.I)


def nonvisual_path(path):
    if not isinstance(path, str) or not re.fullmatch(r"[A-Za-z0-9_./$-]+", path):
        return False
    parts = path.split("/")
    if any(part in ("", ".", "..") for part in parts):
        return False
    if re.fullmatch(r"src/(?:main|generated)/resources/assets/eln/lang/[a-z_]+\.json", path):
        return True
    if re.fullmatch(r"src/(?:main|generated)/resources/data/[a-z0-9_]+/(?:recipe|recipes|tags|loot_table|loot_tables|worldgen|advancement|advancements)/[A-Za-z0-9_./-]+\.json", path):
        return True
    if re.fullmatch(r"docs/nuclear/[A-Za-z0-9_.-]+\.md", path):
        return Path(path).name not in {"ARCHITECTURE.md", "API.md", "ASSETS.md", "TEST_PLAN.md", "PROGRESS.md"}
    if re.fullmatch(r"src/(?:main|test)/(?:java|kotlin)/[A-Za-z0-9_/$.-]+\.(?:java|kt)", path):
        return not any(VISUAL.search(part) for part in parts[3:])
    return False


def validate_queue(obj):
    if not isinstance(obj, dict) or obj.get("version") != 2 or not isinstance(obj.get("tasks"), list):
        raise ValueError("Queue must contain version: 2 and a tasks array")
    if not 1 <= len(obj["tasks"]) <= 40:
        raise ValueError("Queue must contain 1–40 tasks")
    seen = set()
    for t in obj["tasks"]:
        if not isinstance(t, dict):
            raise ValueError("Task must be an object")
        ident = t.get("id", "")
        if not isinstance(ident, str) or not ID.fullmatch(ident) or ident in seen:
            raise ValueError(f"Invalid/duplicate task id: {ident}")
        for key, limit in [("title", 200), ("prompt", 12000)]:
            if not isinstance(t.get(key), str) or not 0 < len(t[key]) <= limit:
                raise ValueError(f"{ident}: invalid {key}")
        paths = t.get("allowed_paths")
        if not isinstance(paths, list) or not 1 <= len(paths) <= 30:
            raise ValueError(f"{ident}: requires 1–30 exact nonvisual allowed_paths")
        for path in paths:
            if not nonvisual_path(path):
                raise ValueError(f"{ident}: forbidden or non-exact path {path}")
        deps = t.get("depends_on", [])
        if not isinstance(deps, list) or any(not isinstance(d, str) or d not in seen for d in deps):
            raise ValueError(f"{ident}: dependencies must precede this task")
        tests = t.get("unit_tests", [])
        if not isinstance(tests, list) or len(tests) > 5 or any(not isinstance(x, str) or not TEST.fullmatch(x) for x in tests):
            raise ValueError(f"{ident}: unit_tests must be 0–5 exact qualified names, no wildcards")
        games = t.get("game_tests", [])
        if (not isinstance(games, list) or len(games) > 8
                or any(not isinstance(x, str) or not ID.fullmatch(x.replace("_", "-")) for x in games)
                or len(games) != len(set(games))):
            raise ValueError(f"{ident}: game_tests must be 0–8 literal GameTest IDs")
        if "assertion_case" in t and t["assertion_case"] not in games:
            raise ValueError(f"{ident}: assertion_case must name a selected GameTest")
        mins = t.get("minutes", 35)
        if type(mins) is not int or not 5 <= mins <= 50:
            raise ValueError(f"{ident}: minutes must be 5–50")
        seen.add(ident)
    return obj["tasks"]


def game_cases(task):
    cases = list(task.get("game_tests", []))
    if any(DATA.match(path) for path in task["allowed_paths"]) and "recipes_no_two_alike" not in cases:
        cases.append("recipes_no_two_alike")
    return cases


def verify_game_log(logfile, task):
    passed = set()
    assertion_seen = False
    marker = "qwen " + task["id"]
    with logfile.open(errors="replace") as log:
        for line in log:
            if re.search(r"(?:Failed to parse|Errors in element) eln:nuclear_", line):
                raise ValueError("Dedicated server rejected a nuclear data resource")
            match = re.search(r"\[([a-z0-9_-]+)\] PASS (.+)", line)
            if match is None:
                continue
            case, check = match.groups()
            passed.add(case)
            if case == task.get("assertion_case") and check.split(":", 1)[0].rstrip() == marker:
                assertion_seen = True
    missing = set(game_cases(task)) - passed
    if missing:
        raise ValueError(f"Dedicated GameTest cases produced no passing checks: {sorted(missing)}")
    if task.get("assertion_case") and not assertion_seen:
        raise ValueError(f"Dedicated GameTest did not pass the task's '{marker}' acceptance check")


def dependency_tasks(task, by_id):
    required = set()
    pending = list(task.get("depends_on", []))
    while pending:
        ident = pending.pop()
        if ident not in required:
            required.add(ident)
            pending.extend(by_id[ident].get("depends_on", []))
    return [ident for ident in by_id if ident in required]


def ollama_json(endpoint, route, data=None, timeout=10):
    request = urllib.request.Request(endpoint + route,
                                     data=json.dumps(data).encode() if data is not None else None,
                                     headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return json.load(response)


def verify_backend(endpoint, model, context):
    models = ollama_json(endpoint, "/api/tags").get("models", [])
    if not any(model in (m.get("name"), m.get("model")) for m in models):
        raise ValueError(f"Model {model} not listed at {endpoint}")
    reply = ollama_json(endpoint, "/v1/responses",
                        {"model": model, "input": "Reply READY.", "max_output_tokens": 16}, timeout=120)
    if not reply.get("output"):
        raise ValueError(f"Ollama Responses returned no output for {model}")
    loaded = ollama_json(endpoint, "/api/ps").get("models", [])
    actual = next((m.get("context_length") for m in loaded if model in (m.get("name"), m.get("model"))), None)
    if not isinstance(actual, int) or actual < context:
        raise ValueError(f"Ollama loaded {model} with context {actual}, requested {context}")
    print(f"Ollama Responses context: {actual} tokens", flush=True)


def verify_changes(cwd, before, branch, task):
    if g(cwd, "rev-parse", "HEAD") != before or g(cwd, "branch", "--show-current") != branch:
        raise ValueError("Agent changed Git HEAD/branch; manual review required")
    paths = []
    for status, path in changes(cwd):
        if "D" in status or "U" in status or status in ("AA", "DD"):
            raise ValueError(f"Deletion or conflicted path: {path}")
        if not nonvisual_path(path) or path not in task["allowed_paths"]:
            raise ValueError(f"Out-of-scope path: {path}")
        if Path(cwd, path).is_symlink() or not Path(cwd, path).is_file():
            raise ValueError(f"Unexpected file type: {path}")
        if Path(cwd, path).stat().st_size > 10 * 1024 * 1024:
            raise ValueError(f"Unexpectedly large file: {path}")
        paths.append(path)
    if len(paths) > 60:
        raise ValueError("More than 60 changed files: review manually")
    git(cwd, "diff", "--check")
    git(cwd, "diff", "--cached", "--check")
    return paths


def task_prompt(task):
    acceptance = ""
    if task.get("assertion_case"):
        acceptance = (f"In GameTest {task['assertion_case']}, label at least one new substantive "
                      f"ctx.check exactly \"qwen {task['id']}\". Its condition must test the new "
                      "behavior, and each other acceptance requirement also needs assertions.\n")
    return f'''You are the LOCAL Qwen model working on a fictional Minecraft Electrical Age expansion.
ONE task only: {task['id']} — {task['title']}
{task['prompt']}
{acceptance}

STRICT GUARDRAILS:
- Read AGENTS.md and docs/nuclear/ARCHITECTURE.md, API.md, PROGRESS.md, TEST_PLAN.md and ASSETS.md if present. Read only relevant sections and exact source files; use rg and sed bounded excerpts (max 200 lines per read), no repo-wide dumps. Never ingest full logs, generated asset trees, binary data, or the whole Git history. Use a compact plan, avoid repeated reading, stop at scope boundary.
- Only edit the exact nonvisual file paths: {json.dumps(task['allowed_paths'])}. All edits must be additive or focused modifications, no deletions. No registry renumbering, solver, shared core, Gradle/build config, or unrelated fixes. If missing architecture, stop and explain the blocker; do not fabricate APIs or add a placeholder as a finished feature.
- ZERO graphical work: do not create, copy, edit or generate textures, icons, sprites, 3D models, model JSON, CAD, rendering code, GUI layouts, animations, visual placeholders or asset generators. Do not invoke datagen if it writes visual files. Translation strings, recipes and worldgen JSON are allowed only at listed exact paths. Missing visuals are Terra backlog items, not a reason to create a placeholder. Never modify shared architecture or GUI code to compensate for missing assets.
- All nuclear content is abstract fictional gameplay: no real-world enrichment/process parameters, real operating thresholds or accident calculations. No external research needed.
- Do not fetch, push, commit, reset, merge, rebase, switch branch, stash, touch other worktrees or start background processes. The runner handles Git, validation and builds. Never request hosted models or change provider/config. No full regression, no client launch, no Gradle builds: the runner performs a separate offline :jar and optional focused unit tests. Use no network tools. Do not edit test expectations just to pass. Do not write logs or progress docs unless allowed by this task.
- You have at most {task.get('minutes',35)} minutes of model execution. If not done, stop with a clear summary. Do not claim visual inspection if image input is unavailable. Return a short summary: files changed, acceptance criteria satisfied or not, what remains. Do not commit.
'''


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--repo", default="~/projects/electrical-age-port/ElectricalAge-nuclear")
    ap.add_argument("--base", required=True, help="Explicit reviewed Git ref or SHA; never auto-fetches")
    ap.add_argument("--phase", required=True, help="Committed queue suffix, e.g. a, b or d-tests")
    ap.add_argument("--hours", type=float, default=10)
    ap.add_argument("--limit", type=int, default=10)
    ap.add_argument("--context", type=int, default=65536)
    ap.add_argument("--compact", type=int, default=48000)
    ap.add_argument("--profile", default="local")
    ap.add_argument("--provider", default="lan-ollama")
    ap.add_argument("--model", default="qwen3.8:27b")
    ap.add_argument("--ollama-url", default="http://192.168.1.217:11434")
    ap.add_argument("--catalog", help="Optional existing Codex model catalog JSON, matching context window")
    ap.add_argument("--gradle-home", default="~/.gradle-eln-nuclear-qwen")
    ap.add_argument("--check-minutes", type=int, default=20, help="Combined Gradle budget per task")
    ap.add_argument("--no-merge", action="store_true", help="Keep candidates on individual task branches")
    ap.add_argument("--only", nargs="+", help="Only selected task IDs, in manifest order")
    ap.add_argument("--assume-done", nargs="*", default=[], help="Previously reviewed dependencies already integrated in --base")
    ap.add_argument("--dry-run", action="store_true", help="Validate and display committed queue; no worktrees or model calls")
    a = ap.parse_args()
    if not (0 < a.hours <= 24 and 1 <= a.limit <= 40 and 16384 <= a.context <= 131072
            and 8192 <= a.compact < a.context - 4096 and 5 <= a.check_minutes <= 60):
        ap.error("Invalid time/context/limit settings")
    if len(a.phase) > 32 or not QUEUE.fullmatch(a.phase):
        ap.error("Queue suffix must be lowercase letters/digits with optional single hyphens")
    if not ID.fullmatch(a.provider) or a.provider in {"openai", "openai-chatgpt"}:
        ap.error("Expected a local model provider ID")
    repo = Path(a.repo).expanduser().resolve()
    base = g(repo, "rev-parse", "--verify", a.base + "^{commit}")
    queue_path = f"docs/nuclear/qwen-queue-{a.phase}.json"
    tasks = validate_queue(json.loads(g(repo, "show", f"{base}:{queue_path}")))
    by_id = {t["id"]: t for t in tasks}
    ids = set(by_id)
    selected = set(a.only or ids)
    done = set(a.assume_done)
    if not selected <= ids or not done <= ids or (a.only and done & selected):
        ap.error("Unknown task ID or selected task also marked done")
    catalog = None
    if a.catalog:
        catalog = Path(a.catalog).expanduser().resolve()
        if not catalog.is_file():
            raise ValueError("Catalog file missing")
        entries = json.loads(catalog.read_text()).get("models", [])
        if not any(m.get("slug") == a.model and m.get("context_window") == a.context for m in entries):
            raise ValueError("Catalog has no matching model and context window")
    print(f"Base: {base}\nQueue: {queue_path}\nLocal provider: {a.provider} / {a.model}")
    print("Candidates: " + ("independent task branches" if a.no_merge else "local review branch"))
    for t in tasks:
        if t["id"] in selected and t["id"] not in done:
            print(f"  {t['id']}: {t['title']} [{t.get('minutes',35)} min + checks] deps={t.get('depends_on',[])}")
            print(f"    allowed: {t['allowed_paths']}; unit tests: {t.get('unit_tests', [])}; GameTests: {game_cases(t)}")
    if a.dry_run:
        return 0
    git(repo, "var", "GIT_AUTHOR_IDENT")
    git(repo, "var", "GIT_COMMITTER_IDENT")
    env = os.environ.copy()
    for jdk in ("JDK21", "JDK25"):
        if not env.get(jdk) or not Path(env[jdk], "bin", "java").is_file():
            raise ValueError(f"Set {jdk} to the correct installed JDK home first")
    env["JAVA_HOME"] = env["JDK25"]
    env["PATH"] = str(Path(env["JAVA_HOME"], "bin")) + os.pathsep + env.get("PATH", "")
    env["GRADLE_USER_HOME"] = str(Path(a.gradle_home).expanduser().resolve())
    Path(env["GRADLE_USER_HOME"]).mkdir(parents=True, exist_ok=True)
    endpoint = a.ollama_url.rstrip("/")
    cmd = ["codex", "--profile", a.profile, "-m", a.model,
           "-c", "model_provider=" + json.dumps(a.provider),
           "-c", f"model_providers.{a.provider}.base_url=" + json.dumps(endpoint + "/v1/"),
           "-c", f"model_context_window={a.context}",
           "-c", f"model_auto_compact_token_limit={a.compact}",
           "-c", 'approval_policy="never"',
           "-c", 'web_search="disabled"',
           "--disable", "apps", "--disable", "plugins", "--disable", "multi_agent",
           "--disable", "multi_agent_v2"]
    if catalog:
        cmd += ["-c", "model_catalog_json=" + json.dumps(str(catalog))]
    cmd += ["exec", "--sandbox", "workspace-write"]
    state = Path.home() / ".local/state/eln-nuclear-qwen"
    state.mkdir(parents=True, exist_ok=True)
    with (state / "runner.lock").open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            raise ValueError("Another nuclear Qwen runner is active")
        deadline = time.monotonic() + a.hours * 3600
        verify_backend(endpoint, a.model, a.context)
        stamp = dt.datetime.now().strftime("%Y%m%d-%H%M%S") + f"-{os.getpid()}"
        root = repo.parent / "ElectricalAge-nuclear-qwen-runs" / f"{a.phase}-{stamp}"
        root.mkdir(parents=True, exist_ok=False)
        queue = root / "queue"
        qbranch = f"local/nuclear-qwen/{a.phase}-{stamp}"
        if not a.no_merge:
            git(repo, "worktree", "add", "-b", qbranch, str(queue), base)
            (root / "branch.txt").write_text(qbranch + "\n")
            print(f"Queue branch: {qbranch}", flush=True)
        print(f"Logs: {root}", flush=True)
        (root / "queue.json").write_text(json.dumps(tasks, indent=2))
        attempts = 0
        results = []
        candidates = {}

        def record(ident, status, detail, **fields):
            line = {"id": ident, "status": status, "detail": detail, **fields}
            results.append(line)
            print(f"{ident}: {status} — {detail}", flush=True)
            with (root / "results.jsonl").open("a") as f:
                f.write(json.dumps(line) + "\n")

        for t in tasks:
            ident = t["id"]
            if ident not in selected or ident in done:
                continue
            if not set(t.get("depends_on", [])) <= done:
                record(ident, "blocked", "Dependency not successfully integrated")
                continue
            needed = (t.get("minutes",35) + a.check_minutes + 5) * 60
            if attempts >= a.limit or deadline - time.monotonic() < needed:
                record(ident, "deferred", "Run budget or task limit reached")
                continue
            if not a.no_merge and changes(queue):
                raise ValueError("Queue worktree unexpectedly dirty; stopping")
            attempts += 1
            w = root / f"task-{ident}"
            b = f"local/nuclear-qwen/tasks/{a.phase}-{stamp}-{ident}"
            try:
                if a.no_merge:
                    direct = [candidates[d] for d in t.get("depends_on", []) if d in candidates]
                    start = direct[0] if len(direct) == 1 else base
                    git(repo, "worktree", "add", "-b", b, str(w), start)
                    if len(direct) > 1:
                        deps = [candidates[d] for d in dependency_tasks(t, by_id) if d in candidates]
                        git(w, "cherry-pick", *deps)
                else:
                    git(repo, "worktree", "add", "-b", b, str(w), g(queue, "rev-parse", "HEAD"))
                before = g(w, "rev-parse", "HEAD")
                prompt = task_prompt(t)
                (root / f"{ident}-task-prompt.txt").write_text(prompt)
                print(f"Starting {ident} in {w}", flush=True)
                rc = timed(cmd + [prompt], w, env, root / f"{ident}-codex.log",
                           min(t.get("minutes", 35) * 60, deadline - time.monotonic()))
                if rc:
                    raise ValueError(f"Codex exit {rc}; preserved task worktree")
                paths = verify_changes(w, before, b, t)
                if not paths:
                    raise ValueError("No tracked/untracked source changes; not marked complete")
                # Offline check outside the model sandbox. Runs code from the task: review repo/trust first.
                check = ["./gradlew", ":jar", "--offline", "--no-daemon", "--max-workers=2"]
                if t.get("unit_tests"):
                    check.append(":test")
                    for name in t["unit_tests"]:
                        check += ["--tests", name]
                check_deadline = min(deadline, time.monotonic() + a.check_minutes * 60)
                rc = timed(check, w, env, root / f"{ident}-check.log", check_deadline - time.monotonic())
                if rc:
                    raise ValueError(f"Offline Gradle check exit {rc}; preserved task worktree")
                cases = game_cases(t)
                if cases:
                    init = w / "build" / "qwen-gametest-init.gradle"
                    init.parent.mkdir(parents=True, exist_ok=True)
                    init.write_text("gradle.beforeProject { p -> if (p.path == ':') p.pluginManager.withPlugin('net.neoforged.moddev') { p.neoForge.runs.configureEach { if (name == 'gameTestServer') gameDirectory.set(new File(p.projectDir, 'build/qwen-gametest')) } } }\n")
                    logfile = root / f"{ident}-gametest.log"
                    gamecheck = ["./gradlew", "--offline", "--no-daemon", "--max-workers=2", "-I", str(init), "runGameTestServer", "-PelnGameTests=" + ",".join(cases)]
                    rc = timed(gamecheck, w, env, logfile, check_deadline - time.monotonic())
                    if rc:
                        raise ValueError(f"Dedicated GameTest check exit {rc}; preserved task worktree")
                    verify_game_log(logfile, t)
                paths = verify_changes(w, before, b, t)
                if not paths:
                    raise ValueError("No remaining changes after build")
                git(w, "add", "--", *paths)
                git(w, "diff", "--cached", "--check")
                git(w, "commit", "-m", f"Nuclear Qwen: {ident}")
                if changes(w):
                    raise ValueError("Task worktree dirty after commit; not integrated")
                sha = g(w, "rev-parse", "HEAD")
                if not a.no_merge:
                    git(queue, "merge", "--ff-only", sha)
                candidates[ident] = sha
                done.add(ident)
                record(ident, "candidate-passed", sha + " (requires human/hosted review)", branch=b, commit=sha)
                # Keep worktrees for inspection; user may remove them manually after review.
            except (ValueError, subprocess.CalledProcessError, OSError) as exc:
                detail = str(exc)
                if isinstance(exc, subprocess.CalledProcessError):
                    detail += " " + exc.stderr.decode(errors="replace")[-1000:]
                record(ident, "failed", detail + f"; inspect {w}")
        if not a.no_merge:
            print(f"\nReview candidate branch: {qbranch}\nFinal HEAD: {g(queue,'rev-parse','HEAD')}", flush=True)
        print(f"\nResults: {root / 'results.jsonl'}", flush=True)
        return 0 if all(r["status"] == "candidate-passed" for r in results) and results else 2


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, OSError, subprocess.CalledProcessError, json.JSONDecodeError) as exc:
        print(f"STOP: {exc}", file=sys.stderr)
        if isinstance(exc, subprocess.CalledProcessError):
            print(exc.stderr.decode(errors="replace")[-1500:], file=sys.stderr)
        sys.exit(1)
