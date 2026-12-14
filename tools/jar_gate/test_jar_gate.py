"""Tests for the jar gate: fake passwords, fake jars, a mocked mailer and owner check. Nothing is sent anywhere.

Run: python3 -I -m unittest discover -s tools/jar_gate -p 'test_*.py'   (from the repository root)
"""
import os
import subprocess
import sys
import tempfile
import threading
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import jar_gate as jg  # noqa: E402

P1 = "fake #1 é✓ Pass"  # (spaces and Unicode on purpose)
P2 = "fake-2-π€-word"


class Clock:
    def __init__(self):
        self.t = 1_000_000.0

    def __call__(self):
        return self.t

    def step(self, s=jg.MIN_SECONDS_BETWEEN_ATTEMPTS):
        self.t += s


class Mail:
    def __init__(self, ok=True):
        self.ok = ok
        self.sent = []

    def send(self, subject, body):
        self.sent.append((subject, body))
        return self.ok


class Owner:
    def __init__(self, ok):
        self.ok = ok

    def verify(self):
        return self.ok


def code_in(mail):
    body = mail.sent[-1][1]
    return body.split("): ", 1)[1].split("\n", 1)[0]


class GateTests(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.mkdtemp()
        self.path = os.path.join(self.dir, "state.json")
        self.clock = Clock()
        self.mail = Mail()
        self.gate = jg.Gate(jg.FileStateStore(self.path), self.mail, Owner(True), now=self.clock)
        self.emergency = self.gate.configure(P1, P2)

    def attempt(self, a, b, gate=None):
        self.clock.step()
        return (gate or self.gate).request(a, b).status

    def lock(self):
        for _ in range(3):
            self.attempt(P1, "wrong")
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)

    def test_correct_pair(self):
        self.assertEqual(self.attempt(P1, P2), jg.GRANTED)

    def test_exact_match_only(self):
        for a, b in [(P1.upper(), P2), (P1 + " ", P2), (P1, P2.replace("π", "p")), (P2, P1)]:
            self.gate.configure(P1, P2)
            self.assertEqual(self.attempt(a, b), jg.DENIED)

    def test_either_wrong_gives_the_same_answer(self):
        self.assertEqual(self.attempt("x", P2), jg.DENIED)
        self.assertEqual(self.attempt(P1, "x"), jg.DENIED)

    def test_success_resets_the_count(self):
        self.attempt("x", "y")
        self.attempt("x", "y")
        self.assertEqual(self.attempt(P1, P2), jg.GRANTED)
        self.assertEqual(self.attempt("x", "y"), jg.DENIED)
        self.assertEqual(self.attempt("x", "y"), jg.DENIED)
        self.assertEqual(self.gate.status(), "OPEN")

    def test_third_failure_locks_and_alerts_once(self):
        self.assertEqual(self.attempt("x", P2), jg.DENIED)
        self.assertEqual(self.attempt(P1, "x"), jg.DENIED)
        self.assertEqual(self.attempt("x", "x"), jg.LOCKDOWN)
        self.assertEqual(len(self.mail.sent), 1)
        self.assertEqual(self.gate.alert_status(), "sent")
        for _ in range(5):
            self.assertEqual(self.attempt("x", "x"), jg.LOCKDOWN)
        self.assertEqual(len(self.mail.sent), 1, "one alert per lockdown")

    def test_alert_never_contains_passwords(self):
        self.attempt(P1, "guess-one")
        self.attempt("guess-two", P2)
        self.attempt("guess-3", "guess-4")
        body = self.mail.sent[0][1]
        for s in (P1, P2, "guess-one", "guess-two", "guess-3", "guess-4"):
            self.assertNotIn(s, body)

    def test_right_passwords_during_lockdown(self):
        self.lock()
        self.assertEqual(self.attempt(P1, P2), jg.LOCKDOWN)
        r, path = self.gate.release(P1, P2, "x.jar.age")
        self.assertEqual((r.status, path), (jg.LOCKDOWN, None))

    def test_rate_limit_counts_nothing(self):
        self.clock.step()
        self.assertEqual(self.gate.request("x", "y").status, jg.DENIED)
        self.assertEqual(self.gate.request("x", "y").status, jg.RATE_LIMITED)
        self.assertEqual(self.gate.request(P1, P2).status, jg.RATE_LIMITED)

    def test_simultaneous_attempts(self):
        old = jg.MIN_SECONDS_BETWEEN_ATTEMPTS
        jg.MIN_SECONDS_BETWEEN_ATTEMPTS = 0
        try:
            out = []
            threads = [threading.Thread(target=lambda: out.append(self.gate.request("x", "y").status)) for _ in range(12)]
            [t.start() for t in threads]
            [t.join() for t in threads]
        finally:
            jg.MIN_SECONDS_BETWEEN_ATTEMPTS = old
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)
        self.assertEqual(out.count(jg.DENIED), 2)
        self.assertEqual(len(self.mail.sent), 1, "exactly one lockdown, one alert")

    def test_simultaneous_processes(self):
        old = jg.MIN_SECONDS_BETWEEN_ATTEMPTS
        script = ("import sys; sys.path.insert(0, %r); import jar_gate as jg; jg.MIN_SECONDS_BETWEEN_ATTEMPTS = 0; "
                  "print(jg.Gate(jg.FileStateStore(%r)).request('x', 'y').status)") % (os.path.dirname(jg.__file__), self.path)
        procs = [subprocess.Popen([sys.executable, "-I", "-c", script], stdout=subprocess.PIPE, text=True) for _ in range(6)]
        outs = [p.communicate()[0].strip() for p in procs]
        jg.MIN_SECONDS_BETWEEN_ATTEMPTS = old
        self.assertEqual(outs.count(jg.DENIED), 2, outs)
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)

    def test_restart_keeps_lockdown(self):
        self.lock()
        again = jg.Gate(jg.FileStateStore(self.path), Mail(), Owner(True), now=self.clock)
        self.assertEqual(again.status(), jg.LOCKDOWN)
        self.assertEqual(self.attempt(P1, P2, again), jg.LOCKDOWN)

    def test_restart_keeps_the_failure_count(self):
        self.attempt("x", "y")
        self.attempt("x", "y")
        again = jg.Gate(jg.FileStateStore(self.path), self.mail, Owner(True), now=self.clock)
        self.assertEqual(self.attempt("x", "y", again), jg.LOCKDOWN)

    def test_damaged_state_fails_closed(self):
        with open(self.path, "w") as f:
            f.write("{not json")
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)
        self.assertEqual(self.attempt(P1, P2), jg.LOCKDOWN)

    def test_state_file_holds_no_secret(self):
        self.lock()
        with open(self.path, encoding="utf-8") as f:
            raw = f.read()
        for s in (P1, P2, self.emergency, code_in(self.mail)):
            self.assertNotIn(s, raw)
        self.assertEqual(os.stat(self.path).st_mode & 0o777, 0o600)

    def test_release_needs_the_owner_too(self):
        r, path = jg.Gate(jg.FileStateStore(self.path), self.mail, Owner(False), now=self.clock).release(P1, P2, "a.jar.age")
        self.assertEqual((r.status, path), (jg.OWNER_AUTH_REQUIRED, None))
        self.clock.step()
        r, path = jg.Gate(jg.FileStateStore(self.path), self.mail, None, now=self.clock).release(P1, P2, "a.jar.age")
        self.assertEqual(r.status, jg.OWNER_AUTH_REQUIRED, "no owner check configured: never")
        self.clock.step()
        r, path = self.gate.release(P1, P2, "a.jar.age")
        self.assertEqual((r.status, path), (jg.GRANTED, "a.jar.age"))
        self.clock.step()
        with self.assertRaises(ValueError):
            self.gate.release(P1, P2, "a.jar")  # never a plaintext jar

    def test_unauthorized_recovery(self):
        self.lock()
        for guess in ("let me through", "", "0" * 24):
            self.assertEqual(self.gate.recover(guess).status, jg.DENIED)
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)

    def test_recovery_tries_are_limited(self):
        self.lock()
        code = code_in(self.mail)
        for _ in range(jg.MAX_RECOVERY_TRIES):
            self.gate.recover("wrong")
        self.assertEqual(self.gate.recover(code).status, jg.DENIED, "after 5 wrong tries even the right code is refused")

    def test_expired_code(self):
        self.lock()
        code = code_in(self.mail)
        self.clock.step(jg.RECOVERY_SECONDS + 1)
        self.assertEqual(self.gate.recover(code).status, jg.DENIED)
        self.assertEqual(self.gate.status(), jg.LOCKDOWN)

    def test_reused_code(self):
        self.lock()
        code = code_in(self.mail)
        self.assertEqual(self.gate.recover(code).status, "RECOVERED")
        self.lock()
        self.assertEqual(self.gate.recover(code).status, jg.DENIED, "an old lockdown's code never works again")

    def test_reissue_invalidates_and_is_limited(self):
        self.lock()
        first = code_in(self.mail)
        self.assertEqual(self.gate.reissue().status, jg.RATE_LIMITED, "cooldown")
        self.clock.step(jg.REISSUE_COOLDOWN)
        self.assertEqual(self.gate.reissue().status, "REISSUED")
        second = code_in(self.mail)
        self.assertEqual(self.gate.recover(first).status, jg.DENIED)
        self.clock.step(jg.REISSUE_COOLDOWN)
        self.assertEqual(self.gate.reissue().status, "REISSUED")
        self.clock.step(jg.REISSUE_COOLDOWN)
        self.assertEqual(self.gate.reissue().status, jg.RATE_LIMITED, "at most 3 codes per lockdown")
        self.assertEqual(self.gate.recover(second).status, jg.DENIED)
        self.assertEqual(self.gate.recover(code_in(self.mail)).status, "RECOVERED")

    def test_email_failure_stays_locked(self):
        mail = Mail(ok=False)
        gate = jg.Gate(jg.FileStateStore(self.path), mail, Owner(True), now=self.clock)
        for _ in range(3):
            self.attempt("x", "y", gate)
        self.assertEqual(gate.status(), jg.LOCKDOWN)
        self.assertEqual(gate.alert_status(), "failed")

        class Broken:
            def send(self, s, b):
                raise OSError("smtp down")
        gate2 = jg.Gate(jg.FileStateStore(self.path), Broken(), Owner(True), now=self.clock)
        self.clock.step(jg.REISSUE_COOLDOWN)
        self.assertEqual(gate2.reissue().status, "REISSUED")
        self.assertEqual(gate2.alert_status(), "failed")
        self.assertEqual(gate2.status(), jg.LOCKDOWN)

    def test_successful_recovery_then_full_authentication_again(self):
        self.lock()
        self.assertEqual(self.gate.recover(code_in(self.mail)).status, "RECOVERED")
        self.assertEqual(self.gate.status(), "OPEN")
        self.assertEqual(self.attempt("x", "y"), jg.DENIED, "the count starts again")
        self.clock.step()
        r, path = jg.Gate(jg.FileStateStore(self.path), self.mail, Owner(False), now=self.clock).release(P1, P2, "a.jar.age")
        self.assertEqual(r.status, jg.OWNER_AUTH_REQUIRED, "recovery is not permission to download")

    def test_emergency_code(self):
        self.lock()
        self.assertEqual(self.gate.emergency_recover("wrong").status, jg.DENIED)
        self.assertEqual(self.gate.emergency_recover(self.emergency).status, jg.RATE_LIMITED)
        self.clock.step(30)
        self.assertEqual(self.gate.emergency_recover(self.emergency).status, "RECOVERED")
        self.assertEqual(self.gate.status(), "OPEN")

    def test_not_configured_fails_closed(self):
        gate = jg.Gate(jg.FileStateStore(os.path.join(self.dir, "none.json")), self.mail, Owner(True), now=self.clock)
        self.assertEqual(gate.request(P1, P2).status, jg.NOT_CONFIGURED)
        self.assertEqual(gate.release(P1, P2, "a.jar.age")[0].status, jg.NOT_CONFIGURED)

    def test_setup_rules(self):
        with self.assertRaises(ValueError):
            self.gate.configure(P1, P1)
        with self.assertRaises(ValueError):
            self.gate.configure("", P2)


class ArtifactTests(unittest.TestCase):
    def test_encrypted_jar_is_unreadable_without_the_owner_key(self):
        d = tempfile.mkdtemp()
        jar = os.path.join(d, "fake.jar")
        with open(jar, "wb") as f:
            f.write(b"PK\x03\x04 FAKE FOG LURKER JAR " * 50)
        owner_key = os.path.join(d, "owner.key")
        other_key = os.path.join(d, "other.key")
        subprocess.run(["age-keygen", "-o", owner_key], check=True, capture_output=True)
        subprocess.run(["age-keygen", "-o", other_key], check=True, capture_output=True)
        pub = subprocess.run(["age-keygen", "-y", owner_key], check=True, capture_output=True, text=True).stdout.strip()
        out = jg.encrypt_artifact(jar, pub)
        with open(out, "rb") as f:
            blob = f.read()
        self.assertNotIn(b"FAKE FOG LURKER JAR", blob)
        self.assertNotEqual(subprocess.run(["age", "-d", "-i", other_key, out], capture_output=True).returncode, 0)
        ok = subprocess.run(["age", "-d", "-i", owner_key, out], capture_output=True)
        self.assertEqual(ok.returncode, 0)
        self.assertIn(b"FAKE FOG LURKER JAR", ok.stdout)


if __name__ == "__main__":
    unittest.main()
