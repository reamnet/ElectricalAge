"""Deterministic runner tests using disposable Git worktrees and mocked subprocess gates."""

import contextlib
import importlib.util
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch


spec = importlib.util.spec_from_file_location("nuclear_runner", Path(__file__).with_name("run-qwen-verified.py"))
runner = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = runner
spec.loader.exec_module(runner)

TRACKED = "src/main/java/mods/eln/nuclear/Sample.java"
ADDED = "src/test/java/mods/eln/nuclear/SampleTest.java"
FORBIDDEN = "docs/nuclear/API.md"


class RunnerTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.repo = self.root / "repo"
        self.repo.mkdir()
        runner.git(self.repo, "init", "-b", "original")
        runner.git(self.repo, "config", "user.email", "runner-test@example.invalid")
        runner.git(self.repo, "config", "user.name", "Runner Test")
        self.write(self.repo, TRACKED, "class Sample {}\n")
        self.write(self.repo, FORBIDDEN, "base\n")
        self.write(self.repo, ".gitignore", "/build/\n")
        runner.git(self.repo, "add", ".")
        runner.git(self.repo, "commit", "-m", "Implementation base")
        self.base = runner.g(self.repo, "rev-parse", "HEAD")
        self.task = {
            "id": "test-sample", "title": "Check sample", "prompt": "Use the checked test API.",
            "base_commit": self.base, "allowed_paths": [TRACKED, ADDED],
            "minutes": 5, "unit_tests": ["mods.eln.nuclear.SampleTest"],
            "game_tests": ["nuclear_fixture"], "assertion_case": "nuclear_fixture",
        }
        self.write(self.repo, "docs/nuclear/qwen-queue-fixture.json", json.dumps({"version": 2, "tasks": [self.task]}))
        runner.git(self.repo, "add", ".")
        runner.git(self.repo, "commit", "-m", "Queue manifest")
        self.manifest = runner.g(self.repo, "rev-parse", "HEAD")
        self.write(self.root, "jdk/bin/java", "")
        self.clock = 0
        self.calls = []
        self.mode = "compiler"
        self.original_model_time = 200

    @staticmethod
    def write(root, path, text):
        target = root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text)

    def launch(self, command, worktree, env, logfile, seconds):
        recovery = worktree.name.endswith("-recovery")
        self.calls.append((logfile.name, seconds, command))
        logfile.write_text("mock command\n")
        if command[0] == "codex":
            if not recovery:
                self.write(worktree, TRACKED, "class Sample { int staged; }\n")
                runner.git(worktree, "add", TRACKED)
                self.write(worktree, TRACKED, "class Sample { int working; }\n")
                self.write(worktree, ADDED, "class SampleTest { int original; }\n")
                if self.mode == "scope":
                    self.write(worktree, FORBIDDEN, "unauthorized\n")
                if self.mode == "ignored-scope":
                    self.write(worktree, "build/generated/extra.java", "unauthorized\n")
                self.clock += self.original_model_time
                return 124 if self.mode == "model-timeout" else 0
            self.assertEqual("class Sample { int working; }\n", (worktree / TRACKED).read_text())
            self.assertEqual("class SampleTest { int original; }\n", (worktree / ADDED).read_text())
            self.assertIn("Use the checked test API.", command[-1])
            self.assertIn("+class SampleTest { int original; }", command[-1])
            if self.mode == "junit":
                self.assertIn("AssertionFailedError at SampleTest.java:12", command[-1])
            else:
                self.assertIn("Sample.java:5: error: cannot find symbol", command[-1])
                self.assertIn("symbol: method missing()", command[-1])
            self.assertIn('sandbox_workspace_write.network_access=false', command)
            self.assertIn("model_context_window=65536", command)
            self.write(worktree, TRACKED, "class Sample { int recovered; }\n")
            if self.mode == "recovery-scope":
                self.write(worktree, FORBIDDEN, "unauthorized recovery\n")
            self.clock += 40
            return 0
        self.assertIn("--offline", command)
        self.assertIn("--max-workers=2", command)
        if "runGameTestServer" in command:
            self.assertIn("-PelnGameTests=nuclear_fixture", command)
            self.clock += 5
            logfile.write_text("[nuclear_fixture] PASS qwen test-sample: exact check\n")
            return 0
        self.assertIn(":jar", command)
        self.assertIn(":test", command)
        self.assertIn("mods.eln.nuclear.SampleTest", command)
        self.clock += 60
        if not recovery:
            if self.mode == "dependency":
                logfile.write_text("Could not resolve example:missing:1\n> Task :compileJava FAILED\n")
                return 1
            if self.mode == "junit":
                logfile.write_text("org.opentest4j.AssertionFailedError at SampleTest.java:12\n")
                return 1
            if self.mode == "check-timeout":
                self.clock += 240
                return 124
            logfile.write_text("Sample.java:5: error: cannot find symbol\n    symbol: method missing()\n")
            return 1
        if self.mode == "double-failure":
            logfile.write_text("Sample.java:7: error: incompatible types\n")
            return 1
        return 0

    def run_queue(self, recover=True):
        argv = ["runner", "--repo", str(self.repo), "--base", self.manifest, "--phase", "fixture",
                "--hours", "1", "--check-minutes", "5"]
        if recover:
            argv.append("--recover")
        jdk = str(self.root / "jdk")
        with (patch.object(sys, "argv", argv), patch.object(Path, "home", return_value=self.root),
              patch.dict(runner.os.environ, {"JDK21": jdk, "JDK25": jdk}),
              patch.object(runner, "verify_backend") as preflight, patch.object(runner, "timed", side_effect=self.launch),
              patch.object(runner.time, "monotonic", side_effect=lambda: self.clock),
              contextlib.redirect_stdout(io.StringIO())):
            rc = runner.main()
        preflight.assert_called_once()
        output, = (self.root / "ElectricalAge-nuclear-qwen-runs").iterdir()
        result = json.loads((output / "results.jsonl").read_text())
        self.assertEqual(self.manifest, runner.g(self.repo, "rev-parse", "HEAD"))
        self.assertEqual([], runner.changes(self.repo))
        return rc, result, output

    def test_recovery_preserves_index_and_untracked_file_and_reruns_gates(self):
        rc, result, output = self.run_queue()
        self.assertEqual(0, rc)
        self.assertEqual("candidate-passed", result["status"])
        self.assertTrue(result["recovered"])
        original, recovery = result["attempts"]
        self.assertEqual("compiler", original["classification"])
        self.assertEqual("passed", recovery["status"])
        self.assertEqual(self.base, original["base"])
        self.assertEqual(self.base, recovery["base"])
        first = Path(original["worktree"])
        self.assertEqual(self.base, runner.g(first, "rev-parse", "HEAD"))
        self.assertEqual("class Sample { int staged; }", runner.g(first, "show", f":{TRACKED}"))
        self.assertEqual("class Sample { int working; }\n", (first / TRACKED).read_text())
        self.assertEqual("class SampleTest { int original; }\n", (first / ADDED).read_text())
        self.assertEqual("class Sample { int recovered; }", runner.g(self.repo, "show", f"{result['commit']}:{TRACKED}"))
        self.assertEqual(len(result["attempts"]), len((output / "attempts.jsonl").read_text().splitlines()))
        self.assertEqual([300, 300, 100, 240, 180], [seconds for _, seconds, _ in self.calls])
        self.assertEqual("test-sample-recovery-gametest.log", self.calls[-1][0])

    def test_recovery_is_opt_in(self):
        rc, result, _ = self.run_queue(recover=False)
        self.assertEqual(2, rc)
        self.assertEqual("compiler", result["classification"])
        self.assertEqual(1, len(result["attempts"]))

    def test_junit_failure_still_runs_the_dedicated_gate_before_recovery(self):
        self.mode = "junit"
        rc, result, _ = self.run_queue()
        self.assertEqual(0, rc)
        original, recovery = result["attempts"]
        self.assertEqual("junit", original["classification"])
        self.assertEqual("test-sample-gametest.log", original["logs"]["gametest"])
        self.assertEqual("test-sample-recovery-gametest.log", recovery["logs"]["gametest"])
        self.assertEqual([300, 300, 240, 100, 235, 175], [seconds for _, seconds, _ in self.calls])

    def test_an_eligible_recovery_failure_goes_to_hosted_review(self):
        self.mode = "double-failure"
        rc, result, output = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("compiler", result["classification"])
        self.assertIn("hosted review required", result["detail"])
        self.assertEqual(2, len(result["attempts"]))
        self.assertIn("Sample.java:7: error: incompatible types",
                      (output / result["attempts"][1]["diagnostics"]).read_text())

    def test_dependency_failure_is_not_recovered(self):
        self.mode = "dependency"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("dependency", result["classification"])
        self.assertEqual(1, len(result["attempts"]))

    def test_scope_violation_prevents_checks_and_recovery(self):
        self.mode = "scope"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("scope", result["classification"])
        self.assertEqual(1, len(self.calls))
        worktree = Path(result["attempts"][0]["worktree"])
        self.assertEqual("unauthorized\n", (worktree / FORBIDDEN).read_text())

    def test_recovery_scope_violation_preserves_both_attempts_and_stops(self):
        self.mode = "recovery-scope"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("scope", result["classification"])
        self.assertEqual(3, len(self.calls))
        original, recovery = result["attempts"]
        self.assertEqual("compiler", original["classification"])
        self.assertEqual("scope", recovery["classification"])
        self.assertEqual("base\n", (Path(original["worktree"]) / FORBIDDEN).read_text())
        self.assertEqual("unauthorized recovery\n", (Path(recovery["worktree"]) / FORBIDDEN).read_text())

    def test_ignored_model_artifact_cannot_enter_validation(self):
        self.mode = "ignored-scope"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("scope", result["classification"])
        self.assertEqual(1, len(self.calls))
        self.assertIn("build/generated/extra.java", result["detail"])

    def test_model_deadline_is_reported_without_checks_or_recovery(self):
        self.mode = "model-timeout"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("timeout", result["classification"])
        self.assertEqual(1, len(self.calls))

    def test_validation_deadline_is_reported_without_recovery(self):
        self.mode = "check-timeout"
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("timeout", result["classification"])
        self.assertEqual(2, len(self.calls))

    def test_eligible_failure_cannot_reset_spent_model_time(self):
        self.original_model_time = 295
        rc, result, _ = self.run_queue()
        self.assertEqual(2, rc)
        self.assertEqual("compiler", result["classification"])
        self.assertIn("Insufficient", result["recovery_deferred"])
        self.assertEqual(1, len(result["attempts"]))

    def test_diagnostics_classify_assertions_and_infrastructure(self):
        log = self.root / "gate.log"
        for gate, message, expected in (
            ("Gradle", "org.opentest4j.AssertionFailedError at SampleTest.java:30", "junit"),
            ("Dedicated GameTest", "[eln/]: [nuclear_fixture] FAIL exact check", "gametest"),
            ("Dedicated GameTest", "java.lang.OutOfMemoryError: Java heap space", "infrastructure"),
            ("Dedicated GameTest", "game exited before reporting results", "infrastructure"),
        ):
            with self.subTest(gate=gate, expected=expected):
                log.write_text(message)
                failure = runner.gate_failure(log, gate, 1)
                self.assertEqual(expected, failure.classification)
                if expected != "infrastructure" or "OutOfMemoryError" in message:
                    self.assertIn(message, failure.diagnostics)

    def test_queue_budget_caps_every_subprocess_and_counts_elapsed_time(self):
        budget = runner.TaskBudget(deadline=100, model=300, checks=300)
        with patch.object(runner.time, "monotonic", side_effect=lambda: self.clock):
            self.assertEqual(100, budget.available("model"))
            self.clock = 90
            self.assertEqual(10, budget.available("checks"))
            self.clock = 101
            self.assertEqual(0, budget.available("model"))

    def test_inference_origin_must_be_on_the_lan_or_loopback(self):
        self.assertEqual("http://192.168.1.217:11434", runner.local_endpoint("http://192.168.1.217:11434/"))
        self.assertEqual("http://localhost:11434", runner.local_endpoint("http://localhost:11434"))
        with self.assertRaises(ValueError):
            runner.local_endpoint("https://8.8.8.8")


if __name__ == "__main__":
    unittest.main()
