"""Writes what the game's hands do now (DivineIntervention's built-in gestures) as the 13 clips, in the kit's format:
a working example of the format, and the starting point to improve on.

  python3 reference.py OUT.json
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clips as spec  # noqa: E402
import divine_hand_rig as rig  # noqa: E402

PART_AT, DESCEND_AT, GRAB_AT, LIFT_AT, BREAK_AT, END_AT, LIMP = 80, 120, 170, 185, 225, 265, 30
START = {"right_descend": PART_AT, "right_reach": DESCEND_AT, "right_anticipate": GRAB_AT - 12, "right_grab": GRAB_AT,
         "right_hold": GRAB_AT + 12, "right_struggle": BREAK_AT - 30, "right_torn_open": BREAK_AT, "right_carry_off": LIFT_AT,
         "left_descend": PART_AT, "left_wait": DESCEND_AT, "left_tense": GRAB_AT, "left_flinch": BREAK_AT, "left_bless": END_AT - LIMP}


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    keys = set(a) | set(b)
    return {n: tuple(a.get(n, (0, 0, 0))[i] + (b.get(n, (0, 0, 0))[i] - a.get(n, (0, 0, 0))[i]) * k for i in range(3)) for n in keys}


def relaxed(t, base):
    return rig.gesture([base + 6 * math.sin(t * 0.12 + f * 0.9) for f in range(4)], 6, 15, 10)


def right(t, escaped):
    if t < DESCEND_AT:
        return relaxed(t, 18)
    if t < GRAB_AT - 12:
        return mix(relaxed(t, 18), rig.open_hand(16), (t - DESCEND_AT) / 15)
    if t < GRAB_AT:
        return mix(rig.open_hand(16), rig.gesture([30] * 4, 10, 20, 15), (t - (GRAB_AT - 12)) / 12)
    if t < GRAB_AT + 12:
        curl = [30 + 70 * max(0, min(1, (t - GRAB_AT - f * 1.5) / 6)) for f in range(4)]
        kt = max(0, min(1, (t - GRAB_AT - 5) / 6))
        return rig.gesture(curl, 10 * (1 - kt), 20 + 55 * kt, 15 + 40 * kt)
    if escaped and t >= BREAK_AT:
        return mix(rig.fist(), rig.gesture([-22, -18, -18, -22], 24, -10, -5), (t - BREAK_AT) / 4)
    if escaped and t >= BREAK_AT - 30:
        k = (t - (BREAK_AT - 30)) / 30
        return rig.gesture([100 - 35 * k * (0.5 + 0.5 * math.sin(t * 1.3 + f * 1.7)) for f in range(4)], 4 * k, 75 - 20 * k, 55)
    sq = 4 * math.sin(t * 0.25)
    return rig.gesture([100 + sq] * 4, 0, 75, 55)


def right_wrist(t, escaped):
    pitch = 8 if t < DESCEND_AT else 8 - 14 * min(1, (t - DESCEND_AT) / 30) if t < GRAB_AT else -6
    roll, yaw = 3 * math.sin(t * 0.07), 0
    if escaped and BREAK_AT - 30 <= t < BREAK_AT:
        k = (t - (BREAK_AT - 30)) / 30
        roll += 7 * k * math.sin(t * 2.1)
        pitch += 5 * k * math.sin(t * 1.7)
    elif escaped and t >= BREAK_AT:
        pitch -= 18 * min(1, (t - BREAK_AT) / 4)
    elif not escaped and t >= GRAB_AT:
        yaw = 6 * math.sin(t * 0.05)
    return (pitch, yaw, roll)


def left(t, escaped):
    if t < GRAB_AT:
        return relaxed(t, 12)
    if escaped and t >= BREAK_AT:
        return mix(relaxed(t, 25), rig.gesture([55, 55, 50, 45], 2, 40, 30), (t - BREAK_AT) / 6)
    if not escaped and t >= END_AT - LIMP:
        return mix(relaxed(t, 25), rig.open_hand(18), (t - (END_AT - LIMP)) / 15)
    return mix(relaxed(t, 12), relaxed(t, 25), (t - GRAB_AT) / 10)


def clamp(bone, v):
    lim = spec.limits_for(bone)
    return [max(lim[i][0], min(lim[i][1], v[i])) for i in range(3)] if lim else list(v)


def main(out):
    result = {"format": spec.FORMAT, "note": "what the game does now, sampled every 2 ticks", "clips": {}}
    for name, (length, loops, _) in spec.CLIPS.items():
        start = START[name]
        escaped = name in ("right_struggle", "right_torn_open", "left_flinch")
        bones, wrist = {}, []
        ticks = list(range(0, length + 1, 2))
        if ticks[-1] != length:
            ticks.append(length)
        for tt in ticks:
            t = start + (tt % length if loops and tt == length else tt)
            if loops and tt == length:
                t = start  # (a loop ends where it starts)
            pose = right(t, escaped) if name.startswith("right") else left(t, escaped)
            for b in rig.ANIMATED:
                bones.setdefault(b, []).append([tt] + [round(v, 2) for v in clamp(b, pose.get(b, (0, 0, 0)))])
            w = right_wrist(t, escaped) if name.startswith("right") else (-12, 28, 0)
            wrist.append([tt] + [round(v, 2) for v in w])
        result["clips"][name] = {"length": length, "loop": loops, "wrist": wrist, "bones": bones}
    json.dump(result, open(out, "w"), indent=1)
    print("wrote", out)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "current_procedural.json")
