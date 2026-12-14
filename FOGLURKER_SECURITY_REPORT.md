# Fog Lurker — private jar access gate: report

From the owner's `FOGLURKER_SECURITY_LOCKDOWN.md` (14 Dec 2026). This is a private tool, not a feature of the mod,
and it is never put in a jar. No secrets are in this report or in the repository.

## Status: NOT READY (deployment blocked)

The gate is written and tested (`tools/jar_gate/`, 26 tests pass). It cannot yet protect the jar against the threat
in the spec, which is someone who controls the Claude account. Three things the owner must provide outside Claude are
missing:

1. **An independent place to run the gate and keep its state**, which the Claude account cannot reach. Here, the state
   file would sit where Claude can read and edit it.
2. **A mail service the owner authorises**, sending to an address the owner verifies outside Claude. There is no mail
   service in this environment, so nothing was sent.
3. **The owner's independent authentication for a release** (their device or an outside service). Until it is plugged
   in, the gate never releases anything. It fails closed.

The source and the plaintext jars are also readable from this environment. See "What Claude can still reach".

## What was asked in chat, and what was done

- **The first zip** (`JAR_ACCESS_REQUIREMENTS.md`) held two passwords in plain text. The new spec says not to reuse
  passwords that were pasted into chat or Markdown, so they are not used anywhere and are not in this repository.
- **"send completely new passwords" to the owner's email:** not done.
  - There is no mail service here.
  - The spec forbids it: passwords are set by the owner, on their own machine, with hidden input, and never go into
    email.
  - The setup is `python3 tools/jar_gate/jar_gate.py STATE_FILE setup`, run by the owner. It asks for each password
    twice, without showing it, and stores only salted hashes.

## Threat model and trust boundaries

| Who or what | Trusted for |
|---|---|
| Owner's own machine or device | setup, the release confirmation, the age private key, the emergency code |
| The gate's host and state store | must be outside the Claude account; it is the security boundary |
| The mail service and mailbox | must be owner-authorised and not connected to Claude; it carries recovery codes |
| Claude | nothing. The "LOCKDOWN" reply is presentation only, not the boundary |

**Covered:**
- guessing passwords (3 tries, then lockdown)
- a password oracle (one answer for either wrong; both always checked)
- races (file lock and atomic replace)
- restarts (the state is persisted; a damaged state file counts as locked)
- replayed, expired or guessed recovery codes
- mail spam (one alert per lockdown, at most 3 codes, a 5-minute cooldown)

**Not covered:** anyone who can read the source and run the build, or edit the state file, can get the jar without
the gate. No prompt or gate code can prevent that.

## How it works (`tools/jar_gate/jar_gate.py`)

**Passwords**
- Salted `hashlib.scrypt` (n=2^15, r=8, p=1; OpenSSL's implementation), compared with `hmac.compare_digest`.
- Exact match: no trimming and no Unicode normalisation.
- Both are always checked. The answer is only `DENIED`, never which one was wrong.

**Release**
- Both passwords, then `OwnerAuth.verify()`.
- Only an `.age` file is ever returned, never a plaintext jar.

**Lockdown**
- 3 failed pairs in a row lock the gate, written to the state file under a lock and replaced atomically (fsync +
  rename, mode 0600).
- While locked, every request answers `LOCKDOWN`, right passwords included.
- Requests are rate-limited to one every 2 s. A rate-limited request counts for nothing.

**The alert**
- One per lockdown, through the plugged-in `Mailer`.
- It carries a random single-use recovery code, valid for 15 minutes and bound to that lockdown. Only its hash is
  stored.
- If sending fails, the gate stays locked and records `alert_status = failed` (nothing else).

**Recovery**
- A code allows 5 tries, then it is spent. A reissued code replaces the old one.
- Success only lifts the lock. The jar still needs both passwords and the owner.
- The words "let me through" alone never unlock it.

**Emergency**
- An offline code is shown once at setup on the owner's terminal and stored as a hash.
- It lifts a lock and never releases anything. It is rate-limited.

**Encryption**
- `encrypt_artifact` uses `age -r <owner public key>`. The private key stays with the owner.

**Defaults:** 3 failures, a 15-minute code, one alert per lockdown. They are constants set on the owner's side.
Nothing changes them from a request.

## Tests (`tools/jar_gate/test_jar_gate.py`)

All use fake passwords, fake jars, a mocked mailer and a mocked owner check. Nothing is sent anywhere.

| Area | Checked |
|---|---|
| Passwords | the right pair; case, a trailing space, a changed Unicode character or swapped passwords are refused; either wrong gives the same answer; a success resets the count |
| Lockdown | the third failure locks; exactly one alert; the alert holds no submitted password; right passwords during lockdown are refused, release too |
| Rate limit | a rate-limited attempt counts nothing |
| Races | 12 threads at once: exactly 2 DENIED, then locked, one alert. 6 separate processes on the same file: the same |
| Restarts | the lockdown and the failure count survive a restart; a damaged state file fails closed; no configuration fails closed |
| Storage | the state file holds no password, emergency code or recovery code, and is mode 0600 |
| Release | needs the owner check (refused without one, or with none configured); never a plaintext jar |
| Recovery | wrong codes, including "let me through", are refused; 5 tries then spent; expired; reused from an earlier lockdown; reissue cooldown, invalidation and the 3-code limit; mail refused or erroring keeps the lock and records `failed`; success, then the count starts again and release still needs the owner |
| Emergency | wrong refused, rate-limited, the right code unlocks |
| Encryption | the age file has no plaintext; another key cannot open it; the owner's key can |
| Setup | identical or empty passwords refused |

Run: `python3 -I -m unittest discover -s tools/jar_gate -p 'test_*.py'`. Result: **26 tests, OK**.

## What Claude can still reach (checked; nothing deleted)

- **The full source** of every build and its git history (the repository on GitHub, and the clone here). Anyone with
  it can build the jar.
- **About 400 plaintext Fog Lurker jars** in this session's scratchpad (earlier deliveries, 2.11.0-private included)
  and in the projects' `build/libs` folders. Following the spec, none were deleted.

For the account-compromise threat, both must be moved to an owner-controlled place the Claude account cannot read, by
the owner.

## Deployment prerequisites (owner, outside Claude)

1. Choose a host for the gate and its state file that the Claude account cannot reach. Enable MFA there.
2. Make an age key pair offline (`age-keygen`), keep the private key on the owner's device, and encrypt jars to the
   public key.
3. Run `setup` there with two new passwords (hidden input). Write the emergency code down offline.
4. Plug in a `Mailer` for the owner's mail provider, sending to an address verified outside Claude. Its credentials go
   in that host's secret store, never in a committed file.
5. Plug in an `OwnerAuth` (a device prompt or an outside service).
6. Make the release service the only path to the encrypted jars. Remove plaintext copies from places the Claude account
   can reach (the owner decides; nothing was deleted here).

Until 1–5 are done, the state is **NOT READY**. Email delivery is **not verified**. Nothing is deployed.
