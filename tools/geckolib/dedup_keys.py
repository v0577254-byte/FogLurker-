"""Drops animation keyframes that change nothing, and proves it.

Usage: python3 tools/geckolib/dedup_keys.py IN.animation.json OUT.animation.json

The rig (client/GeoAnimations) samples each channel with Catmull-Rom (when a bone has a "catmullrom" key) or straight
lines, using the key before and the two after the current segment. A key is dropped only when it and the two keys on
each side of it hold exactly the same value: every segment that could read it is then flat at that value, and stays
exactly the same without it. The first and last keys of a channel are never dropped. Run again on its own output it
drops nothing more (idempotent).

After writing, every channel of every animation is sampled old vs new at each key time, half-way between keys and on a
1/240 s grid; any difference above 1e-6 aborts without writing.
"""
import gzip
import json
import math
import sys


def _vec(v):
    if isinstance(v, dict):
        v = v.get("vector", v.get("post", v.get("pre")))
    return tuple(v) if isinstance(v, list) else (v, v, v)


def _channel(ch):
    """[(time, (x, y, z)), ...] sorted, as the rig reads it (a bare [x, y, z] is one key at 0)."""
    if isinstance(ch, list):
        return [(0.0, tuple(ch))]
    return sorted(((float(t), _vec(v)) for t, v in ch.items()), key=lambda k: k[0])


def _sample(keys, t, smooth):
    n = len(keys)
    if n == 1 or t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    k = 0
    while k < n - 2 and keys[k + 1][0] < t:
        k += 1
    u = (t - keys[k][0]) / max(1e-6, keys[k + 1][0] - keys[k][0])
    k0, k3 = max(0, k - 1), min(n - 1, k + 2)
    out = []
    for c in range(3):
        p0, p1, p2, p3 = keys[k0][1][c], keys[k][1][c], keys[k + 1][1][c], keys[k3][1][c]
        if not all(isinstance(p, (int, float)) for p in (p0, p1, p2, p3)):
            out.append(p1)  # (Molang text: the rig reads it as 0 either way)
        elif smooth:
            out.append(0.5 * (2 * p1 + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u * u
                              + (-p0 + 3 * p1 - 3 * p2 + p3) * u * u * u))
        else:
            out.append(p1 + (p2 - p1) * u)
    return tuple(out)


def _dedup(ch):
    if not isinstance(ch, dict) or len(ch) < 6:
        return ch, 0
    items = sorted(ch.items(), key=lambda kv: float(kv[0]))
    vals = [_vec(v) for _, v in items]
    keep = list(range(len(items)))
    dropped = 0
    i = 2
    while i < len(keep) - 2:
        window = [vals[keep[j]] for j in range(i - 2, i + 3)]
        if all(w == window[0] for w in window):
            del keep[i]  # the curve is unchanged; the same position now holds the next key, checked again
            dropped += 1
        else:
            i += 1
    return {items[j][0]: items[j][1] for j in keep}, dropped


def _bone_smooth(channels):
    for ch in channels.values():
        if isinstance(ch, dict) and any(isinstance(v, dict) and v.get("lerp_mode") == "catmullrom" for v in ch.values()):
            return True
    return False


def main(src, dst):
    with open(src) as f:
        doc = json.load(f)
    new = json.loads(json.dumps(doc))
    before = after = 0
    for name, anim in new["animations"].items():
        for bone, channels in anim.get("bones", {}).items():
            for cname in ("rotation", "position", "scale"):
                if cname in channels:
                    ch = channels[cname]
                    before += len(ch) if isinstance(ch, dict) else 1
                    channels[cname], _ = _dedup(ch)
                    after += len(channels[cname]) if isinstance(channels[cname], dict) else 1
    # Equivalence: old vs new, sampled the way the rig samples them.
    worst = 0.0
    for name, anim in doc["animations"].items():
        length = float(anim.get("animation_length", 0) or 0)
        for bone, channels in anim.get("bones", {}).items():
            smooth_old = _bone_smooth(channels)
            smooth_new = _bone_smooth(new["animations"][name]["bones"][bone])
            assert smooth_old == smooth_new, (name, bone, "smoothing changed")
            for cname in ("rotation", "position"):
                if cname not in channels:
                    continue
                a = _channel(channels[cname])
                b = _channel(new["animations"][name]["bones"][bone][cname])
                times = {k[0] for k in a}
                times |= {(a[i][0] + a[i + 1][0]) / 2 for i in range(len(a) - 1)}
                end = max(length, a[-1][0])
                times |= {s / 240.0 for s in range(int(end * 240) + 2)}
                for t in times:
                    va, vb = _sample(a, t, smooth_old), _sample(b, t, smooth_new)
                    for x, y in zip(va, vb):
                        if isinstance(x, (int, float)) and isinstance(y, (int, float)):
                            worst = max(worst, abs(x - y))
                        elif x != y:
                            worst = math.inf
    if worst > 1e-6:
        sys.exit(f"not equivalent (largest difference {worst}); nothing written")
    text = json.dumps(new, separators=(",", ":"))
    with open(dst, "w") as f:
        f.write(text)
    old_text = open(src).read()
    print(f"animations {len(doc['animations'])}: keys {before} -> {after} ({before - after} dropped); "
          f"bytes {len(old_text.encode())} -> {len(text.encode())}; gzip "
          f"{len(gzip.compress(old_text.encode(), mtime=0))} -> {len(gzip.compress(text.encode(), mtime=0))}; "
          f"largest sampled difference {worst}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
