#!/usr/bin/env python3
"""
Owner-controlled access gate for unreleased Fog Lurker jars (a private tool: not part of the mod, never in a jar).

What it does:
  * Two passwords, set by the owner on their own machine with hidden input (`setup`). Only salted scrypt hashes are
    kept (hashlib.scrypt, OpenSSL's implementation). A request is one attempt with both; the answer never says which
    one was wrong.
  * Even with both right, a release also needs the owner's independent authentication (an OwnerAuth the owner
    plugs in: their device or an outside service). None configured = never released (fails closed).
  * Three failed pairs in a row: LOCKDOWN, written atomically to the state file. While locked everything is refused,
    right passwords included, and the only answer is "LOCKDOWN".
  * One alert per lockdown through the owner's mail service (a Mailer the owner plugs in), carrying a random,
    single-use recovery code that expires in 15 minutes. Only its hash is stored. A failed send keeps the lock and
    records "failed" (nothing else).
  * Recovery clears the lock only; the jar still needs both passwords and owner authentication afterwards.
  * An offline emergency code, shown once at setup on the owner's own terminal, also clears a lock (never a release).
  * Jars are kept encrypted with age to the owner's public key; the private key never comes near this tool.

What it cannot do: protect against someone who can already read the source and run the build (they can make the
jar themselves), or against someone who can edit the state file. Those need the separate owner-controlled
environment described in FOGLURKER_SECURITY_REPORT.md.
"""
from __future__ import annotations

import base64
import fcntl
import getpass
import hashlib
import hmac
import json
import os
import secrets
import subprocess
import sys
import time
from dataclasses import dataclass
from typing import Callable, Optional, Protocol

# Defaults from the owner's lockdown spec (configurable at setup, never by a request).
MAX_FAILURES = 3
RECOVERY_SECONDS = 15 * 60
MIN_SECONDS_BETWEEN_ATTEMPTS = 2.0
MAX_RECOVERY_TRIES = 5  # per issued code; then a new code must be issued
MAX_CODES_PER_LOCKDOWN = 3  # first alert + 2 reissues (no spamming the mailbox)
REISSUE_COOLDOWN = 5 * 60

SCRYPT = dict(n=2 ** 15, r=8, p=1, maxmem=64 * 1024 * 1024, dklen=32)

GRANTED, DENIED, LOCKDOWN, RATE_LIMITED, NOT_CONFIGURED, OWNER_AUTH_REQUIRED = (
    "GRANTED", "DENIED", "LOCKDOWN", "RATE_LIMITED", "NOT_CONFIGURED", "OWNER_AUTH_REQUIRED")


# =================================================================== hashing

def _norm(pw: str) -> bytes:
    # Exactly as typed: no trimming, no Unicode normalisation (the spec: case, spaces and characters must match).
    return pw.encode("utf-8")


def hash_secret(secret: str, salt: Optional[bytes] = None) -> dict:
    salt = salt or secrets.token_bytes(16)
    dk = hashlib.scrypt(_norm(secret), salt=salt, **SCRYPT)
    return {"salt": base64.b64encode(salt).decode(), "hash": base64.b64encode(dk).decode()}


def verify_secret(secret: str, stored: dict) -> bool:
    dk = hashlib.scrypt(_norm(secret), salt=base64.b64decode(stored["salt"]), **SCRYPT)
    return hmac.compare_digest(dk, base64.b64decode(stored["hash"]))


# =================================================================== state (atomic, locked)

class FileStateStore:
    """A JSON file, read-modify-written under an exclusive lock, replaced atomically (fsync + rename). Mode 0600."""

    def __init__(self, path: str):
        self.path = path
        self.lock_path = path + ".lock"

    def transaction(self, fn: Callable[[dict], object]):
        os.makedirs(os.path.dirname(os.path.abspath(self.path)), exist_ok=True)
        fd = os.open(self.lock_path, os.O_RDWR | os.O_CREAT, 0o600)
        try:
            fcntl.flock(fd, fcntl.LOCK_EX)
            state = self._read()
            result = fn(state)
            self._write(state)
            return result
        finally:
            fcntl.flock(fd, fcntl.LOCK_UN)
            os.close(fd)

    def _read(self) -> dict:
        try:
            with open(self.path, "r", encoding="utf-8") as f:
                return json.load(f)
        except FileNotFoundError:
            return {}
        except (ValueError, OSError):
            # A damaged state file fails closed: treated as locked, never as open.
            return {"configured": True, "locked": True, "lock_id": "damaged", "failures": MAX_FAILURES}

    def _write(self, state: dict) -> None:
        tmp = self.path + ".tmp"
        fd = os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
        with os.fdopen(fd, "w", encoding="utf-8") as f:
            json.dump(state, f, sort_keys=True)
            f.flush()
            os.fsync(f.fileno())
        os.replace(tmp, self.path)


# =================================================================== plug-ins the owner provides

class Mailer(Protocol):
    def send(self, subject: str, body: str) -> bool:
        """Send to the owner's preconfigured, verified address. True if the provider accepted it."""


class OwnerAuth(Protocol):
    def verify(self) -> bool:
        """The owner's independent confirmation (their device, an outside service). Not reachable from Claude."""


class NoOwnerAuth:
    def verify(self) -> bool:
        return False  # nothing configured: never release


# =================================================================== the gate

@dataclass
class Result:
    status: str

    def __str__(self) -> str:
        return self.status


class Gate:
    def __init__(self, store: FileStateStore, mailer: Optional[Mailer] = None, owner_auth: Optional[OwnerAuth] = None,
                 now: Callable[[], float] = time.time):
        self.store = store
        self.mailer = mailer
        self.owner_auth = owner_auth or NoOwnerAuth()
        self.now = now

    # ---------------------------------------------------------- setup (owner, on their own machine)

    def configure(self, pw1: str, pw2: str) -> str:
        """Stores the two password hashes and an emergency-code hash. Returns the emergency code (show it once)."""
        if not pw1 or not pw2:
            raise ValueError("both passwords are required")
        if pw1 == pw2:
            raise ValueError("the two passwords must differ")
        emergency = secrets.token_urlsafe(24)
        h1, h2, he = hash_secret(pw1), hash_secret(pw2), hash_secret(emergency)

        def tx(s):
            s.clear()
            s.update(configured=True, pw1=h1, pw2=h2, emergency=he, failures=0, locked=False, last_attempt=0.0,
                     alert_status=None, recovery=None, codes_issued=0)
        self.store.transaction(tx)
        return emergency

    # ---------------------------------------------------------- a request for the jar

    def request(self, pw1: str, pw2: str) -> Result:
        """One attempt with both passwords. GRANTED only means "passwords right"; release() also needs the owner."""
        # Hash outside the lock (slow on purpose), compare inside against what is stored then.
        def tx(s):
            if not s.get("configured"):
                return NOT_CONFIGURED, None
            if s.get("locked"):
                return LOCKDOWN, None
            t = self.now()
            if t - s.get("last_attempt", 0.0) < MIN_SECONDS_BETWEEN_ATTEMPTS:
                return RATE_LIMITED, None
            s["last_attempt"] = t
            return None, (s["pw1"], s["pw2"])
        early, stored = self.store.transaction(tx)
        if early:
            return Result(early)
        ok1 = verify_secret(pw1, stored[0])
        ok2 = verify_secret(pw2, stored[1])  # always both: no hint from timing which one was wrong
        ok = ok1 and ok2
        alert = {}

        def tx2(s):
            if s.get("locked"):
                return LOCKDOWN  # (locked by another attempt meanwhile: this one counts for nothing)
            if ok:
                s["failures"] = 0
                return GRANTED
            s["failures"] = s.get("failures", 0) + 1
            if s["failures"] >= MAX_FAILURES:
                s["locked"] = True
                s["lock_id"] = secrets.token_hex(8)
                s["codes_issued"] = 0
                alert["code"] = self._issue(s)
                return LOCKDOWN
            return DENIED
        status = self.store.transaction(tx2)
        if alert:
            self._send_alert(alert["code"])
        return Result(status)

    def release(self, pw1: str, pw2: str, artifact_path: str) -> tuple[Result, Optional[str]]:
        """Both passwords, then the owner's own authentication. Returns the encrypted artifact's path, nothing else."""
        r = self.request(pw1, pw2)
        if r.status != GRANTED:
            return r, None
        if not self.owner_auth.verify():
            return Result(OWNER_AUTH_REQUIRED), None
        if self.status() == LOCKDOWN:
            return Result(LOCKDOWN), None
        if not artifact_path.endswith(".age"):
            raise ValueError("only age-encrypted artifacts are released")
        return Result(GRANTED), artifact_path

    def status(self) -> str:
        s = self.store.transaction(lambda s: dict(s))
        if not s.get("configured"):
            return NOT_CONFIGURED
        return LOCKDOWN if s.get("locked") else "OPEN"

    def alert_status(self) -> Optional[str]:
        return self.store.transaction(lambda s: s.get("alert_status"))

    # ---------------------------------------------------------- recovery

    def _issue(self, s: dict) -> str:
        code = secrets.token_urlsafe(18)
        s["recovery"] = {"hash": hash_secret(code), "lock_id": s["lock_id"], "expires": self.now() + RECOVERY_SECONDS,
                         "tries": 0, "issued": self.now()}
        s["codes_issued"] = s.get("codes_issued", 0) + 1
        return code

    def _send_alert(self, code: str) -> None:
        body = ("Fog Lurker jar gate: LOCKDOWN after %d failed attempts.\n"
                "Recovery code (single use, expires in %d minutes): %s\n"
                "Recovery only lifts the lock; the jar still needs both passwords and your own confirmation.\n"
                % (MAX_FAILURES, RECOVERY_SECONDS // 60, code))
        try:
            sent = bool(self.mailer and self.mailer.send("Fog Lurker jar gate: LOCKDOWN", body))
        except Exception:
            sent = False
        self.store.transaction(lambda s: s.__setitem__("alert_status", "sent" if sent else "failed"))

    def reissue(self) -> Result:
        """A new recovery code by mail (the old one stops working). Limited per lockdown, with a cooldown."""
        out = {}

        def tx(s):
            if not s.get("locked"):
                return "OPEN"
            rec = s.get("recovery") or {}
            if s.get("codes_issued", 0) >= MAX_CODES_PER_LOCKDOWN or self.now() - rec.get("issued", 0) < REISSUE_COOLDOWN:
                return RATE_LIMITED
            out["code"] = self._issue(s)
            return "REISSUED"
        status = self.store.transaction(tx)
        if out:
            self._send_alert(out["code"])
        return Result(status)

    def recover(self, code: str) -> Result:
        def tx(s):
            if not s.get("locked"):
                return "OPEN", None
            rec = s.get("recovery")
            if not rec or rec.get("lock_id") != s.get("lock_id") or self.now() > rec["expires"] or rec["tries"] >= MAX_RECOVERY_TRIES:
                return DENIED, None
            rec["tries"] += 1
            return None, rec["hash"]
        early, stored = self.store.transaction(tx)
        if early:
            return Result(early)
        ok = verify_secret(code, stored)

        def tx2(s):
            rec = s.get("recovery")
            if not ok or not rec or rec["hash"] != stored or self.now() > rec["expires"]:
                return DENIED  # (a code reissued or used meanwhile no longer matches)
            self._unlock(s)
            return "RECOVERED"
        return Result(self.store.transaction(tx2))

    def emergency_recover(self, code: str) -> Result:
        """The offline emergency code (from setup). Lifts a lock; never releases anything. Rate-limited like requests."""
        def tx(s):
            if not s.get("configured") or "emergency" not in s:
                return NOT_CONFIGURED, None
            t = self.now()
            if t - s.get("last_emergency", 0.0) < MIN_SECONDS_BETWEEN_ATTEMPTS * 5:
                return RATE_LIMITED, None
            s["last_emergency"] = t
            return None, s["emergency"]
        early, stored = self.store.transaction(tx)
        if early:
            return Result(early)
        if not verify_secret(code, stored):
            return Result(DENIED)

        def tx2(s):
            self._unlock(s)
            return "RECOVERED"
        return Result(self.store.transaction(tx2))

    @staticmethod
    def _unlock(s: dict) -> None:
        s["locked"] = False
        s["failures"] = 0
        s["recovery"] = None
        s["lock_id"] = None
        s["codes_issued"] = 0
        s["alert_status"] = None


# =================================================================== the artifact itself

def encrypt_artifact(jar_path: str, recipient: str, out_path: Optional[str] = None) -> str:
    """age-encrypts a jar to the owner's public key (age1...). Only the owner's offline identity can open it."""
    out_path = out_path or jar_path + ".age"
    subprocess.run(["age", "-r", recipient, "-o", out_path, jar_path], check=True)
    os.chmod(out_path, 0o600)
    return out_path


# =================================================================== the owner's command line

def _main(argv: list[str]) -> int:
    if len(argv) < 3:
        print("usage: jar_gate.py STATE_FILE setup|status|request|recover|reissue|emergency|encrypt [args]")
        return 2
    gate = Gate(FileStateStore(argv[1]))
    cmd = argv[2]
    if cmd == "setup":
        p1 = getpass.getpass("Password 1: ")
        if getpass.getpass("Password 1 again: ") != p1:
            print("did not match")
            return 1
        p2 = getpass.getpass("Password 2: ")
        if getpass.getpass("Password 2 again: ") != p2:
            print("did not match")
            return 1
        code = gate.configure(p1, p2)
        print("Emergency recovery code (write it down offline; it is shown once):", code)
    elif cmd == "status":
        print(gate.status())
    elif cmd == "request":
        print(gate.request(getpass.getpass("Password 1: "), getpass.getpass("Password 2: ")))
    elif cmd == "recover":
        print(gate.recover(getpass.getpass("Recovery code: ")))
    elif cmd == "reissue":
        print(gate.reissue())
    elif cmd == "emergency":
        print(gate.emergency_recover(getpass.getpass("Emergency code: ")))
    elif cmd == "encrypt" and len(argv) == 5:
        print(encrypt_artifact(argv[3], argv[4]))
    else:
        print("unknown command")
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(_main(sys.argv))
