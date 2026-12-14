"""Checks a divine hand animations file before it goes into the game.

  python3 check.py divine_hand_animations.json

Prints every problem, then RESULT: OK or RESULT: FAIL.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clips as spec  # noqa: E402
import divine_hand_rig as rig  # noqa: E402


def main(path):
    problems = []
    try:
        data = json.load(open(path))
    except Exception as e:  # noqa: BLE001
        print("cannot read:", e)
        print("RESULT: FAIL")
        return 1
    if data.get("format") != spec.FORMAT:
        problems.append("format must be " + spec.FORMAT)
    got = data.get("clips", {})
    for name in spec.CLIPS:
        if name not in got:
            problems.append("missing clip " + name)
    for name in got:
        if name not in spec.CLIPS:
            problems.append("unknown clip " + name + " (it would never play)")
    for name, clip in got.items():
        if name not in spec.CLIPS:
            continue
        length, loops, _ = spec.CLIPS[name]
        if clip.get("length") != length:
            problems.append("%s: length must be %d ticks, is %s" % (name, length, clip.get("length")))
        if bool(clip.get("loop")) != loops:
            problems.append("%s: loop must be %s" % (name, loops))
        tracks = dict(clip.get("bones", {}))
        if "wrist" in clip:
            tracks["<wrist>"] = clip["wrist"]
        if not tracks:
            problems.append(name + ": moves nothing")
        moved = False
        per_tick = spec.SNAPPY.get(name, spec.MAX_PER_TICK)
        for bone, keys in tracks.items():
            if bone != "<wrist>" and bone not in rig.ANIMATED:
                problems.append("%s: %s is not a bone that turns (%s)" % (name, bone, ", ".join(rig.ANIMATED)))
                continue
            lim = spec.WRIST_LIMITS if bone == "<wrist>" else spec.limits_for(bone)
            if not keys:
                problems.append("%s/%s: no keys" % (name, bone))
                continue
            times = [k[0] for k in keys]
            if times != sorted(times) or len(set(times)) != len(times):
                problems.append("%s/%s: key times must go up, each once" % (name, bone))
            if times[0] != 0 or times[-1] != length:
                problems.append("%s/%s: keys must start at 0 and end at %d" % (name, bone, length))
            for k in keys:
                if len(k) != 4 or not all(isinstance(v, (int, float)) and math.isfinite(v) for v in k):
                    problems.append("%s/%s: a key must be [tick, x, y, z] numbers: %s" % (name, bone, k))
                    continue
                for axis in range(3):
                    lo, hi = lim[axis]
                    if not lo <= k[axis + 1] <= hi:
                        problems.append("%s/%s at %s: %s turn %.1f outside %s..%s" % (name, bone, k[0], "xyz"[axis], k[axis + 1], lo, hi))
            for a, b in zip(keys, keys[1:]):
                dt = max(1e-9, b[0] - a[0])
                step = max(abs(b[i] - a[i]) for i in range(1, 4)) / dt
                if step > per_tick:
                    problems.append("%s/%s: %.1f degrees a tick between %s and %s (at most %s)" % (name, bone, step, a[0], b[0], per_tick))
                if step > 0.01:
                    moved = True
            if loops and any(abs(keys[0][i] - keys[-1][i]) > 0.5 for i in range(1, 4)):
                problems.append("%s/%s: a loop must end where it starts" % (name, bone))
        if tracks and not moved:
            problems.append(name + ": nothing moves")
    for p in problems:
        print(" -", p)
    print("clips:", len(got), "of", len(spec.CLIPS))
    print("RESULT:", "OK" if not problems else "FAIL")
    return 0 if not problems else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]) if len(sys.argv) > 1 else print(__doc__))
