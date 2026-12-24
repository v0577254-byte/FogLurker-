"""The big one's animations, written out as a GeckoLib animation file.

Usage: python3 tools/geckolib/big_lurker_anims.py OUT.animation.json

The shipped file (assets/foglurker/rig/big_lurker.animation.json) then goes through tools/geckolib/dedup_keys.py, which
drops keys that change nothing and checks every animation old vs new before writing.

Every animation is a pose as a function of time on the skeleton from big_lurker_geo.py, built with forward and inverse
kinematics (hands and feet are placed on the ground and the limbs solved to reach them, so planted feet never slide), then
sampled into keyframes: rotations in degrees and positions in pixels, relative to the rest pose, exactly as GeckoLib and
Blockbench read them (bone rotation x y z as in the .geo.json, position x up-is-y z).

Locomotion cycles are one second long whatever their speed; each also says how far the body travels in one cycle
("foglurker:cycle_distance", model pixels), and the game plays it by distance travelled, not by time, so its steps always
match its real speed.

Model space as in big_lurker_geo.py: pixels, y down, ground at y = 24, front is -z.
"""
import json
import math
import sys

import numpy as np

import big_lurker_geo as G

BONES = G.all_bones()
N = len(BONES)
IDX = {b.name: i for i, b in enumerate(BONES)}
PARENT = [IDX[b.parent.name] if b.parent else -1 for b in BONES]
REST_ROT = np.array([b.rot for b in BONES], float)
REST_POS = np.array([b.pivot for b in BONES], float)
GROUND = G.GROUND
TAU = 2 * math.pi


def I(name):
    return IDX[name]


def euler(r):
    return G.euler(r)


def decompose(m):
    """Euler (x, y, z) of R = Rz Ry Rx."""
    y = math.asin(max(-1.0, min(1.0, -m[2, 0])))
    x = math.atan2(m[2, 1], m[2, 2])
    z = math.atan2(m[1, 0], m[0, 0])
    return np.array([x, y, z])


def smooth(t):
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def env(t, a, b, c, d):
    """0 before a, rising to 1 at b, 1 until c, back to 0 at d (smooth)."""
    if t < a or t > d:
        return 0.0
    if t < b:
        return smooth((t - a) / max(1e-6, b - a))
    if t <= c:
        return 1.0
    return 1 - smooth((t - c) / max(1e-6, d - c))


class Pose:
    def __init__(self):
        self.rot = REST_ROT.copy()
        self.pos = REST_POS.copy()

    # ---- forward kinematics
    def world_rot(self, i):
        r = euler(self.rot[i])
        return self.world_rot(PARENT[i]) @ r if PARENT[i] >= 0 else r

    def world_point(self, i, local):
        p = euler(self.rot[i]) @ np.array(local, float) + self.pos[i]
        return self.world_point(PARENT[i], p) if PARENT[i] >= 0 else p

    def pivot_world(self, i):
        return self.world_point(PARENT[i], self.pos[i]) if PARENT[i] >= 0 else self.pos[i].copy()

    def parent_rot(self, i):
        return self.world_rot(PARENT[i]) if PARENT[i] >= 0 else np.eye(3)

    # ---- setting rotations
    def set_world(self, i, w):
        self.rot[i] = decompose(self.parent_rot(i).T @ w)

    def aim_y(self, i, d, twist=0.0):
        """Points the bone's +y (limbs) along d (model space)."""
        d = np.array(d, float)
        d /= np.linalg.norm(d)
        l = self.parent_rot(i).T @ d
        self.rot[i] = [math.asin(max(-1, min(1, l[2]))), 0.0, math.atan2(-l[0], l[1])]
        if twist:
            self.rot[i] = decompose(euler(self.rot[i]) @ G.ry(twist))

    def aim_z(self, i, d, roll=0.0):
        """Points the bone's -z (spine, neck, head) along d (model space)."""
        d = np.array(d, float)
        d /= np.linalg.norm(d)
        l = self.parent_rot(i).T @ d
        self.rot[i] = [math.asin(max(-1, min(1, l[1]))), math.atan2(-l[0], -l[2]), 0.0]
        if roll:
            self.rot[i] = decompose(euler(self.rot[i]) @ G.rz(roll))

    def aim_back(self, i, d):
        """Points the bone's +z (the tail) along d (model space)."""
        d = np.array(d, float)
        d /= np.linalg.norm(d)
        l = self.parent_rot(i).T @ d
        self.rot[i] = [math.asin(max(-1, min(1, -l[1]))), math.atan2(l[0], l[2]), 0.0]

    def turn(self, i, x=0.0, y=0.0, z=0.0):
        """Turns a bone in its own frame (after its rotation)."""
        self.rot[i] = decompose(euler(self.rot[i]) @ euler([x, y, z]))

    def turn_world(self, i, x=0.0, y=0.0, z=0.0):
        """Turns a bone about the model's axes (through its pivot)."""
        self.set_world(i, euler([x, y, z]) @ self.world_rot(i))

    def ik(self, upper, lower, end, target, pole):
        """Two-bone IK: upper and lower are aimed so lower's end (the pivot of end) lands on target."""
        s = self.pivot_world(upper)
        l1 = REST_POS[lower][1]
        l2 = REST_POS[end][1]
        t = np.array(target, float)
        v = t - s
        d = np.linalg.norm(v)
        d = min(max(d, abs(l1 - l2) + 0.01), l1 + l2 - 0.01)
        u = v / np.linalg.norm(v)
        a = (l1 * l1 + d * d - l2 * l2) / (2 * d)
        h = math.sqrt(max(0.0, l1 * l1 - a * a))
        p = np.array(pole, float)
        p = p - (p @ u) * u
        p /= np.linalg.norm(p)
        elbow = s + a * u + h * p
        self.aim_y(upper, elbow - s)
        self.aim_y(lower, s + u * d - elbow)


# ------------------------------------------------------------------ the rest pose's contact points
REST = Pose()
SIDES = (("r", -1), ("l", 1))
WRIST = {n: REST.pivot_world(I("hand_" + n)) for n, _ in SIDES}
ANKLE = {n: REST.pivot_world(I("foot_" + n)) for n, _ in SIDES}
ELBOW = {n: REST.pivot_world(I("forearm_" + n)) for n, _ in SIDES}
KNEE = {n: REST.pivot_world(I("shin_" + n)) for n, _ in SIDES}
SHOULDER = {n: REST.pivot_world(I("arm_" + n)) for n, _ in SIDES}
HIP = {n: REST.pivot_world(I("leg_" + n)) for n, _ in SIDES}


def plant_hand(P, n, s, target, lift=0.0, curl=0.0, pole=None):
    """Puts a hand's wrist on target: forearm and upper arm solved, the hand flat (or tipped and curled while lifted)."""
    pole = pole if pole is not None else (ELBOW[n] - SHOULDER[n]) + np.array([0, -4.0, 0])
    P.ik(I("arm_" + n), I("forearm_" + n), I("hand_" + n), target, pole)
    P.aim_y(I("hand_" + n), (s * 0.05, 0.35 + lift * 0.9, -1.0))
    for k in range(4):
        P.rot[I("finger_%s%d" % (n, k))][0] += curl * (0.5 if k == 3 else 0.7)
        P.rot[I("finger_%s%d_end" % (n, k))][0] += curl * 0.6


def plant_foot(P, n, s, target, lift=0.0, curl=0.0, pole=None):
    pole = pole if pole is not None else (KNEE[n] - HIP[n]) + np.array([0, -4.0, 0])
    P.ik(I("leg_" + n), I("shin_" + n), I("foot_" + n), target, pole)
    P.aim_y(I("foot_" + n), (0, 0.12 + lift * 1.2, -1.0))
    for k in range(3):
        P.rot[I("toe_%s%d" % (n, k))][0] += curl * 0.6


# ------------------------------------------------------------------ the tail
TAIL = [I("tail%d" % k) for k in range(len(G.TAIL))]
TAIL_LEN = [t[2] for t in G.TAIL]
TAIL_HALF = [t[1] / 2 for t in G.TAIL]


def tail_pose(P, wave_phase, sway=0.15, droop=0.9, hang=False, curl=0.0, clearance=0.0):
    """Lays the tail from the hips: down to the ground and along it behind (dragging), swinging in a wave that runs
    down it from the root to the tip. Hanging, it hangs (toward the model's -y, the world's down once it is flipped)."""
    n = len(TAIL)
    spec = []
    for k in range(n):
        f = (k + 1) / n
        side = sway * math.sin(TAU * wave_phase - k * 0.9) * (0.3 + f) + curl * f
        spec.append((-droop if hang else droop, side))
    dirs = G.drape(P.pivot_world(TAIL[0]), spec, TAIL_LEN, TAIL_HALF, -1e9 if hang else GROUND - clearance)
    for i, d in zip(TAIL, dirs):
        P.aim_back(i, d)


# ------------------------------------------------------------------ the crawl family (idle, stalk, walk, sprint, crouch, alert)
def crawl(phase, t, stride=0.0, lift=0.0, duty=0.65, offsets=(0.75, 0.25, 0.5, 0.0), low=0.0, flex=0.0, bob=0.0,
          roll=0.0, neck=0.0, head=0.0, jaw=0.0, reach=0.0, hesitate=0.0, breathe=0.0, gallop=0.0, tuck=0.0,
          tail_sway=0.12, tail_droop=0.9, tail_phase=None):
    """One crawling pose. offsets: arm_r, arm_l, leg_r, leg_l phase offsets. low: how far it sinks (px)."""
    P = Pose()
    pel, bel, che = I("pelvis"), I("belly"), I("chest")
    ph = TAU * phase
    # body: sunk low, bobbing (twice a cycle at a walk, once at a gallop), the spine bending and rolling
    bob_y = bob * (math.sin(2 * ph) * (1 - gallop) + math.sin(ph + 0.6) * gallop)
    P.pos[pel][1] += low + bob_y + breathe * 0.25 * math.sin(TAU * t / 3.2)
    P.rot[pel][2] += roll * math.sin(ph)
    P.rot[bel][0] += flex * math.sin(ph) * 0.6 + breathe * 0.015 * math.sin(TAU * t / 3.2)
    P.rot[che][0] += flex * math.sin(ph + 0.7) * 0.5 - low * 0.008
    P.rot[che][2] -= roll * math.sin(ph) * 0.7
    P.pos[che][1] -= breathe * 0.3 * math.sin(TAU * t / 3.2 + 0.5)
    # neck and head: carried low and forward, steadier than the body (it keeps its eyes on you)
    P.rot[I("neck")][0] += neck - bob_y * 0.02
    P.rot[I("neck2")][0] += neck * 0.5
    P.rot[I("head")][0] += head - neck * 0.9 + bob_y * 0.03
    P.rot[I("jaw")][0] += jaw
    # limbs: each hand and foot planted while the body passes over it, then lifted and swung forward
    for k, (n, s) in enumerate(SIDES):
        for limb, base, off in (("arm", WRIST[n], offsets[k]), ("leg", ANKLE[n], offsets[2 + k])):
            ph_l = (phase + off) % 1.0
            if ph_l < duty:
                u = ph_l / duty
                dz, dy, up = (u - 0.5) * stride, 0.0, 0.0
            else:
                u = (ph_l - duty) / (1 - duty)
                if hesitate:   # a stalker's paw: up, held in the air a moment, then placed
                    u = 0.5 * smooth(u / 0.4) if u < 0.4 else (0.5 if u < 0.4 + hesitate else 0.5 + 0.5 * smooth((u - 0.4 - hesitate) / (0.6 - hesitate)))
                e = smooth(u)
                dz = (0.5 - e) * stride
                up = math.sin(math.pi * u)
                dy = -lift * up
            target = base + np.array([s * (reach * up * 1.5), dy, dz - (reach if limb == "arm" else tuck * -1.0)])
            target[1] = min(target[1], GROUND - (3.2 if limb == "arm" else 1.6))
            if limb == "arm":
                plant_hand(P, n, s, target, lift=up * 0.6, curl=0.15 + up * 0.5)
            else:
                plant_foot(P, n, s, target, lift=up * 0.5, curl=up * 0.6)
    # the tail drags behind, swinging from side to side with the stride (or slowly, standing still)
    tail_pose(P, phase if tail_phase is None else tail_phase, sway=tail_sway, droop=tail_droop)
    keep_head_up(P)
    return P


def keep_head_up(P, margin=0.6):
    """Never lets the jaw or the snout go into the ground: lifts the neck just enough."""
    for _ in range(12):
        low = max(P.world_point(I("jaw"), (0, 2, -19))[1], P.world_point(I("upper_jaw"), (0, 4.5, -13))[1],
                  P.world_point(I("head"), (0, 1.5, -7))[1])
        if low <= GROUND - margin:
            return
        P.rot[I("neck")][0] -= 0.06


IDLE_LEN = 4.0


def idle(t):
    P = crawl(0, t, low=0.5, breathe=1.0, jaw=0.06 * math.sin(TAU * t / IDLE_LEN * 2) + 0.03, tail_phase=t / IDLE_LEN,
              tail_sway=0.10)
    # the head drifts and tilts; one finger, then another, lifts and taps
    P.turn(I("neck"), y=0.10 * math.sin(TAU * t / IDLE_LEN))
    P.turn(I("head"), z=0.10 * math.sin(TAU * t / IDLE_LEN + 1.3), x=0.05 * math.sin(TAU * t / IDLE_LEN * 2))
    for n, start in (("r", 1.0), ("l", 2.6)):
        tap = env(t, start, start + 0.15, start + 0.35, start + 0.55)
        P.rot[I("finger_%s1" % n)][0] -= 0.5 * tap
        P.rot[I("finger_%s1_end" % n)][0] -= 0.3 * tap
    return P


def stalk(phase, t):
    return crawl(phase, t, stride=10, lift=3.0, duty=0.72, low=3.0, flex=0.04, bob=0.25, roll=0.03, neck=0.22, head=0.05,
                 jaw=0.15, hesitate=0.25, tuck=3.0, tail_sway=0.08, offsets=(0.75, 0.25, 0.5, 0.0))


def walk(phase, t):
    return crawl(phase, t, stride=15, lift=4.0, duty=0.62, low=0.5, flex=0.05, bob=0.5, roll=0.04, neck=0.10, jaw=0.1,
                 tail_sway=0.18, offsets=(0.75, 0.25, 0.5, 0.0))


def sprint(phase, t):
    return crawl(phase, t, stride=28, lift=6.0, duty=0.38, low=1.5, flex=0.22, bob=1.6, roll=0.02, neck=0.32, head=-0.05,
                 jaw=0.55, reach=2.5, gallop=1.0, tail_sway=0.10, tail_droop=0.25, offsets=(0.0, 0.08, 0.52, 0.6))


def crouch(t):
    P = crawl(0, t, low=4.0, neck=0.30, head=-0.15, jaw=0.12, tuck=5.0, tail_phase=t / 2.0, tail_sway=0.05)
    tremble = math.sin(TAU * t * 7.3) * 0.012
    for n, _ in SIDES:
        for k in range(4):
            P.rot[I("finger_%s%d" % (n, k))][0] += 0.25 + tremble
    P.turn(I("head"), z=0.06 * math.sin(TAU * t / 2.0))
    return P


def alert(t):
    P = crawl(0, t, low=-2.0, neck=-0.25, head=0.05, jaw=0.02, breathe=0.4, tail_phase=t / 2.0, tail_sway=0.04)
    P.aim_z(I("neck"), (0, -0.55, -1.0))
    P.aim_z(I("neck2"), (0, -0.25, -1.0))
    P.aim_z(I("head"), (0.0, 0.05, -1.0), roll=0.12 + 0.08 * math.sin(TAU * t / 2.0))
    return P


# ------------------------------------------------------------------ one-shots: bite, hurt, death, swipe
def bite(t):
    """0.6 s: draws its head back with the jaws gaping, lunges, snaps shut, recovers. The front hands stay put."""
    P = crawl(0, t, low=1.0)
    back = env(t, 0.0, 0.2, 0.22, 0.3)
    lunge = env(t, 0.22, 0.32, 0.38, 0.6)
    gape = env(t, 0.0, 0.18, 0.26, 0.33)
    P.pos[I("pelvis")][2] += 3 * back - 4 * lunge
    P.pos[I("pelvis")][1] += 1.5 * lunge
    P.rot[I("chest")][0] += -0.12 * back + 0.18 * lunge
    P.rot[I("neck")][0] += -0.35 * back + 0.25 * lunge
    P.rot[I("head")][0] += -0.35 * back + 0.35 * lunge
    P.rot[I("jaw")][0] += 0.75 * gape - 0.4 * lunge * (1 - gape)
    P.rot[I("upper_jaw")][0] -= 0.25 * gape
    for n, s in SIDES:
        plant_hand(P, n, s, WRIST[n], curl=0.2 + 0.4 * lunge)
        plant_foot(P, n, s, ANKLE[n])
    return P


def hurt(t):
    """0.5 s: flinches back and sideways, head thrown up, mouth wide, knees buckling."""
    k = env(t, 0.0, 0.06, 0.12, 0.5)
    P = crawl(0, t, low=2.5 * k)
    P.pos[I("pelvis")][2] += 2.5 * k
    P.rot[I("pelvis")][2] += 0.12 * k
    P.rot[I("chest")][2] -= 0.15 * k
    P.rot[I("neck")][0] -= 0.4 * k
    P.turn(I("head"), x=-0.3 * k, y=0.45 * k, z=-0.25 * k)
    P.rot[I("jaw")][0] += 0.7 * k
    P.rot[I("upper_jaw")][0] -= 0.2 * k
    for n, s in SIDES:
        plant_hand(P, n, s, WRIST[n], curl=0.6 * k)
        plant_foot(P, n, s, ANKLE[n])
    return P


DEATH_LEN = 1.0


def death(t):
    """1 s: rears back screaming, then collapses onto its side, limbs folding in, a last twitch."""
    rear = env(t, 0.0, 0.25, 0.32, 0.5)
    fall = smooth((t - 0.32) / 0.45)
    P = crawl(0, t, low=fall * 14.0)
    P.rot[I("pelvis")][2] += 1.35 * fall
    P.rot[I("chest")][0] -= 0.35 * rear
    P.rot[I("neck")][0] -= 0.7 * rear - 0.4 * fall
    P.rot[I("head")][0] -= 0.6 * rear - 0.3 * fall
    P.rot[I("jaw")][0] += 1.0 * rear + 0.5 * fall
    P.rot[I("upper_jaw")][0] -= 0.3 * rear
    twitch = env(t, 0.85, 0.88, 0.9, 0.95)
    for n, s in SIDES:
        # limbs fold in to the body as it falls
        P.aim_y(I("arm_" + n), (s * 0.6 * (1 - fall) + s * 0.1, -0.4 + 1.0 * fall, -1.0))
        P.rot[I("forearm_" + n)][0] += 1.6 * fall
        P.rot[I("leg_" + n)][0] += 0.4 * fall
        P.rot[I("shin_" + n)][0] -= 0.8 * fall
        for k in range(4):
            P.rot[I("finger_%s%d" % (n, k))][0] += 0.9 * fall + 0.6 * twitch * (n == "r")
    P.rot[I("arm_r")][2] += 0.3 * twitch
    tail_pose(P, 0.0, sway=0.0, curl=0.6 * fall)
    return P


def swipe(p):
    """The crawling kick, p 0 to 1: the right arm draws back, then sweeps through in a long arc, then settles."""
    P = crawl(0, 0, low=1.0)
    w = WRIST["r"]
    if p < 0.35:
        k = smooth(p / 0.35)
        target = w + np.array([-3 * k, -12 * k, 10 * k])
    elif p < 0.6:
        k = smooth((p - 0.35) / 0.25)
        target = w + np.array([-3 + 13 * k, -12 + 6 * k, 10 - 28 * k])
    else:
        k = smooth((p - 0.6) / 0.4)
        target = w + np.array([10 * (1 - k), -6 * (1 - k), -18 * (1 - k)])
    plant_hand(P, "r", -1, target, lift=0.5, curl=0.8 if 0.35 < p < 0.6 else 0.3)
    P.rot[I("chest")][2] += 0.12 * math.sin(math.pi * p)
    P.rot[I("jaw")][0] += 0.5 * math.sin(math.pi * p)
    return P


# ------------------------------------------------------------------ risen: stand, stand walk, kick, hang, lie
def stand(phase, t, stride=0.0, lift=0.0):
    """Risen on its hind legs, leaning forward, its long arms hanging to its ankles, its head drooping and tilted."""
    P = Pose()
    pel = I("pelvis")
    breathe = math.sin(TAU * t / 3.6)
    P.rot[pel] = [-1.32, 0, 0.03 * math.sin(TAU * phase) * (stride > 0)]
    P.rot[I("belly")] = [0.08 + 0.01 * breathe, 0, 0]
    P.rot[I("chest")] = [0.10, 0, 0]
    # legs: hips over the feet, knees a little bent, the feet flat (or stepping)
    reach = 0.92 * (REST_POS[I("shin_r")][1] + REST_POS[I("foot_r")][1])
    hip_local = REST_POS[I("leg_r")]
    off = (euler(P.rot[pel]) @ hip_local)[1]
    ankle_y = GROUND - 1.6
    P.pos[pel] = [0, ankle_y - reach - off - 0.3 * breathe, 4]
    lifted = {}
    for k, (n, s) in enumerate(SIDES):
        hip = P.pivot_world(I("leg_" + n))
        ph_l = (phase + 0.5 * k) % 1.0
        duty = 0.6
        if ph_l < duty:
            u = ph_l / duty
            dz, dy, up = (u - 0.5) * stride, 0.0, 0.0
        else:
            u = (ph_l - duty) / (1 - duty)
            dz, up = (0.5 - smooth(u)) * stride, math.sin(math.pi * u)
            dy = -lift * up
        lifted[n] = up
        target = np.array([hip[0] + s * 1.0, ankle_y + dy, hip[2] + 1.0 + dz])
        plant_foot(P, n, s, target, lift=up * 0.4, curl=up * 0.4, pole=(s * 0.2, 0.0, -1.0))
    # neck out forward from the top of the chest, the head hanging off it and crooked
    P.aim_z(I("neck"), (0, -0.05, -1.0))
    P.aim_z(I("neck2"), (0, 0.55, -1.0))
    P.aim_z(I("head"), (0, 1.0, -0.55), roll=0.45 + 0.08 * math.sin(TAU * t / 5.0))
    P.rot[I("jaw")][0] += 0.25 + 0.06 * math.sin(TAU * t / 2.2)
    tail_pose(P, phase if stride else t / 3.6, sway=0.14 if stride else 0.06, droop=5.0)
    # arms hang straight down past the knees, swinging against the stride
    for k, (n, s) in enumerate(SIDES):
        sw = 0.22 * (lifted[SIDES[1 - k][0]] - lifted[n]) + 0.03 * breathe
        P.aim_y(I("arm_" + n), (s * 0.16, 1.0, -0.06 - sw))
        P.aim_y(I("forearm_" + n), (s * 0.05, 1.0, 0.04 - sw * 1.3))
        P.aim_y(I("hand_" + n), (s * 0.02, 1.0, 0.18))
        for f in range(4):
            P.rot[I("finger_%s%d" % (n, f))][0] += 0.35
            P.rot[I("finger_%s%d_end" % (n, f))][0] += 0.25
    return P


def stand_idle(t):
    return stand(0, t)


def stand_walk(phase, t):
    return stand(phase, t, stride=16, lift=6)


def kick(p):
    """Standing, p 0 to 1: the right leg draws back with the knee bent, punts through low and up, follows through, comes
    back down. Its arms fling back at the strike and its jaw gapes."""
    P = stand(0, 0)
    hip = P.pivot_world(I("leg_r"))
    base = np.array([hip[0] - 1, GROUND - 1.6, hip[2] + 1])
    if p < 0.35:
        k = smooth(p / 0.35)
        target = base + np.array([0, -14 * k, 14 * k])
    elif p < 0.55:
        k = smooth((p - 0.35) / 0.2)
        target = base + np.array([0, -14 + 4 * k, 14 - 44 * k])
    elif p < 0.7:
        target = base + np.array([0, -10, -30])
    else:
        k = smooth((p - 0.7) / 0.3)
        target = base + np.array([0, -10 * (1 - k), -30 * (1 - k)])
    plant_foot(P, "r", -1, target, lift=0.6, pole=(-0.2, 0.0, -1.0))
    strike = math.sin((p - 0.35) / 0.45 * math.pi) if 0.35 <= p < 0.8 else 0.0
    for n, _ in SIDES:
        P.rot[I("arm_" + n)][0] += 0.55 * strike
    P.rot[I("pelvis")][0] += 0.08 * strike
    P.rot[I("jaw")][0] += 0.5 * strike
    return P


def hang(t):
    """Hanging under a branch (the game turns it upside down): hands and feet in the leaves, arms and legs spread wide,
    the body below them, the neck pointing at whoever walks underneath, the face level, the jaw gaping."""
    P = Pose()
    sway = math.sin(TAU * t / 4.0) * 0.05
    pel = I("pelvis")
    P.pos[pel] = [0, GROUND - 30, 12]
    P.rot[pel] = [0, 0, sway]
    P.rot[I("belly")] = [0, 0, 0]
    P.rot[I("chest")] = [0, 0, -sway * 0.5]
    for n, s in SIDES:
        plant_hand(P, n, s, np.array([s * 15, GROUND - 3.2, -16]), curl=0.7, pole=(s * 1.0, -1.0, 0.0))
        P.aim_y(I("hand_" + n), (s * 0.1, 1.0, -0.3))
        plant_foot(P, n, s, np.array([s * 12, GROUND - 1.6, 22]), curl=0.6, pole=(s * 1.0, -1.0, -0.3))
        P.aim_y(I("foot_" + n), (0, 1.0, -0.3))
    P.aim_z(I("neck"), (0, -1.0, -0.35))
    P.aim_z(I("neck2"), (0, -1.0, -0.1))
    P.aim_z(I("head"), (0, -0.1, -1.0), roll=0.35 + 0.06 * math.sin(TAU * t / 3.0))
    P.rot[I("jaw")][0] += 0.45 + 0.05 * math.sin(TAU * t / 1.4)
    P.rot[I("upper_jaw")][0] -= 0.1
    tail_pose(P, t / 4.0, sway=0.08, droop=2.5, hang=True)
    return P


def lie(t):
    """Lying in cover: belly on the ground, arms and legs folded flat beside it like a mantis, chin on the ground."""
    P = Pose()
    breathe = math.sin(TAU * t / 4.0)
    pel = I("pelvis")
    P.pos[pel] = [0, GROUND - 3.6 - 0.12 * breathe, 12]
    P.rot[pel] = [0, 0, 0]
    P.rot[I("belly")] = [0.0, 0, 0]
    P.rot[I("chest")] = [0.0 + 0.01 * breathe, 0, 0]
    P.aim_z(I("neck"), (0, 0.08, -1.0))
    P.aim_z(I("neck2"), (0, 0.02, -1.0))
    P.aim_z(I("head"), (0, 0.0, -1.0), roll=0.12)
    P.rot[I("jaw")][0] -= 0.3
    for n, s in SIDES:
        P.aim_y(I("arm_" + n), (s * 0.35, 0.02, -1.0))
        P.aim_y(I("forearm_" + n), (s * -0.12, 0.0, 1.0))
        P.aim_y(I("hand_" + n), (s * 0.3, 0.0, -1.0))
        P.aim_y(I("leg_" + n), (s * 0.4, 0.0, -1.0))
        P.aim_y(I("shin_" + n), (s * -0.08, 0.0, 1.0))
        P.aim_y(I("foot_" + n), (0, 0.0, 1.0))
    tail_pose(P, t / 4.0, sway=0.03, droop=0.5, curl=0.7)
    return P


# ------------------------------------------------------------------ tracking and threat displays
def look_up(t):
    P = Pose()
    P.rot[I("neck")][0] -= 0.53 * smooth(t / 0.85)
    P.rot[I("neck2")][0] -= 0.37 * smooth((t - 0.17) / 0.85)
    tip = smooth((t - 0.40) / 0.80)
    P.rot[I("head")][0] -= 0.46 * tip + 0.075 * env(t, 0.80, 1.08, 1.10, 1.43)
    P.rot[I("head")][2] += 0.07 * tip
    P.rot[I("jaw")][0] += 0.28 * smooth((t - 0.84) / 0.64)
    return P


def tail_drag(t):
    P = Pose()
    phase = t / 2.0
    tail_pose(P, phase + 0.045 * math.sin(TAU * phase), sway=0.36)
    # Two distinct snags in the repeat, first a scrape and then a shorter hop.
    flick = 0.23 * env(t, 0.32, 0.47, 0.48, 0.72) + 0.39 * env(t, 1.46, 1.56, 1.58, 1.80)
    P.turn(TAIL[-2], x=0.32 * flick)
    P.turn(TAIL[-1], x=0.13 + flick)
    return P


def tail_wag(t):
    P = Pose()
    phase = TAU * t / 2.4
    spec = []
    for k in range(len(TAIL)):
        wave = math.sin(phase - 0.48 * k)
        side = (0.72 + 0.10 * k) * wave
        lift = math.sin(math.pi * k / 6) * (0.60 + 0.25 * wave)
        spec.append((0.95 - lift, side))
    dirs = G.drape(P.pivot_world(TAIL[0]), spec, TAIL_LEN, TAIL_HALF, GROUND)
    for i, d in zip(TAIL, dirs):
        P.aim_back(i, d)
    P.turn(TAIL[-1], x=0.25, y=0.48 * math.sin(phase - 2.9) ** 3)
    return P


def tail_whip(t):
    P = Pose()
    for k, i in enumerate(TAIL):
        u = t - 0.020 * k
        preload = env(u, 0, 0.085, 0.09, 0.19)
        lash = env(u, 0.09, 0.205, 0.218, 0.36)
        rebound = env(u, 0.245, 0.35, 0.36, 0.48)
        P.turn(i, y=(0.80 + 0.09 * k) * (-0.17 * preload + 0.46 * lash - 0.22 * rebound),
               x=0.045 * lash)
    return P


def head_tilt(t):
    P = Pose()
    P.rot[I("neck2")][2] += 0.33 * smooth(t / 1.12)
    lean = smooth((t - 0.12) / 1.18)
    P.rot[I("head")][2] += 0.72 * lean + 0.085 * env(t, 1.65, 1.72, 1.73, 1.84)
    P.rot[I("jaw")][0] += 0.12 * smooth((t - 0.70) / 0.75)
    return P


def sniff(t):
    P = Pose()
    phase = TAU * t / 1.6
    sweep = math.sin(phase)
    intake = ((1 + math.cos(4 * phase + 0.55 * math.sin(phase))) / 2) ** 3
    P.rot[I("neck")] += [0.83, 0.20 * sweep, 0]
    P.rot[I("neck2")] += [0.09, 0.13 * math.sin(phase - 0.28), 0]
    P.rot[I("head")] += [-0.38 - 0.07 * intake, 0.09 * sweep, 0.04 * sweep]
    P.rot[I("jaw")][0] -= 0.28 + 0.07 * intake
    P.rot[I("upper_jaw")][0] -= 0.055 * intake
    return P


def level_limb(P, i, direction):
    """Keep the palm or sole level across its width as the elbow or knee turns."""
    axis = np.asarray(direction, dtype=float)
    axis /= np.linalg.norm(axis)
    lateral = np.array([1., 0., 0.]) - axis[0] * axis
    lateral /= np.linalg.norm(lateral)
    P.set_world(i, np.column_stack((lateral, axis, np.cross(lateral, axis))))


def steady_chain(P, n, upper, lower, end):
    # IK gives the joint locations. Preserve them while removing axial roll
    # near a fully folded joint, where the aim solver has no preferred twist.
    joints = [I(part + "_" + n) for part in (upper, lower, end)]
    directions = [P.world_rot(i)[:, 1] for i in joints]
    for i, d in zip(joints, directions):
        level_limb(P, i, d)


def flat_toes(P, n, s, pitch):
    for k in range(3):
        P.aim_y(I("toe_%s%d" % (n, k)), (s * (1 - k) * 0.29, pitch, -1))


def dig(t):
    P = Pose()
    dive = smooth(t / 0.23)
    finish = smooth((t - 1.68) / 0.32)
    work = env(t, 0, 0.16, 1.63, 1.91)
    phase = TAU * (2.90 * t + 0.085 * math.sin(5.5 * t))
    P.pos[I("pelvis")][1] -= 2.9 * dive
    P.rot[I("pelvis")][0] += 0.24 * dive
    P.rot[I("belly")][0] += 0.16 * dive
    P.rot[I("chest")][2] += 0.09 * math.sin(phase) * work
    P.rot[I("neck")][0] += 0.16 * dive
    P.rot[I("head")][0] -= 0.15 * dive - 0.07 * finish
    P.rot[I("jaw")][0] -= 0.42 * dive
    for k, (n, s) in enumerate(SIDES):
        a = phase + k * math.pi
        pull = math.sin(a) * work
        recovery = (1 - math.cos(a)) / 2
        wrist = [s * (14 + 2 * pull - 4 * finish), 18 - 6 * recovery * work + 3 * finish,
                 -40 + 10 * pull - 9 * finish]
        plant_hand(P, n, s, wrist, pole=(s, -0.5, 0.15))
        steady_chain(P, n, "arm", "forearm", "hand")
        level_limb(P, I("hand_" + n), (s * 0.09, 0.10, -1))
        for f in range(4):
            finger = I("finger_%s%d" % (n, f))
            P.rot[finger][0] -= 0.24
            P.rot[I("finger_%s%d_end" % (n, f))][0] += 0.38 * work * (1 - recovery)
        kick = ((1 + math.sin(a - 0.55)) / 2) ** 2 * work
        plant_foot(P, n, s, (s * 9, 21.8 - 4 * kick, 14 + 9 * kick), lift=0.10 * kick)
        steady_chain(P, n, "leg", "shin", "foot")
        flat_toes(P, n, s, 0.05 + 0.20 * kick)
    tail_pose(P, 1.6 * t, sway=0.16 + 0.80 * work, droop=0.82, clearance=0.55)
    P.turn(TAIL[-1], x=0.17)
    return P


def scream(t):
    P = idle(0)
    rear = env(t, 0, 0.37, 0.89, 1.48)
    cry = env(t, 0.15, 0.44, 0.95, 1.30)
    thrust = env(t, 0.48, 0.65, 0.90, 1.28)
    shake = math.sin(TAU * 7 * t) * env(t, 0.38, 0.53, 0.86, 1.10)
    P.pos[I("pelvis")][1] -= 2.2 * rear
    P.rot[I("pelvis")][0] -= 0.33 * rear
    P.rot[I("belly")][0] -= 0.29 * rear
    P.rot[I("chest")] += [-0.24 * rear, 0, 0.055 * shake]
    P.rot[I("neck")][0] += -0.35 * rear + 0.60 * thrust
    P.rot[I("head")] += [-0.26 * rear + 0.54 * thrust, 0.04 * shake, 0]
    P.rot[I("jaw")][0] += 1.04 * cry
    P.rot[I("upper_jaw")][0] -= 0.38 * cry
    for n, s in SIDES:
        wrist = WRIST[n] + np.array([s * 19, -36, 9]) * rear
        plant_hand(P, n, s, wrist, curl=-0.35 * rear)
        for f in range(4):
            P.rot[I("finger_%s%d" % (n, f))][2] += s * (1.5 - f) * 0.15 * cry
        plant_foot(P, n, s, ANKLE[n] - [0, 0.6, 0])
        flat_toes(P, n, s, 0.05)
    tail_pose(P, t / 1.5, sway=0.10 + 0.30 * rear)
    return P


def stand_up(t):
    start, end = idle(0), stand_idle(0)
    if t <= 0:
        return start
    if t >= 1.6:
        return end
    P = Pose()
    # Local joints unfold in sequence. Counter-pitch keeps the skull drooped
    # while the shoulders rise underneath it.
    windows = {"pelvis": (0.00, 1.24), "belly": (0.18, 1.27), "chest": (0.34, 1.38),
               "neck": (0.52, 1.44), "neck2": (0.73, 1.50), "head": (0.91, 1.60)}
    for i, bone in enumerate(BONES):
        a, b = windows.get(bone.name, (0.04, 1.52))
        w = smooth((t - a) / (b - a))
        P.pos[i] = start.pos[i] + w * (end.pos[i] - start.pos[i])
        P.rot[i] = start.rot[i] + w * wrap(end.rot[i] - start.rot[i])
    P.rot[I("neck")][0] += 0.37 * env(t, 0.08, 0.62, 0.78, 1.45)
    # Release the wrists as the shoulders pass above them. Blend towards
    # their final hanging offsets in world space, keeping the elbows loose.
    w = smooth((t - 0.12) / 1.32)
    for n, s in SIDES:
        upper, lower = I("arm_" + n), I("forearm_" + n)
        for joint in (upper, lower):
            down = end.world_rot(joint)[:, 1]
            direction = (1 - w) * start.world_rot(joint)[:, 1] + w * down
            P.aim_y(joint, direction)
    tail_pose(P, 0, sway=0.10 - 0.04 * w, droop=0.9 + 4.1 * w)
    return P


UNDER_STRIDE, UNDER_DUTY = 10.0, 0.65


def crawl_under(t):
    P = Pose()
    phase = t / 1.2
    wave = math.sin(TAU * phase)
    P.pos[I("pelvis")][1] = 17.6 + 0.17 * math.cos(2 * TAU * phase)
    P.rot[I("pelvis")] = [0.01, 0.04 * wave, 0.02 * wave]
    P.rot[I("belly")] = [0.045, -0.06 * wave, 0]
    P.rot[I("chest")] = [-0.08, 0.04 * wave, 0]
    P.aim_z(I("neck"), (0.06 * wave, 0.02, -1))
    P.aim_z(I("neck2"), (0, 0.08, -1))
    P.aim_z(I("head"), (0, -0.05, -1), roll=0.07)
    P.rot[I("jaw")][0] -= 0.39
    for k, (n, s) in enumerate(SIDES):
        for arm in (True, False):
            p = (phase + 0.5 * k + (0 if arm else 0.53)) % 1
            if p < UNDER_DUTY:
                dz = UNDER_STRIDE * (p / UNDER_DUTY - 0.5)
                up = 0
            else:
                u = (p - UNDER_DUTY) / (1 - UNDER_DUTY)
                # Match stance velocity at toe-off and at the next contact.
                dz = UNDER_STRIDE * (0.5 - smooth(u) + (u - smooth(u)) * (1 - UNDER_DUTY) / UNDER_DUTY)
                up = math.sin(math.pi * u) ** 2
            if arm:
                plant_hand(P, n, s, (s * (17 + up), 20.8 - 1.8 * up, -39 + dz),
                           pole=(s, -0.12, 0.1))
                steady_chain(P, n, "arm", "forearm", "hand")
                level_limb(P, I("hand_" + n), (s * 0.1, -0.12, -1))
                for f in range(4):
                    P.rot[I("finger_%s%d_end" % (n, f))][0] -= 0.50 - 0.20 * up
            else:
                plant_foot(P, n, s, (s * 10, 21.8 - 2 * up, 33 + dz),
                           pole=(s, -0.06, -0.25))
                steady_chain(P, n, "leg", "shin", "foot")
                flat_toes(P, n, s, 0.06 + 0.16 * up)
    tail_pose(P, phase, sway=0.18, clearance=0.38)
    P.turn(TAIL[-1], x=0.13)
    return P


# ------------------------------------------------------------------ leap, climb and high swipe
def between(a, b, weight):
    if weight <= 0:
        return a
    if weight >= 1:
        return b
    P = Pose()
    P.pos = a.pos + weight * (b.pos - a.pos)
    P.rot = a.rot + weight * wrap(b.rot - a.rot)
    return P


def folded_crawl(depth, shock=0.0, rear_lift=0.0, coil=False):
    """Absorb weight through planted claws. Fold the elbows above the shoulders."""
    P = Pose()
    P.pos[I("pelvis")][1] = 5.5 + (14.2 if coil else 12.0) * depth
    P.rot[I("pelvis")][0] = 0.02 + 0.005 * shock
    P.rot[I("belly")][0] = 0.055 * depth
    P.rot[I("chest")][0] = (-0.25 if coil else -0.07) * depth
    if coil:
        P.pos[I("chest")][1] -= 0.75
    P.aim_z(I("neck"), (0, -0.05, -1))
    P.aim_z(I("neck2"), (0, 0.04, -1))
    P.aim_z(I("head"), (0, -0.06, -1), roll=0.035)
    P.rot[I("jaw")][0] -= 0.38
    for n, s in SIDES:
        plant_hand(P, n, s, (s * 14, 19.2, -48), pole=(s * 0.8, -1, 0.12))
        level_limb(P, I("hand_" + n), (s * 0.10, -0.07, -1))
        for f in range(4):
            P.rot[I("finger_%s%d" % (n, f))][0] -= 0.12
            P.rot[I("finger_%s%d_end" % (n, f))][0] += 0.12 * depth
        plant_foot(P, n, s, (s * 9, 21.7 - rear_lift, 28), pole=(s * 0.75, -1, -0.72))
        level_limb(P, I("foot_" + n), (0, 0.12, -1))
        flat_toes(P, n, s, 0.12)
    tail_pose(P, 0.12 * shock, sway=0.12, droop=0.55, clearance=0.65)
    P.turn(TAIL[-1], x=0.14)
    return P


def swing_limb(P, i, direction):
    """Swing the rest frame towards the target, retaining the rig's original twist."""
    rest = REST.world_rot(i)
    start = rest[:, 1]
    end = np.array(direction, dtype=float)
    end /= np.linalg.norm(end)
    x, y, z = np.cross(start, end)
    skew = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
    P.set_world(i, (np.eye(3) + skew + skew @ skew / (1 + start @ end)) @ rest)


def flight_pose(stage):
    # Directions in world space keep the torso stretched while the limbs change silhouette.
    P = Pose()
    pitch, head, gape = {
        "release": (-0.20, -0.08, 0.05), "stream": (-0.12, 0.04, 0.10),
        "gather": (0.03, 0.49, 0.16), "reach": (0.04, 0.03, 0.38)
    }[stage]
    P.rot[I("pelvis")][0] = pitch
    P.rot[I("belly")][0] = -0.04 if stage == "gather" else 0
    P.rot[I("chest")][0] = 0.10 if stage == "gather" else -0.03
    P.aim_z(I("neck"), (0, head * 0.50, -1))
    P.aim_z(I("neck2"), (0, head * 0.65, -1))
    P.aim_z(I("head"), (0.13 if stage == "gather" else 0, head, -1), roll=0.07)
    P.rot[I("jaw")][0] += gape
    P.rot[I("upper_jaw")][0] -= gape * 0.32
    # Upper and lower limbs are shaped separately to make the spring, fold and reach legible.
    arms, legs = {
        "release": (((0.34,-0.45,-1),(0.10,-0.34,-1)), ((0.22,-0.15,1),(0.14,-0.12,1))),
        "stream":  (((0.65,-0.18,0.82),(0.35,0.03,1)), ((0.22,-0.16,1),(0.12,-0.13,1))),
        "gather":  (((0.57,-0.65,-0.65),(-0.15,0.45,0.9)), ((0.58,-0.46,-0.85),(-0.23,0.40,1))),
        "reach":   (((0.38,0.20,-1),(0.08,0.47,-1)), ((0.48,-0.42,-1),(-0.20,0.53,1)))
    }[stage]
    for n, s in SIDES:
        for part, direction in zip(("arm", "forearm", "leg", "shin"), arms + legs):
            x, y, z = direction
            swing_limb(P, I(part + "_" + n), (s*x, y, z))
        trailing = stage in ("release","stream")
        swing_limb(P, I("foot_" + n), (s * 0.05, -0.04, 1 if trailing else -1))
        flat_toes(P, n, s, 0.12)
        if trailing:
            for f in range(3):
                swing_limb(P, I("toe_%s%d" % (n, f)), (s*(f-1)*0.12, -0.03, 1))
        swing_limb(P, I("hand_" + n), (s * 0.11, -0.10, 1 if stage == "stream" else -1))
        for f in range(4):
            P.rot[I("finger_%s%d" % (n, f))] += [
                -0.18 if stage == "reach" else 0.17, 0, s*(f-1.5)*(0.20 if stage=="reach" else 0.05)]
            P.rot[I("finger_%s%d_end" % (n,f))][0] += 0.30 if stage=="gather" else -0.32
    for k,i in enumerate(TAIL):
        gather = stage == "gather"
        angle = k * 0.39 if gather else 0.06 * math.sin(k * 0.7)
        P.aim_back(i, (math.sin(angle), 0.12 if gather else -0.05, math.cos(angle)))
    return P


def supported_idle(hand_margin=0.0):
    P = idle(0)
    for n, s in SIDES:
        for part, raise_by in (("hand", 6.4 if n == "r" else 2.2), ("foot", 3.6)):
            i = I(part + "_" + n)
            target = P.pivot_world(i) - [0, raise_by + (hand_margin if part == "hand" else 0), 0]
            orient = P.world_rot(i)
            # Retain the authored finger/toe curls as the IK lifts the contact.
            digits = [j for j,b in enumerate(BONES) if b.name.startswith(
                ("finger_" if part == "hand" else "toe_") + n)]
            rotations = P.rot[digits].copy()
            if part == "hand":
                plant_hand(P, n, s, target)
            else:
                plant_foot(P, n, s, target)
            P.set_world(i, orient)
            P.rot[digits] = rotations
    tail_pose(P, 0, sway=0.10, clearance=0.75)
    return P


def branch_landing_pose(t):
    if t >= 0.44:
        return between(supported_idle(), idle(0), smooth((t - 0.44) / 0.06))
    if t >= 0.27:
        # Keep the kit's exact idle contact pose at the gameplay handoff.
        return between(folded_crawl(env(t, 0, 0.13, 0.16, 0.46)), supported_idle(), smooth((t - 0.27) / 0.17))
    compression = env(t, 0.00, 0.13, 0.16, 0.46)
    shock = env(t, 0.09, 0.145, 0.15, 0.37)
    P = folded_crawl(compression, shock, 8 * (1 - smooth((t - 0.07) / 0.12)))
    for b, delay, strength in (("head",0.07,0.09),("chest",0.12,0.035),("tail2",0.18,0.065)):
        u = t - delay
        P.rot[I(b)][0] += strength * math.sin(42*u) * env(u, 0, 0.04, 0.07, 0.23)
    slap = env(t, 0.00, 0.08, 0.11, 0.20)
    P.turn(TAIL[2], x=0.17 * slap)
    if t < 0.13:
        return between(flight_pose("reach"), P, smooth(t / 0.13))
    return P


def clear_landing(P):
    # The longest digits are offset from the bone axes. Use actual cuboid
    # support points so the jaw, toes and tail barb also clear the impact plane.
    raise_by = 0.0
    for i, b in enumerate(BONES):
        axis = P.world_rot(i)[1]
        height = P.pivot_world(i)[1]
        tolerance = 2 if b.name.startswith("toe_") or b.name.endswith("_end") else 0
        for x, y, z, w, h, d, _ in b.boxes:
            lowest = height + axis @ [x, y, z] + np.maximum(axis, 0) @ [w, h, d]
            raise_by = max(raise_by, lowest - (GROUND + tolerance - 0.12))
    P.pos[I("pelvis")][1] -= raise_by
    return P


CLIMB_DISTANCE = 28.0
CLIMB_GRIP = 0.60
WALL_Z = -7.0


def climbing_contact(phase, start_y):
    """In contact, +y motion cancels the game's upward travel exactly."""
    p = phase % 1.0
    if p <= CLIMB_GRIP:
        return start_y + p * CLIMB_DISTANCE, 0.0
    u = (p - CLIMB_GRIP) / (1 - CLIMB_GRIP)
    # Retain the stance velocity at release and catch.
    return start_y + CLIMB_DISTANCE * (p - smooth(u)), math.sin(math.pi*u) ** 2


def climb_up(t):
    P = stand_idle(0)
    wave = math.sin(TAU*t)
    P.pos[I("pelvis")] = [0.72*wave, -24, 4]
    P.rot[I("pelvis")] = [-1.56, 0, 0.022*wave]
    P.rot[I("belly")] = [0.02, 0.04*wave, 0]
    P.rot[I("chest")] = [0.01, -0.06*wave, 0]
    P.aim_z(I("neck"), (0,-1,-0.20))
    P.aim_z(I("neck2"), (0,-1,-0.12))
    P.aim_z(I("head"), (0.05*wave,-1,-0.12-0.09*math.cos(2*TAU*t)), roll=0.06*wave)
    P.rot[I("jaw")][0] -= 0.5
    for k,(n,s) in enumerate(SIDES):
        y, lift = climbing_contact(t + 0.5*k, -90)
        z = WALL_Z + 1.8 + 5.0*lift
        plant_hand(P,n,s,(s*(5.6+2.6*lift),y,z),pole=(s,0.20,0.32))
        steady_chain(P,n,"arm","forearm","hand")
        level_limb(P,I("hand_"+n),(0,-1,-0.06))
        for f in range(4):
            finger, tip = I("finger_%s%d"%(n,f)), I("finger_%s%d_end"%(n,f))
            level_limb(P,finger,(s*(f-1.5)*0.13,-1,0.09+0.20*lift))
            # Finish each hook at the wall face for the whole loaded stroke.
            length = 6 if f<3 else 5
            dz = (WALL_Z + 4*lift - P.pivot_world(tip)[2]) / length
            level_limb(P,tip,(0,-math.sqrt(1-dz*dz),dz))
        y, lift = climbing_contact(t + 0.5*k + 0.55, 2.8)
        plant_foot(P,n,s,(s*(4.4+1.6*lift), y, WALL_Z+2+4*lift),pole=(s,0.08,0.42))
        steady_chain(P,n,"leg","shin","foot")
        level_limb(P,I("foot_"+n),(0,1,-0.11))
        for f in range(3):
            toe = I("toe_%s%d"%(n,f))
            dz = (WALL_Z+4*lift-P.pivot_world(toe)[2])/6
            level_limb(P,toe,(0,-math.sqrt(1-dz*dz),dz))
    for k,i in enumerate(TAIL):
        P.aim_back(i,(0.14*math.sin(TAU*t-0.42*k),1,0.12-0.037*k))
    return P


def swipe_up(t):
    start = stand_idle(0)
    if t <= 0 or t >= 0.70:
        return start
    load = env(t,0,0.17,0.18,0.31)
    cut = env(t,0.16,0.35,0.39,0.68)
    carry = env(t,0.29,0.46,0.48,0.70)
    P = stand_idle(0)
    P.rot[I("pelvis")] += [-0.11*load, 0, -0.12*load+0.22*cut]
    P.rot[I("belly")][2] += -0.16*load+0.24*carry
    P.rot[I("chest")] += [-0.10*load, 0.13*cut, -0.25*load+0.32*cut]
    P.rot[I("neck")][0] -= 0.46*cut
    P.rot[I("head")][0] -= 0.52*cut
    P.rot[I("jaw")][0] += 0.30*cut
    P.rot[I("upper_jaw")][0] -= 0.11*cut
    for n,s in SIDES:
        plant_foot(P,n,s,start.pivot_world(I("foot_"+n)),pole=(s*0.2,0,-1))
        P.set_world(I("foot_"+n),start.world_rot(I("foot_"+n)))
    # Sweep around the shoulder on a tilted plane; the wrist lags, then overtakes the elbow.
    for joint,lag,initial in (("arm_r",0,0.16),("forearm_r",0.026,0.05),("hand_r",0.038,0.02)):
        u=t-lag
        angle=initial+0.74*env(u,0,0.17,0.18,0.32)+3.35*env(u,0.17,0.34,0.38,0.68)+1.08*env(u,0.31,0.43,0.47,0.62)
        # Work in the moving shoulder plane, with the original hanging hand as the baseline.
        base=start.world_rot(I(joint))
        delta=G.rz(angle-initial) @ G.rx(-0.27*cut) @ base
        P.set_world(I(joint),delta)
    for k in range(4):
        P.rot[I("finger_r%d"%k)] += [-0.42*cut, 0, (k-1.5)*0.20*cut]
        P.rot[I("finger_r%d_end"%k)][0] -= 0.52*cut
        P.rot[I("finger_l%d"%k)][0] += 0.16*load
    P.rot[I("arm_l")][0] += 0.26*load-0.45*carry
    P.rot[I("forearm_l")][2] -= 0.32*carry
    tail_pose(P,0,sway=0.06,droop=5,curl=-0.38*cut)
    return P


# ------------------------------------------------------------------ pins, traversal and cover
def ground_grip(P, n, s, arm, target, pole, heading=0.0, lift=0.0, hook=0.0, stabilize=steady_chain):
    """Solve the limb and fix the orientation of its contact patch during stance."""
    yaw = G.ry(heading)

    def contact_axis(i, direction):
        level_limb(P, i, direction)
        if heading:
            P.set_world(i, yaw @ P.world_rot(i))

    if arm:
        plant_hand(P, n, s, target, pole=pole)
        stabilize(P, n, "arm", "forearm", "hand")
        contact_axis(I("hand_" + n), [0, -0.10, -1])
        for f in range(4):
            finger = I("finger_%s%d" % (n, f))
            tip = I("finger_%s%d_end" % (n, f))
            spread = s * (1.45 - f) * 0.18
            contact_axis(finger, [spread, -0.20 - 0.18 * hook, -1])
            contact_axis(tip, [spread * 0.35, 0.85 + 0.70 * hook, -0.85 + 0.4 * hook])
    else:
        plant_foot(P, n, s, target, pole=pole)
        stabilize(P, n, "leg", "shin", "foot")
        contact_axis(I("foot_" + n), [0, 0.08, -1])
        for f in range(3):
            contact_axis(I("toe_%s%d" % (n, f)), [s*(1-f)*0.20, 0.20 + lift*0.18, -1])


def maul(t):
    P = Pose()
    first = env(t, 0.02, 0.19, 0.23, 0.40)
    second = env(t, 0.48, 0.60, 0.67, 0.90)
    bite_down = first + second
    wrench = env(t, 0.16, 0.28, 0.30, 0.44) - env(t, 0.58, 0.72, 0.75, 0.94)
    gape = 1 - 0.95 * bite_down
    P.pos[I("pelvis")] = [0, 12.7, 24.5]
    P.rot[I("pelvis")] = [0.07, 0.045*wrench, 0]
    P.rot[I("belly")] = [0.13*bite_down, 0, 0.035*wrench]
    P.rot[I("chest")] = [-0.28 + 0.10*bite_down, -0.04*wrench, 0]
    P.aim_z(I("neck"), (0.25*wrench, -0.9 + 1.05*bite_down, -1))
    P.aim_z(I("neck2"), (0.32*wrench, -0.32 + 0.43*bite_down, -1))
    P.aim_z(I("head"), (0.55*wrench, -0.85 + 0.93*bite_down, -1), roll=0.18*wrench)
    P.rot[I("upper_jaw")][0] -= 0.28*gape
    P.rot[I("jaw")][0] += 0.72*gape - 0.38*bite_down
    for n,s in SIDES:
        ground_grip(P,n,s,True,(s*8,20.0,-29.5),(s,-0.75,-0.20),hook=0.40)
        ground_grip(P,n,s,False,(s*14,22.0,36),(s,-0.80,-0.42))
    tail_pose(P, 2*t+0.07*math.sin(TAU*t), sway=0.94, clearance=0.9)
    P.turn(TAIL[-1], x=0.17)
    return P


def gait_phase(p, duty):
    """Relative stance travel in cycles; the airborne return matches both contact velocities."""
    p %= 1.0
    if p < duty:
        return p - duty/2, 0.0
    u = (p-duty)/(1-duty)
    return p - duty/2 - smooth(u), math.sin(math.pi*u)**2


def stride_contacts(P, phase, distance, duty, offsets, bases, lift, pole_y, hook=0.0, turning=False):
    for k,(n,s) in enumerate(SIDES):
        for arm in (True, False):
            step, up = gait_phase(phase + offsets[k + (0 if arm else 2)], duty)
            x,y,z = bases[0 if arm else 1]
            yaw = -math.radians(distance)*step if turning else 0.0
            target = G.ry(yaw) @ [s*(x + 1.7*up), y-lift*up, z]
            if not turning:
                target[2] += distance*step
            pole = (s, pole_y, 0.12 if arm else -0.52)
            ground_grip(P,n,s,arm,target,pole,yaw,up,hook)


def ceiling_crawl(t):
    P = Pose()
    wave = math.sin(TAU*t)
    P.pos[I("pelvis")] = [0.45*wave, 17.4, 12]
    P.rot[I("pelvis")] = [0.02, 0.04*wave, 0.025*wave]
    P.rot[I("belly")] = [-0.04, -0.07*wave, 0]
    P.rot[I("chest")] = [0.01, 0.04*wave, 0]
    P.aim_z(I("neck"), (0.03*wave,-0.26,-1), roll=0.40)
    P.aim_z(I("neck2"), (0,-0.12,-1), roll=0.70)
    # Set the final skull orientation in model space so the upstream twists
    # distribute the turn without adding another rotation to the face.
    P.set_world(I("head"), G.ry(0.055*wave) @ G.rx(-0.02) @ G.rz(math.radians(160)))
    P.rot[I("jaw")][0] -= 0.29
    stride_contacts(P,t,16,0.68,(0,0.50,0.56,0.06),((14,19.8,-36),(10,22,32)),2.9,-0.25,hook=1)
    for k,i in enumerate(TAIL):
        a = 0.14 + 0.31*k
        P.aim_back(i,(0.28*math.sin(TAU*t-0.47*k),-math.sin(a),math.cos(a)))
    return P


def fall(t):
    P = flight_pose("gather")
    a = TAU*t
    P.rot[I("pelvis")] += [0.18*math.cos(a),0.17*math.sin(a),0.29*math.sin(a-0.4)]
    P.rot[I("belly")][2] += 0.24*math.sin(a-0.8)
    P.rot[I("chest")][1] += 0.33*math.sin(a+0.7)
    P.aim_z(I("neck"), (0.32*math.sin(a),0.45,-1))
    P.aim_z(I("neck2"), (0.40*math.sin(a-0.5),0.62,-1))
    P.aim_z(I("head"), (0.48*math.sin(a-0.7),0.93,-1), roll=0.21*math.cos(a))
    P.rot[I("jaw")][0] += 0.28 + 0.17*math.cos(2*a-0.4)
    for k,(n,s) in enumerate(SIDES):
        beat = a*(1+k) + k*1.8
        grab = math.sin(beat + 0.50*math.sin(a+0.62))
        kick = math.sin(a*(2-k) + 1.3*k + 0.36*math.cos(a))
        P.rot[I("arm_"+n)] += [0.90*grab, 0.16*math.cos(beat), s*0.50*math.cos(beat)]
        P.rot[I("forearm_"+n)][0] += 0.82*math.sin(beat-0.84)
        P.rot[I("hand_"+n)][2] += s*0.36*math.sin(beat-1)
        P.rot[I("leg_"+n)] += [0.65*kick,0,s*0.28*math.cos(a+k)]
        P.rot[I("shin_"+n)][0] -= 0.90*kick
        for f in range(4):
            curl = 0.42*(1+math.sin(beat-0.85-f*0.18))
            P.rot[I("finger_%s%d"%(n,f))][0] += curl
            P.rot[I("finger_%s%d_end"%(n,f))][0] += 0.7*curl
    for k,i in enumerate(TAIL):
        angle = 1.05*math.sin(a-0.47*k)
        P.aim_back(i,(math.sin(angle),0.29*math.cos(2*a-0.5*k),math.cos(angle)))
    return P


def peek(t, side):
    base = idle(0)
    if t <= 0:
        return base
    P = Pose()
    P.pos[I("pelvis")] = [0, 9.0, 17.5]
    P.rot[I("pelvis")] = [0,0,0]
    P.rot[I("belly")] = [-0.04,-0.14*side,0]
    P.rot[I("chest")] = [0.02,-0.27*side,0]
    P.aim_z(I("neck"), (side*0.43,-0.30,-1))
    P.aim_z(I("neck2"), (side*0.12,-0.24,-1))
    P.aim_z(I("head"), (-0.05*side,-0.04,-1), roll=side*(0.39+0.16*smooth((t-0.80)/0.40)))
    P.rot[I("jaw")][0] -= 0.21
    for n,s in SIDES:
        reaching = s == side
        hand = (3.4*s,4.6,-21.5) if reaching else (s*16.94,20.8,-39.29)
        ground_grip(P,n,s,True,hand,(s,-0.52,0.12))
        if reaching:
            level_limb(P,I("hand_"+n),(s*0.10,-0.95,-0.45))
            for f in range(4):
                finger = I("finger_%s%d"%(n,f))
                level_limb(P,finger,(s*0.23,-0.25,-1))
                level_limb(P,I("finger_%s%d_end"%(n,f)),(-s*0.63,0.32,-0.60))
        ground_grip(P,n,s,False,(s*5.80,22.4,14.07),(s,-0.55,-0.50))
    tail_pose(P,0,sway=0,clearance=0.65)
    # The trunk-side hand moves after the neck clears the edge.
    w = smooth(t/0.85)
    blended = between(base,P,w)
    n = "l" if side==1 else "r"
    hand_w = smooth((t-0.13)/0.72)
    for i,b in enumerate(BONES):
        if b.name in ("arm_"+n,"forearm_"+n,"hand_"+n) or b.name.startswith("finger_"+n):
            blended.rot[i] = base.rot[i] + hand_w*wrap(P.rot[i]-base.rot[i])
    return blended


def turn_in_place(t):
    P = Pose()
    a = TAU*t
    P.pos[I("pelvis")][1] = 8.5 + 0.38*math.cos(2*a)
    P.rot[I("pelvis")] = [0.03,0.055*math.sin(a-0.9),0.04*math.sin(a)]
    P.rot[I("belly")][1] += 0.11*math.sin(a-0.4)
    P.rot[I("chest")][1] += 0.16*math.sin(a)
    P.rot[I("neck")][1] += 0.27 + 0.19*math.sin(a+0.65)
    P.rot[I("neck2")][1] += 0.18 + 0.12*math.sin(a+0.78)
    P.rot[I("head")][1] += 0.14+0.08*math.sin(a+0.90)
    P.rot[I("jaw")][0] -= 0.18
    stride_contacts(P,t,45,0.69,(0.04,0.55,0.66,0.19),((15,20,-38),(10,22,31)),4.6,-0.50,turning=True)
    tail_pose(P,t,sway=0.28,curl=-0.26,clearance=0.65)
    return P


def flee(t):
    P = Pose()
    p = t/0.6
    a = TAU*p
    P.pos[I("pelvis")] = [0.62*math.sin(a),16.7+0.42*math.cos(2*a),12]
    P.rot[I("pelvis")] = [0.03,0.11*math.sin(a),0.07*math.sin(a)]
    P.rot[I("belly")] = [-0.08, -0.16*math.sin(a-0.25), 0]
    P.rot[I("chest")] = [0.02,0.10*math.sin(a+0.3),-0.06*math.sin(a)]
    P.aim_z(I("neck"),(-0.80,-0.32,-0.60))
    P.aim_z(I("neck2"),(-0.93,-0.12,0.26))
    P.aim_z(I("head"),(-0.58,0.02,0.86),roll=0.15+0.06*math.sin(a))
    P.rot[I("jaw")][0] -= 0.29+0.035*math.cos(2*a)
    stride_contacts(P,p,22,0.48,(0,0.49,0.55,0.04),((14,19.9,-37),(10,21.9,32)),3.1,-1.15)
    for k,i in enumerate(TAIL):
        P.aim_back(i,(0.23*math.sin(a-0.48*k),0.04+0.06*math.cos(a-0.34*k),1))
    return P


def drop_from_hang(t):
    start = hang(0)
    if t <= 0:
        return start
    if t >= 0.8:
        return idle(0)
    if t >= 0.44:
        u = (t-0.44)*0.5/0.36
        P = branch_landing_pose(u)
        return clear_landing(P) if 0 < u < 0.44 else P
    released = flight_pose("reach")
    P = between(start,released,smooth((t-0.10)/0.34))
    for n,s in SIDES:
        for i,b in enumerate(BONES):
            leg = b.name in ("leg_"+n,"shin_"+n,"foot_"+n) or b.name.startswith("toe_"+n)
            arm = b.name in ("arm_"+n,"forearm_"+n,"hand_"+n) or b.name.startswith("finger_"+n)
            if leg or arm:
                w = smooth(t/0.34) if leg else smooth((t-0.22)/0.22)
                P.rot[i] = start.rot[i] + w*wrap(released.rot[i]-start.rot[i])
        if t < 0.34:
            # The body swings underneath wrists that are still hooked to the branch.
            pos = start.pivot_world(I("hand_"+n))
            off = smooth((t-0.22)/0.12)
            free = P.rot.copy()
            saved = start.world_rot(I("hand_"+n))
            plant_hand(P,n,s,pos,pole=(s,-1,0))
            P.set_world(I("hand_"+n),saved)
            for part in ("arm", "forearm", "hand"):
                i = I(part+"_"+n)
                P.rot[i] += off*wrap(free[i]-P.rot[i])
    return P


# ------------------------------------------------------------------ the stare and the ledge pounce
def stare(t):
    P = Pose()
    breath = (1 - math.cos(TAU*t/4)) * 0.5
    P.pos[I("pelvis")][1] = 15.4
    P.rot[I("pelvis")] = [0.02, 0, 0]
    P.rot[I("belly")] = [-0.12, 0, 0]
    P.rot[I("chest")] = [-0.20 - 0.014*breath, 0, 0]
    P.aim_z(I("neck"), (0, -0.75, -1))
    # Counter the skull's bind rotation one joint upstream. The game gets
    # a level, forward-facing skull with its own rotation channel free.
    P.set_world(I("neck2"), euler(REST_ROT[I("head")]).T)
    P.rot[I("jaw")][0] -= 0.16
    for n, s in SIDES:
        ground_grip(P,n,s,True,(s*14,20.8,-39),(s,-0.75,0.12))
        ground_grip(P,n,s,False,(s*11,22,32),(s,-0.64,-0.4))
    for n, f, onset, duration in (("l",1,0.74,0.36),("r",2,2.38,0.52),("r",0,3.10,0.22)):
        twitch = env(t,onset,onset+duration*0.36,onset+duration*0.52,onset+duration)
        P.turn(I("finger_%s%d"%(n,f)), x=0.085*twitch)
        P.turn(I("finger_%s%d_end"%(n,f)), x=0.14*twitch)
    tail_pose(P, 0, sway=0.05, clearance=0.55)
    P.turn(TAIL[-1], x=0.13, y=0.24*math.sin(TAU*t/4))
    return P


def stare_tilt(t):
    P = Pose()
    lean = env(t,0.04,0.72,1.04,1.54) - env(t,1.54,2.19,2.57,2.98)
    click = env(t,0.75,0.79,0.80,0.85) - env(t,2.22,2.26,2.27,2.32)
    P.turn(I("neck"), z=0.09*lean)
    P.turn(I("neck2"), z=0.12*lean + 0.012*click)
    P.turn(I("head"), z=0.50*lean+0.048*click)
    P.rot[I("jaw")][0] += 0.11*lean**2
    P.rot[I("upper_jaw")][0] -= 0.025*lean**2
    return P


def head_spin(t):
    P = Pose()
    # Pauses between releases leave the upside-down passage uninterrupted.
    roll = sum(degrees*smooth((t-onset)/duration) for degrees,onset,duration in (
        (13,0,0.24),(26,0.32,0.23),(38,0.62,0.24),(245,0.94,0.58),(43,1.52,0.24)))
    roll -= 5*smooth((t-1.76)/0.22)
    shiver = env(t,1.76,1.81,1.82,1.99)*math.sin((t-1.76)*56)
    gape = (1-math.cos(math.radians(roll)))/2
    P.turn(I("neck2"), z=0.018*shiver)
    P.turn(I("head"), z=math.radians(roll)+0.018*shiver)
    P.rot[I("jaw")][0] += 0.48*gape
    P.rot[I("upper_jaw")][0] -= 0.10*gape
    return P


BACKUP_DISTANCE = 15.0


def leap_back_up(t):
    P = Pose()
    wave = math.sin(TAU*t)
    P.pos[I("pelvis")] = [0.35*wave,15.2+0.32*math.cos(2*TAU*t),12]
    P.rot[I("pelvis")] = [0.10,0.06*wave,0.035*wave]
    P.rot[I("belly")] = [-0.06,-0.075*wave,0]
    P.rot[I("chest")] = [-0.20,0.02*wave,0]
    P.aim_z(I("neck"),(-0.02*wave,-0.38,-1))
    P.aim_z(I("neck2"),(0,-0.16,-1))
    P.aim_z(I("head"),(0,-0.34,-1))
    P.rot[I("jaw")][0] -= 0.35
    stride_contacts(P,t,-BACKUP_DISTANCE,0.72,(0.20,0.70,0.56,0.06),
                    ((14,20.8,-36),(11,22.0,33)),2.8,-0.78)
    tail_pose(P,t,sway=0.11,clearance=0.65)
    P.turn(TAIL[-1],x=0.13)
    return P


def pounce_body(hip, hip_pitch, ribs, head_pitch):
    P = Pose()
    P.pos[I("pelvis")] = hip
    P.rot[I("pelvis")] = [hip_pitch,0,0]
    P.rot[I("belly")] = [ribs,0,0]
    P.rot[I("chest")] = [-0.85*ribs,0,0]
    P.aim_z(I("neck"),(0,-0.34,-1))
    P.aim_z(I("neck2"),(0,-0.16,-1))
    P.aim_z(I("head"),(0,head_pitch,-1))
    P.rot[I("jaw")][0] -= 0.40
    return P


def pounce_hinge(P, n, upper, lower, end):
    """Align the two links on their common bend axis, including at full reach."""
    i, j = I(upper+"_"+n), I(lower+"_"+n)
    u, v = P.world_rot(i)[:,1], P.world_rot(j)[:,1]
    normal = np.cross(u,v)
    normal /= np.linalg.norm(normal)
    for bone, along in ((i,u),(j,v)):
        frame = np.column_stack((normal,along,np.cross(normal,along)))
        if upper == "leg":
            # Keep the foot and folded shin away from the rig's Euler singularity.
            frame = frame @ G.ry(1.3 if n == "l" else -1.3)
        P.set_world(bone,frame)


def set_pounce_paws(P, hand, foot, spread=0):
    for n,s in SIDES:
        ground_grip(P,n,s,True,(s*hand[0],*hand[1:]),(s,-0.92,0.06),stabilize=pounce_hinge)
        ground_grip(P,n,s,False,(s*foot[0],*foot[1:]),(s,-0.66,-0.75),stabilize=pounce_hinge)
        for f in range(4):
            P.turn(I("finger_%s%d"%(n,f)),z=s*(1.5-f)*0.15*spread)


def leap_wiggle(t):
    a = TAU*t/0.5
    P = pounce_body((0,11.0,14),0.21,0.10,-0.33)
    chest = I("chest")
    anchor, frame = P.pivot_world(chest), P.world_rot(chest)
    P.pos[I("pelvis")][0] = 1.5*math.sin(a)
    P.rot[I("pelvis")][2] = 0.07*math.sin(a)
    # Counter the pelvic motion through the ribs; the skull stays fixed.
    P.pos[chest] = P.parent_rot(chest).T @ (anchor-P.pivot_world(PARENT[chest]))
    P.set_world(chest, frame)
    for n,s in SIDES:
        tread = max(0, s*math.sin(a-0.42))**2
        ground_grip(P,n,s,True,(s*13,20.8,-39),(s,-0.92,0.06),stabilize=pounce_hinge)
        ground_grip(P,n,s,False,(s*9,22.0-1.8*tread,4.0+0.85*tread),(s,-0.66,-0.75),stabilize=pounce_hinge)
    tail_pose(P,t/0.5,sway=0.15,clearance=0.70)
    P.turn(TAIL[-1],x=0.18,y=0.29*math.sin(a-0.5))
    return P


def jump_start(t):
    start = leap_wiggle(0)
    if t <= 0:
        return start
    dip = env(t,0,0.10,0.11,0.26)
    drive = smooth((t-0.11)/0.29)
    fore = smooth((t-0.085)/0.27)
    # The body advances over the loaded hind toes until almost straight.
    P = pounce_body((0,11.0+1.6*dip-8.8*drive,14-59*drive),
                    0.21-0.34*drive,0.10+0.045*dip-0.11*drive,-0.33)
    shoulder = P.pivot_world(I("arm_l"))
    hand = (13-3*fore,20.8+fore*(shoulder[1]-14-20.8),
            -39+fore*(shoulder[2]-44+39))
    set_pounce_paws(P,hand,(9,22,4),fore)
    tail_pose(P, 0.12*drive, sway=0.15*(1-drive), droop=0.75*(1-drive)-0.07*drive, clearance=0.8)
    P.turn(TAIL[-1], x=0.18*(1-drive))
    # Ease away from the exact authored toe tread and tail contact.
    return between(start,P,smooth(t/0.10)) if t < 0.10 else P


def jump_air(t):
    release = jump_start(0.4)
    if t <= 0:
        return release
    draw = smooth((t-0.13)/0.64)
    reach = smooth((t-0.30)/0.60)
    # Recover the local forward thrust as the game takes over translation.
    z = -45 + 53*smooth(t/0.92)
    P = pounce_body((0,2.2+0.65*draw,z),-0.13+0.22*draw,-0.01+0.085*draw,-0.33+0.46*reach)
    shoulder = P.pivot_world(I("arm_l"))
    hand = (10+2*reach,(shoulder[1]-14)*(1-reach)+20.7*reach,(shoulder[2]-44)*(1-reach)+(z-56.5)*reach)
    foot = (9,22-18*draw,z+49-64*draw)
    set_pounce_paws(P,hand,foot,1)
    for k,i in enumerate(TAIL):
        P.aim_back(i,(0.64*draw*math.sin(k*0.44),
                      -0.07-0.22*draw*math.sin(k*0.52),1))
    return P


def align_contact_frames(P, target, weight):
    """Rotate each bone in world space so the loaded limbs keep their joint positions."""
    rotations = [P.world_rot(i) for i in range(N)]
    for i, start in enumerate(rotations):
        diff = start.T @ target.world_rot(i)
        axis = np.array([diff[2,1]-diff[1,2], diff[0,2]-diff[2,0], diff[1,0]-diff[0,1]])
        sine = np.linalg.norm(axis)/2
        if sine < 1e-8:
            continue
        angle = math.atan2(sine,(np.trace(diff)-1)/2)*weight
        x,y,z = axis/(2*sine)
        skew = np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
        P.set_world(i,start @ (np.eye(3)+math.sin(angle)*skew+(1-math.cos(angle))*skew@skew))
    return P


def recover_paws(impact, target, t):
    w = smooth((t-0.18)/0.175)
    P = Pose()
    blended = between(impact,target,w)
    P.pos, P.rot = blended.pos.copy(), blended.rot.copy()
    for n,s in SIDES:
        for arm in (True,False):
            end, mid, root = (("hand","forearm","arm") if arm else ("foot","shin","leg"))
            i,j,k = [I(part+"_"+n) for part in (end,mid,root)]
            contact = (1-w)*impact.pivot_world(i)+w*target.pivot_world(i)
            # Lift through recovery before placing the extremity in crawl stance.
            contact[1] -= (2 if arm else 4)*math.sin(math.pi*w)**2
            old_pole = np.array((s,-0.92,0.06) if arm else (s,-0.66,-0.75))
            new_pole = target.pivot_world(j)-target.pivot_world(k)
            pole = (1-w)*old_pole + w*new_pole/np.linalg.norm(new_pole)
            ground_grip(P,n,s,arm,contact,pole,stabilize=pounce_hinge)
            if arm:
                for f in range(4):
                    P.turn(I("finger_%s%d"%(n,f)),z=s*(1.5-f)*0.03*(1-w))
    if t >= 0.355:
        P = align_contact_frames(P,target,smooth((t-0.355)/0.085))
    return P


def jump_land(t):
    if t >= 0.44:
        return between(supported_idle(hand_margin=0.9),idle(0),smooth((t-0.44)/0.06))
    if t > 0.18:
        return clear_landing(recover_paws(jump_land(0.18),supported_idle(hand_margin=0.9),t))
    air = jump_air(1)
    if t <= 0:
        return air
    chest_dip = env(t,0,0.085,0.115,0.30)
    hips_dip = env(t,0.075,0.155,0.19,0.37)
    feet = smooth((t-0.035)/0.095)
    P = pounce_body((0,2.85+9.0*hips_dip,8-11.0*hips_dip),
                    0.09+0.13*chest_dip,0.075+0.09*chest_dip,0.13-0.19*chest_dip)
    P.pos[I("chest")][1] += 1.4*chest_dip
    hand = (12,20.7,-48.5)
    foot = (9,4+18*feet,-7-27*feet)
    set_pounce_paws(P,hand,foot,1-feet*0.8)
    for k,i in enumerate(TAIL):
        impulse = env(t,0.06+k*0.014,0.11+k*0.014,0.12+k*0.014,0.24+k*0.014)
        P.aim_back(i,(0.30*math.sin(0.55*k),-0.06-0.31*impulse,1))
    if t < 0.045:
        P = between(air,P,smooth(t/0.045))
    return clear_landing(P)


# ------------------------------------------------------------------ export
def wrap(a):
    return (a + math.pi) % TAU - math.pi


def sample(name, fn, length, frames, loop, extra=None, previous=None):
    times = [length * k / frames for k in range(frames + (0 if loop else 1))]
    rots = []
    poss = []
    for t in times:
        P = fn(t)
        rots.append(P.rot - REST_ROT)
        poss.append(P.pos - REST_POS)
    rots = np.unwrap(np.array([[[wrap(v) for v in b] for b in r] for r in rots]), axis=0)
    if previous:
        # Keep the same Euler branch across contiguous clips. The first clip
        # can finish on the other side of a full turn after unwrapping.
        for i, b in enumerate(BONES):
            keys = previous["bones"].get(b.name, {}).get("rotation")
            if keys:
                last = np.radians(next(reversed(keys.values()))["vector"])
                rots[:, i] += np.round((last - rots[0, i]) / TAU) * TAU
    poss = np.array(poss)
    if loop:   # close the loop with the first frame again
        times.append(length)
        closing = rots[:1] + np.round((rots[-1:] - rots[:1]) / TAU) * TAU   # the first frame, continuous with the last
        rots = np.concatenate([rots, closing], axis=0)
        poss = np.concatenate([poss, poss[:1]], axis=0)
    bones = {}
    for i, b in enumerate(BONES):
        entry = {}
        r = rots[:, i, :]
        if np.abs(r).max() > 1e-3:
            entry["rotation"] = {("%.3f" % t).rstrip("0").rstrip(".") or "0": {
                "vector": [round(math.degrees(v), 2) for v in r[k]], "lerp_mode": "catmullrom"} for k, t in enumerate(times)}
        p = poss[:, i, :]
        if np.abs(p).max() > 1e-3:
            entry["position"] = {("%.3f" % t).rstrip("0").rstrip(".") or "0": {
                "vector": [round(p[k][0], 3), round(-p[k][1], 3), round(p[k][2], 3)], "lerp_mode": "catmullrom"}
                for k, t in enumerate(times)}
        if entry:
            bones[b.name] = entry
    out = {"loop": "loop" if loop else "hold_on_last_frame", "animation_length": length, "bones": bones}
    if extra:
        out.update(extra)
    return name, out


def cycle_distance(stride, duty):
    """How far the body travels in one cycle when a planted foot sweeps back one stride over the stance."""
    return stride / duty


ANIMS = [
    sample("idle", idle, IDLE_LEN, 32, True),
    sample("stalk", lambda t: stalk(t, t), 1.0, 20, True, {"foglurker:cycle_distance": cycle_distance(10, 0.72)}),
    sample("walk", lambda t: walk(t, t), 1.0, 16, True, {"foglurker:cycle_distance": cycle_distance(15, 0.62)}),
    sample("sprint", lambda t: sprint(t, t), 1.0, 16, True, {"foglurker:cycle_distance": cycle_distance(28, 0.38)}),
    sample("crouch", crouch, 2.0, 20, True),
    sample("alert", alert, 2.0, 16, True),
    sample("bite", bite, 0.6, 18, False),
    sample("hurt", hurt, 0.5, 12, False),
    sample("death", death, DEATH_LEN, 24, False),
    sample("swipe", lambda t: swipe(t), 1.0, 20, False),
    sample("stand_idle", stand_idle, 3.6, 18, True),
    sample("stand_walk", lambda t: stand_walk(t, t), 1.0, 16, True, {"foglurker:cycle_distance": cycle_distance(16, 0.6)}),
    sample("kick", lambda t: kick(t), 1.0, 24, False),
    sample("hang", hang, 4.0, 16, True),
    sample("lie", lie, 4.0, 12, True),
    sample("look_up", look_up, 1.5, 45, False),
    sample("tail_drag", tail_drag, 2.0, 60, True),
    sample("tail_wag", tail_wag, 2.4, 72, True),
    sample("tail_whip", tail_whip, 0.6, 30, False),
    sample("head_tilt", head_tilt, 2.0, 60, False),
    sample("sniff", sniff, 1.6, 64, True),
    sample("dig", dig, 2.0, 96, False),
    sample("scream", scream, 1.5, 72, False),
    sample("stand_up", stand_up, 1.6, 64, False),
    sample("crawl_under", crawl_under, 1.2, 48, True,
           {"foglurker:cycle_distance": cycle_distance(UNDER_STRIDE, UNDER_DUTY)}),
    sample("jump_start", jump_start, 0.4, 48, False),
]


ANIMS += [
    sample("jump_air", jump_air, 1.0, 64, False, previous=ANIMS[-1][1]),
    sample("jump_land", jump_land, 0.5, 60, False),
    sample("climb_up", climb_up, 1.0, 64, True, {"foglurker:cycle_distance": CLIMB_DISTANCE}),
    sample("swipe_up", swipe_up, 0.7, 56, False),
    sample("maul", maul, 1.0, 60, True),
    sample("ceiling_crawl", ceiling_crawl, 1.0, 60, True, {"foglurker:cycle_distance": 16}),
    sample("fall", fall, 1.0, 60, True),
    sample("peek_left", lambda t: peek(t, 1), 1.2, 72, False),
    sample("peek_right", lambda t: peek(t, -1), 1.2, 72, False),
    sample("turn_in_place", turn_in_place, 1.0, 60, True, {"foglurker:cycle_distance": 45}),
    sample("flee", flee, 0.6, 48, True, {"foglurker:cycle_distance": 22}),
    sample("drop_from_hang", drop_from_hang, 0.8, 64, False),
    sample("stare", stare, 4.0, 144, True),
    sample("stare_tilt", stare_tilt, 3.0, 144, True),
    sample("head_spin", head_spin, 2.0, 120, False),
    sample("leap_back_up", leap_back_up, 1.0, 60, True, {"foglurker:cycle_distance": BACKUP_DISTANCE}),
    sample("leap_wiggle", leap_wiggle, 0.5, 36, True),
]


# ------------------------------------------------------------------ Animations 5.0: swimming, climbing down, feeding, the standing stare
SWIM_DISTANCE = 24.0


def swim(t):
    """Long and low through the water like an eel: a wave runs down the spine into a wide-sweeping tail, the long
    arms take turns raking back through the water, the hind legs trail and kick now and then."""
    P = Pose()
    a = TAU * t
    P.pos[I("pelvis")][1] += 0.6 * math.sin(2 * a + 0.4)
    # the wave: each segment of the spine swings a little behind the one in front of it
    P.rot[I("chest")][1] += 0.10 * math.sin(a)
    P.rot[I("belly")][1] += -0.13 * math.sin(a - 0.9)
    P.rot[I("pelvis")][1] += 0.09 * math.sin(a - 1.8)
    P.rot[I("pelvis")][2] += 0.05 * math.sin(a - 1.8)
    # neck and head held level and forward whatever the body does (the game turns the head to you)
    P.aim_z(I("neck"), (0.05 * math.sin(a + 0.6), -0.16, -1))
    P.aim_z(I("neck2"), (0, -0.04, -1))
    P.aim_z(I("head"), (0, 0.06, -1))
    P.rot[I("jaw")][0] += 0.14 + 0.04 * math.sin(2 * a)
    for k, (n, s) in enumerate(SIDES):
        u = (t + 0.5 * k) % 1.0
        if u < 0.55:   # the stroke: reaching forward, then raking back and down through the water
            e = smooth(u / 0.55)
            theta = 0.25 + 2.35 * e
            out, curl = 0.30, 0.10
        else:          # the recovery: swung out wide and forward again, fingers curled
            e = smooth((u - 0.55) / 0.45)
            theta = 2.60 - 2.35 * e
            out, curl = 0.30 + 0.55 * math.sin(math.pi * e), 0.10 + 0.35 * math.sin(math.pi * e)
        upper = (s * out, 0.55 * math.sin(theta) + 0.10, -math.cos(theta))
        lower = (s * (out * 0.5), 0.55 * math.sin(theta + 0.35) + 0.25, -math.cos(theta + 0.35))
        P.aim_y(I("arm_" + n), upper)
        P.aim_y(I("forearm_" + n), lower)
        P.aim_y(I("hand_" + n), (s * 0.05, 0.45 * math.sin(theta + 0.6) + 0.2, -math.cos(theta + 0.6)))
        for f in range(4):
            P.rot[I("finger_%s%d" % (n, f))] += [curl, 0, s * (f - 1.5) * 0.22 * (1 - curl)]
            P.rot[I("finger_%s%d_end" % (n, f))][0] += curl * 0.8
        # hind legs trailing straight back, kicking twice a cycle (each in turn)
        kick = math.sin(2 * a + math.pi * k)
        P.aim_y(I("leg_" + n), (s * 0.28, 0.30 + 0.12 * kick, 1))
        P.aim_y(I("shin_" + n), (s * 0.12, 0.22 - 0.18 * kick, 1))
        P.aim_y(I("foot_" + n), (0, 0.05, 1))
        for f in range(3):
            P.rot[I("toe_%s%d" % (n, f))][0] += 0.15 + 0.10 * kick
    # the tail does most of the pushing: a wide sweep, the wave running out to the tip
    nt = len(TAIL)
    for k, i in enumerate(TAIL):
        f = (k + 1) / nt
        side = (0.25 + 0.75 * f) * 0.85 * math.sin(a - 2.4 - 0.75 * k)
        P.aim_back(i, (math.sin(side), 0.04, math.cos(side)))
    return P


def climb_contact_down(phase, start_y):
    """Gripping while it climbs down: the hand or foot moves up the body exactly as fast as the game moves it down."""
    y, lift = climbing_contact(phase, start_y)
    return 2 * start_y - y, lift


def climb_down(t):
    """Down a wall head first, like a lizard down a tree: the pelvis at the top, the head lowest, bending out from the
    wall to look back; hands grip below, feet above, in turn; the tail up and over its back."""
    P = Pose()
    wave = math.sin(TAU * t)
    P.pos[I("pelvis")] = [0.72 * wave, -48, 4]
    P.rot[I("pelvis")] = [1.56, 0, -0.022 * wave]
    P.rot[I("belly")] = [-0.02, 0.04 * wave, 0]
    P.rot[I("chest")] = [-0.01, -0.06 * wave, 0]
    P.aim_z(I("neck"), (0.03 * wave, 1, -0.10))
    P.aim_z(I("neck2"), (0, 1, 0.30))
    P.aim_z(I("head"), (-0.05 * wave, 0.55, 1), roll=0.06 * wave)
    P.rot[I("jaw")][0] -= 0.35 + 0.08 * math.sin(2 * TAU * t)
    shoulder_y = P.pivot_world(I("arm_r"))[1]
    hip_y = P.pivot_world(I("leg_r"))[1]
    for k, (n, s) in enumerate(SIDES):
        y, lift = climb_contact_down(t + 0.5 * k, shoulder_y + 30)
        plant_hand(P, n, s, (s * (5.6 + 2.6 * lift), y, WALL_Z + 1.8 + 5.0 * lift), pole=(s, -0.20, 0.32))
        steady_chain(P, n, "arm", "forearm", "hand")
        level_limb(P, I("hand_" + n), (0, 1, -0.06))
        for f in range(4):
            finger, tip = I("finger_%s%d" % (n, f)), I("finger_%s%d_end" % (n, f))
            level_limb(P, finger, (s * (f - 1.5) * 0.13, 1, 0.09 + 0.20 * lift))
            length = 6 if f < 3 else 5
            dz = (WALL_Z + 4 * lift - P.pivot_world(tip)[2]) / length
            dz = max(-0.95, min(0.95, dz))
            level_limb(P, tip, (0, math.sqrt(1 - dz * dz), dz))
        y, lift = climb_contact_down(t + 0.5 * k + 0.55, hip_y - 20)
        plant_foot(P, n, s, (s * (4.4 + 1.6 * lift), y, WALL_Z + 2 + 4 * lift), pole=(s, -0.08, 0.42))
        steady_chain(P, n, "leg", "shin", "foot")
        level_limb(P, I("foot_" + n), (0, -1, -0.11))
        for f in range(3):
            toe = I("toe_%s%d" % (n, f))
            dz = (WALL_Z + 4 * lift - P.pivot_world(toe)[2]) / 6
            dz = max(-0.95, min(0.95, dz))
            level_limb(P, toe, (0, math.sqrt(1 - dz * dz), dz))
    # the tail up and over its back, curling, swaying
    for k, i in enumerate(TAIL):
        P.aim_back(i, (0.16 * math.sin(TAU * t - 0.42 * k), -1, 0.20 + 0.07 * k))
    return P


def feed(t):
    """Crouched over a kill, feeding: hands pinning it, the head plunging in and tearing, a wrench of the neck to the
    left, then to the right, and a few fast swallows after each."""
    P = Pose()
    bite = env(t, 0.10, 0.34, 0.42, 0.66) + env(t, 1.10, 1.34, 1.42, 1.66)
    gape = env(t, 0.00, 0.14, 0.20, 0.34) + env(t, 1.00, 1.14, 1.20, 1.34)
    wrench = env(t, 0.40, 0.52, 0.58, 0.80) - env(t, 1.40, 1.52, 1.58, 1.80)
    swallow = (env(t, 0.80, 0.83, 0.95, 0.99) * math.sin((t - 0.80) * 52)
               + env(t, 1.80, 1.83, 1.93, 1.97) * math.sin((t - 1.80) * 52))
    hunch = 0.5 + 0.5 * math.cos(TAU * t)
    P.pos[I("pelvis")] = [0, 13.0 + 0.4 * hunch, 22.5]
    P.rot[I("pelvis")] = [0.06, 0.05 * wrench, 0]
    P.rot[I("belly")] = [0.10 + 0.08 * bite, 0, 0.04 * wrench]
    P.rot[I("chest")] = [-0.32 + 0.12 * bite, -0.05 * wrench, 0]
    P.aim_z(I("neck"), (0.30 * wrench, -0.55 + 1.15 * bite + 0.08 * swallow, -1))
    P.aim_z(I("neck2"), (0.38 * wrench, -0.20 + 0.60 * bite, -1))
    P.aim_z(I("head"), (0.60 * wrench, -0.30 + 1.10 * bite, -1), roll=0.22 * wrench)
    P.rot[I("upper_jaw")][0] -= 0.22 * gape
    P.rot[I("jaw")][0] += 0.70 * gape - 0.10 * bite + 0.10 * abs(swallow)
    for n, s in SIDES:
        ground_grip(P, n, s, True, (s * 6.5, 16.0, -20.5), (s, -0.75, -0.20), hook=0.55)
        ground_grip(P, n, s, False, (s * 13, 22.0, 33), (s, -0.80, -0.42))
    tail_pose(P, t / 2, sway=0.22, clearance=0.8)
    P.turn(TAIL[-1], x=0.12, y=0.18 * math.sin(3 * math.pi * t))
    keep_head_up(P)
    return P


def stand_stare(t):
    """Standing at its full height, staring down at you: the neck rises and curves forward, the face tipped down about
    30 degrees; a slow deep breath, twitching fingers, the weight shifting, a slow head tilt and back."""
    P = stand(0, t * 0.9)   # (its breath, once every four seconds)
    rest = stand(0, 0)
    shift = math.sin(TAU * t / 4)
    P.pos[I("pelvis")][0] += 0.5 * shift
    P.rot[I("pelvis")][2] += 0.012 * shift
    for n, s in SIDES:
        plant_foot(P, n, s, rest.pivot_world(I("foot_" + n)), pole=(s * 0.2, 0.0, -1.0))
    tilt = env(t, 2.0, 2.6, 3.1, 3.8)
    P.aim_z(I("neck"), (0, -0.50, -1.0))
    P.aim_z(I("neck2"), (0, -0.12, -1.0))
    # The skull's final orientation in model space (identity is a level face looking straight ahead): tipped down
    # about 30 degrees at you, turning a little with the weight shift, and tilting over in the second half.
    P.set_world(I("head"), G.ry(0.03 * shift) @ G.rx(0.52) @ G.rz(0.30 * tilt))
    # the jaw only just parted (the standing pose lets it hang wide open)
    P.rot[I("jaw")][0] = REST_ROT[I("jaw")][0] - 0.12 + 0.03 * math.sin(TAU * t / 2)
    for n, f, onset, duration in (("l", 1, 0.6, 0.4), ("r", 3, 1.7, 0.5), ("l", 2, 3.2, 0.3)):
        twitch = env(t, onset, onset + duration * 0.35, onset + duration * 0.5, onset + duration)
        P.turn(I("finger_%s%d" % (n, f)), x=0.30 * twitch)
        P.turn(I("finger_%s%d_end" % (n, f)), x=0.25 * twitch)
    return P


ANIMS += [
    sample("swim", swim, 1.0, 60, True, {"foglurker:cycle_distance": SWIM_DISTANCE}),
    sample("climb_down", climb_down, 1.0, 64, True, {"foglurker:cycle_distance": CLIMB_DISTANCE}),
    sample("feed", feed, 2.0, 96, True),
    sample("stand_stare", stand_stare, 4.0, 96, True),
]


# ------------------------------------------------------------------ Christmas: dread, the divine grip, escape and the snow figure
# New clips only. All timing functions are periodic or return explicit endpoint
# poses; the existing 47 clips and their sampling remain untouched.


def christmas_contacts(P, t, gouge=0.0):
    """Fixed wrists/ankles; only the claw joints scrape and re-grip."""
    for side, s in SIDES:
        ground_grip(P, side, s, True, (s * 14, 20.8, -39), (s, -0.75, 0.12))
        ground_grip(P, side, s, False, (s * 11, 22, 32), (s, -0.64, -0.4))
        for f in range(4):
            rake = gouge * (0.65 + 0.35 * math.sin(TAU * t + f * 0.65 + s * 0.4))
            level_limb(P, I("finger_%s%d" % (side, f)),
                       (s * (1.45 - f) * (0.18 + 0.025 * rake), -0.20 - 0.10 * rake, -1))
            level_limb(P, I("finger_%s%d_end" % (side, f)),
                       (s * (1.45 - f) * 0.06, 0.85 + 0.40 * rake, -0.85 + 0.25 * rake))


def sky_dread(t):
    """2 s: two unequal skyward recoils over locked, widely braced paws."""
    t %= 2.0
    a = TAU * t / 2.0
    look = env(t, 0.10, 0.28, 0.43, 0.74) + env(t, 1.16, 1.25, 1.32, 1.48)
    flinch = env(t, 0.44, 0.60, 0.67, 0.94) + env(t, 1.32, 1.43, 1.49, 1.69)
    shiver = 0.23 * math.sin(13 * a) + 0.12 * math.sin(19 * a)
    P = Pose()
    P.pos[I("pelvis")] = [0.18 * math.sin(17 * a), 19.0 + shiver, 12]
    P.rot[I("pelvis")] = [0.015, 0.008 * math.sin(11 * a), 0.008 * math.sin(17 * a)]
    P.rot[I("belly")] = [-0.055, 0, -0.012 * math.sin(13 * a)]
    P.pos[I("chest")][1] -= 0.8 + 0.25 * flinch
    P.rot[I("chest")] = [-0.19 - 0.03 * flinch, 0, 0.012 * math.sin(17 * a)]
    P.aim_z(I("neck"), (0, -0.22 - 0.85 * look, -1))
    P.aim_z(I("neck2"), (0, -0.12 - 1.0 * look, -1))
    P.aim_z(I("head"), (0.12 * flinch, -0.10 - 1.10 * look, -1), roll=-0.08 * flinch)
    P.rot[I("jaw")][0] = 0.10 + 0.16 * flinch
    P.rot[I("upper_jaw")][0] = -0.015
    christmas_contacts(P, t / 2, 0.55 + 0.20 * math.sin(7 * a))
    # Curl back along the flank and under the belly, instead of sticking out
    # behind. A near-horizontal coil keeps the entire tail above the floor.
    for k, i in enumerate(TAIL):
        angle = (0.8, 1.65, 2.40, 2.92, 3.20, 3.48, 3.80)[k]
        angle += (0.004 + 0.025 * (k / 6) ** 3) * math.sin(17 * a - k * 0.6)
        P.aim_back(i, (math.sin(angle), 0.0, math.cos(angle)))
    keep_head_up(P)
    return P


def christmas_grip(roll=0.0, arch=0.0, yaw=0.0):
    """Keep the midpoint of the belly fixed inside the external stone hand."""
    P = Pose()
    P.rot[I("pelvis")] = [0.025 + 0.035 * arch, -0.10 * yaw, -0.40 * roll]
    P.rot[I("belly")] = [-0.04 - 0.07 * arch, 0.07 * yaw, 0.55 * roll]
    P.rot[I("chest")] = [-0.025 - 0.10 * arch, 0.16 * yaw, 0.65 * roll]
    P.pos[I("pelvis")] += np.array([0, 4.5, 5.5]) - P.world_point(I("belly"), (0, 0, -5.5))
    return P


def christmas_loose_fingers(P, n, s, curl=0.20, spread=0.05):
    for f in range(4):
        P.rot[I("finger_%s%d" % (n, f))] += [curl, 0, s * (f - 1.5) * spread]
        P.rot[I("finger_%s%d_end" % (n, f))][0] += 0.65 * curl
    for f in range(3):
        P.rot[I("toe_%s%d" % (n, f))][0] += 0.16 + 0.15 * curl


def held_struggle(t):
    """1.2 s: two unequal attempts to claw upward, with dangling bicycle kicks."""
    t %= 1.2
    a = TAU * t / 1.2
    first = env(t, 0.06, 0.20, 0.24, 0.55)
    second = env(t, 0.66, 0.76, 0.81, 1.10)
    effort = first + 0.68 * second
    twist = first - 0.70 * second
    P = christmas_grip(0.30 * twist, effort, twist)
    # The neutral hanging frame also gives the limp clip a nearby entry pose.
    P.aim_z(I("neck"), (0.30 * twist, 0.65 - 1.7 * effort, -1))
    P.aim_z(I("neck2"), (0.50 * twist, 0.85 - 2.1 * effort, -1))
    P.aim_z(I("head"), (0.90 * twist, 1.1 - 2.3 * effort, -1), roll=0.22 - 0.48 * twist)
    P.rot[I("jaw")][0] = 0.70 + 0.60 * effort
    P.rot[I("upper_jaw")][0] = -0.08 - 0.18 * effort
    for k, (n, s) in enumerate(SIDES):
        claw = effort * (0.88 + 0.12 * s * math.sin(a))
        pedal = effort * math.sin(2 * a + k * math.pi + 0.42 * math.sin(a))
        level_limb(P, I("arm_" + n), (s * (0.09 + 0.70 * claw), 1 - 0.45 * claw, 0.08 + 0.15 * claw))
        level_limb(P, I("forearm_" + n), (-s * 0.10 * claw, 1 - 2.05 * claw, 0.06 + 0.80 * claw))
        level_limb(P, I("hand_" + n), (-s * 0.20 * claw, 1 - 2.4 * claw, 0.15 + 0.65 * claw))
        level_limb(P, I("leg_" + n), (s * (0.08 + 0.24 * effort), 1 - 0.28 * effort, -0.07 + 0.95 * pedal))
        level_limb(P, I("shin_" + n), (s * 0.04, 1, 0.08 - 1.25 * pedal))
        level_limb(P, I("foot_" + n), (s * 0.03, 1, 0.18 - 0.65 * pedal))
        christmas_loose_fingers(P, n, s, 0.20 + 0.65 * claw, 0.06 + 0.14 * claw)
    for k, i in enumerate(TAIL):
        wave = 1.55 * effort * math.sin(2 * a - k * 0.53 + 0.3 * math.sin(a))
        P.aim_back(i, (wave, 1 - 1.65 * effort * (0.6 + 0.4 * math.sin(a - k * 0.45)), 0.08 + 0.70 * effort))
    return P


def held_limp(t):
    """2 s: shared six-degree pendulum, drooped head, one tiny late hand twitch."""
    t %= 2.0
    a = TAU * t / 2
    sway = math.tan(math.radians(6)) * math.sin(a)
    P = christmas_grip()
    P.aim_z(I("neck"), (0, 0.65, -1))
    P.aim_z(I("neck2"), (0, 0.85, -1))
    P.aim_z(I("head"), (0, 1.1, -1), roll=0.22)
    P.rot[I("jaw")][0] = 0.70
    P.rot[I("upper_jaw")][0] = -0.08
    for n, s in SIDES:
        for part, x, z in (("arm", 0.09, 0.08), ("forearm", 0, 0.06), ("hand", 0, 0.15),
                           ("leg", 0.08, -0.07), ("shin", 0.04, 0.08), ("foot", 0.03, 0.18)):
            level_limb(P, I(part + "_" + n), (s * x + sway, 1, z))
        christmas_loose_fingers(P, n, s, 0.20, 0.06)
    for i in TAIL:
        P.aim_back(i, (sway, 1, 0.08))
    # 0.067 seconds = four samples at 60 fps, with eased rise and fall.
    twitch = env(t, 1.700, 1.725, 1.733, 1.767)
    P.turn(I("hand_l"), z=math.radians(4) * twitch)
    return P


def christmas_pry():
    """Peak escape effort: pelvis and ribcage corkscrew against one another."""
    P = christmas_grip(1.05, 1.3, 1.7)
    P.aim_z(I("neck"), (-0.5, -0.9, -1), roll=0.25)
    P.aim_z(I("neck2"), (-0.7, -0.75, -1), roll=0.15)
    P.aim_z(I("head"), (-0.5, -0.55, -1), roll=-0.4)
    P.rot[I("jaw")][0] = 1.35
    P.rot[I("upper_jaw")][0] = -0.30
    for n, s in SIDES:
        swing_limb(P, I("arm_" + n), (s * 1.5, -0.15, 0.25))
        swing_limb(P, I("forearm_" + n), (s * 1.0, 0.12, -0.35))
        swing_limb(P, I("hand_" + n), (s * 0.8, -0.2, -0.6))
        level_limb(P, I("leg_" + n), (s * 0.30, 1, -0.1))
        level_limb(P, I("shin_" + n), (s * 0.13, 1, 0.18))
        level_limb(P, I("foot_" + n), (s * 0.05, 1, 0.2))
        christmas_loose_fingers(P, n, s, 0.5, 0.24)
    for k, i in enumerate(TAIL):
        P.aim_back(i, (0.65 * math.sin(k * 0.65), -0.6, 1))
    return P


def break_free(t):
    """1 s: tear wide, recoil head-down, and hand off exactly to fall(0)."""
    if t <= 0:
        return held_struggle(0)
    if t >= 1:
        return fall(0)
    peak = christmas_pry()
    if t < 0.43:
        P = between(held_struggle(0), peak, smooth(t / 0.43))
        # Fold the knees briefly before the downward kick at peak effort.
        gather = env(t, 0, 0.14, 0.19, 0.40)
        for n, s in SIDES:
            P.turn(I("leg_" + n), x=-0.55 * gather)
            P.turn(I("shin_" + n), x=0.9 * gather)
        return P
    released = flight_pose("reach")
    released.rot[I("pelvis")][0] = 0.27
    released.rot[I("chest")][0] = 0.08
    released.rot[I("jaw")][0] = 1.05
    for k, i in enumerate(TAIL):
        released.aim_back(i, (0.20 * math.sin(k * 0.6), -0.75, 1))
    if t < 0.68:
        return between(peak, released, smooth((t - 0.43) / 0.25))
    return between(released, fall(0), smooth((t - 0.68) / 0.32))


def enraged_glare(t):
    """3 s: three ragged breaths, fixed gaze, claw gouges and a whipping tail."""
    t %= 3.0
    a = TAU * t / 3
    breath = (env(t, 0.08, 0.24, 0.30, 0.74)
              + 0.82 * env(t, 0.96, 1.09, 1.16, 1.61)
              + 1.12 * env(t, 1.97, 2.19, 2.30, 2.87))
    P = Pose()
    P.pos[I("pelvis")] = [0, 14.4 + 0.25 * breath, 12 + 0.75 * math.sin(a)]
    P.rot[I("pelvis")] = [0.025, 0, 0]
    P.rot[I("belly")] = [-0.12 - 0.045 * breath, 0, 0]
    P.pos[I("chest")] += [0, -0.9 * breath, -0.55 * breath]
    P.rot[I("chest")] = [-0.20 - 0.075 * breath, 0, 0]
    P.aim_z(I("neck"), (0, -0.75, -1))
    # Same counter-rotation as stare: world-forward head, zero animation
    # offset on the head bone, leaving the game's player-tracking free.
    P.set_world(I("neck2"), euler(REST_ROT[I("head")]).T)
    P.rot[I("jaw")][0] = 0.10 + 0.48 * breath
    P.rot[I("upper_jaw")][0] = -0.025 - 0.06 * breath
    christmas_contacts(P, t, 0.20 + 0.75 * breath)
    tail_pose(P, 4 * t / 3 + 0.035 * math.sin(a), sway=1.45, droop=0.9, clearance=0.85)
    return P


def frozen_stand(t):
    """Clock-independent listening silhouette; preserve the standing lower body."""
    P = stand_idle(0)
    P.rot[I("belly")][0] = 0.20
    P.rot[I("chest")][0] = 0.68
    P.pos[I("arm_r")][1] -= 0.65
    P.pos[I("arm_l")][1] += 0.45
    P.aim_z(I("neck"), (0, -0.60, -1))
    P.aim_z(I("neck2"), (0, 0.16, -1))
    P.set_world(I("head"), G.rx(0.12) @ G.rz(math.radians(25)))
    P.rot[I("jaw")][0] = 0.15
    P.rot[I("upper_jaw")][0] = -0.015
    for n, s in SIDES:
        level_limb(P, I("arm_" + n), (s * 0.09, 1, 0.01))
        level_limb(P, I("forearm_" + n), (s * 0.025, 1, 0.025))
        level_limb(P, I("hand_" + n), (s * 0.02, 1, 0.08))
        for f in range(4):
            level_limb(P, I("finger_%s%d" % (n, f)), (s * (f - 1.5) * 0.065, 1, 0.07))
            level_limb(P, I("finger_%s%d_end" % (n, f)), (s * (f - 1.5) * 0.035, 1, 0.20))
    tail_pose(P, 0, sway=0.03, droop=5.0, clearance=2.0)
    for n, s in SIDES:
        level_limb(P, I("foot_" + n), (0, 0, -1))
        for f in range(3):
            level_limb(P, I("toe_%s%d" % (n, f)), (s * (1 - f) * 0.20, 0.10, -1))
    return P


def christmas_key_all(clip):
    """Explicit rest keys on unchanged bones make every new clip full-body."""
    name, animation = clip
    end = ("%.3f" % animation["animation_length"]).rstrip("0").rstrip(".")
    for bone in BONES:
        if bone.name not in animation["bones"]:
            animation["bones"][bone.name] = {"rotation": {
                t: {"vector": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"}
                for t in ("0", end)}}
    return name, animation


ANIMS += [
    christmas_key_all(sample("sky_dread", sky_dread, 2.0, 120, True)),
    christmas_key_all(sample("held_struggle", held_struggle, 1.2, 72, True)),
    christmas_key_all(sample("held_limp", held_limp, 2.0, 120, True)),
    christmas_key_all(sample("break_free", break_free, 1.0, 60, False)),
    christmas_key_all(sample("enraged_glare", enraged_glare, 3.0, 180, True)),
    christmas_key_all(sample("frozen_stand", frozen_stand, 2.0, 120, True)),
]


# ------------------------------------------------------------------ Christmas batch 5: the grab, the lift, landing, calming
# Four more clips for the Crucifix's scene and the rage, built from the clips around them so every one starts and ends
# on a pose its neighbour already uses (no pop at either end). The 53 clips above are untouched.


def christmas_jolt():
    """The instant the hand closes: snatched off its feet, limbs flung wide, jaw open."""
    P = christmas_grip(0.0, 0.9, 0.0)
    P.aim_z(I("neck"), (0, -0.55, -1))
    P.aim_z(I("neck2"), (0, -0.70, -1))
    P.aim_z(I("head"), (0, -0.85, -1), roll=0.0)
    P.rot[I("jaw")][0] = 1.25
    P.rot[I("upper_jaw")][0] = -0.25
    for n, s in SIDES:
        level_limb(P, I("arm_" + n), (s * 0.95, 0.35, -0.35))
        level_limb(P, I("forearm_" + n), (s * 0.85, 0.15, -0.55))
        level_limb(P, I("hand_" + n), (s * 0.70, 0.10, -0.70))
        level_limb(P, I("leg_" + n), (s * 0.55, 0.85, 0.35))
        level_limb(P, I("shin_" + n), (s * 0.20, 1, 0.55))
        level_limb(P, I("foot_" + n), (s * 0.10, 1, 0.45))
        christmas_loose_fingers(P, n, s, 0.05, 0.30)
    for k, i in enumerate(TAIL):
        P.aim_back(i, (0.25 * math.sin(k * 0.7), 0.55 + 0.05 * k, 1))
    return P


def held_grabbed(t):
    """0.8 s: from cowering on the ground, snatched up, flung wide, then curling into the grip."""
    if t <= 0:
        return sky_dread(0)
    if t >= 0.8:
        return held_struggle(0)
    jolt = christmas_jolt()
    if t < 0.22:
        return between(sky_dread(0), jolt, smooth(t / 0.22))
    if t < 0.38:
        return jolt
    return between(jolt, held_struggle(0), smooth((t - 0.38) / 0.42))


def held_lift(t):
    """2 s: carried upward. Heavy limbs trail below, the head cranes down at the ground left behind, now and then a
    weak grab at nothing."""
    t %= 2.0
    a = TAU * t / 2.0
    grab = env(t, 0.55, 0.70, 0.78, 1.05) + 0.6 * env(t, 1.45, 1.55, 1.60, 1.85)
    P = christmas_grip(0.06 * math.sin(a), 0.15 * grab, 0.10 * math.sin(a + 0.6))
    P.aim_z(I("neck"), (0.05 * math.sin(a), 0.95, -1))
    P.aim_z(I("neck2"), (0.08 * math.sin(a), 1.20, -1))
    P.aim_z(I("head"), (0.12 * math.sin(a), 1.45, -1), roll=0.10 * math.sin(a))
    P.rot[I("jaw")][0] = 0.55 + 0.25 * grab
    P.rot[I("upper_jaw")][0] = -0.06
    for k, (n, s) in enumerate(SIDES):
        lag = 0.10 * math.sin(a - 0.5 - k * 0.4)   # the limbs swing a little behind the body
        reach = grab * (1.0 if n == "r" else 0.7)
        level_limb(P, I("arm_" + n), (s * 0.06 + lag, 1 - 0.55 * reach, 0.05 + 0.40 * reach))
        level_limb(P, I("forearm_" + n), (lag, 1 - 0.75 * reach, 0.05 + 0.55 * reach))
        level_limb(P, I("hand_" + n), (lag, 1 - 0.60 * reach, 0.12 + 0.45 * reach))
        level_limb(P, I("leg_" + n), (s * 0.05 + lag, 1, -0.04))
        level_limb(P, I("shin_" + n), (s * 0.03 + lag, 1, 0.05))
        level_limb(P, I("foot_" + n), (s * 0.02 + lag, 1, 0.14))
        christmas_loose_fingers(P, n, s, 0.15 + 0.70 * reach, 0.06)
    for k, i in enumerate(TAIL):
        P.aim_back(i, (0.06 * math.sin(a - k * 0.45), 1, 0.05))
    return P


def enraged_land(t):
    """0.9 s: it hits the ground from the fall, hard, takes the blow in its forelegs (the jump's own landing, paws and
    all, with the jaw open) and comes up into the glare."""
    if t <= 0:
        return fall(0)
    if t >= 0.9:
        return enraged_glare(0)
    if t < 0.55:
        P = jump_land(t * 0.5 / 0.55)   # (its landing runs to idle(0) at 0.5)
        if t < 0.10:
            P = between(fall(0), P, smooth(t / 0.10))
        P.rot[I("jaw")][0] = max(P.rot[I("jaw")][0], 0.95 * (1 - smooth(t / 0.55)) + 0.10)
        return P
    return between(idle(0), enraged_glare(0), smooth((t - 0.55) / 0.35))


def enraged_calm(t):
    """1.5 s: the rage goes out of it: one long breath out, the shoulders sink, the head drops and turns away."""
    if t <= 0:
        return enraged_glare(0)
    if t >= 1.5:
        return idle(0)
    sag = enraged_glare(0)
    sag.pos[I("chest")] += [0, 1.2, 0.4]
    sag.rot[I("chest")][0] -= 0.10
    sag.aim_z(I("neck"), (0.20, -0.20, -1))
    sag.aim_z(I("neck2"), (0.30, 0.10, -1))
    sag.aim_z(I("head"), (0.45, 0.25, -1), roll=0.08)
    sag.rot[I("jaw")][0] = 0.30
    if t < 0.7:
        return between(enraged_glare(0), sag, smooth(t / 0.7))
    return between(sag, idle(0), smooth((t - 0.7) / 0.8))


ANIMS += [
    christmas_key_all(sample("held_grabbed", held_grabbed, 0.8, 48, False)),
    christmas_key_all(sample("held_lift", held_lift, 2.0, 120, True)),
    christmas_key_all(sample("enraged_land", enraged_land, 0.9, 54, False)),
    christmas_key_all(sample("enraged_calm", enraged_calm, 1.5, 90, False)),
]


def report():
    """Numbers worth checking: hands and feet on the ground, how tall it stands, where its hands reach standing up."""
    P = stand(0, 0)
    head_top = P.world_point(I("head"), (0, -5, -3))
    neck_top = P.pivot_world(I("neck"))
    tip = P.world_point(I("finger_r1_end"), (0, 6, 0))
    knee = P.pivot_world(I("shin_r"))
    top = min(head_top[1], neck_top[1])
    print("standing: %.1f px tall; fingertips %.1f px above the ground, knees %.1f" % (GROUND - top, GROUND - tip[1], GROUND - knee[1]))
    W = walk(0.3, 0)
    for n, _ in SIDES:
        print("walk: wrist %s y %.2f (ground target %.2f)" % (n, W.pivot_world(I("hand_" + n))[1], GROUND - 3.2))
    return GROUND - top


if __name__ == "__main__":
    height = report()
    doc = {"format_version": "1.8.0", "foglurker:stand_height": round(float(height), 2),
           "animations": {"animation.big_lurker." + n: a for n, a in ANIMS}}
    with open(sys.argv[1], "w") as f:
        json.dump(doc, f, separators=(",", ":"))
    print("wrote", sys.argv[1], len(ANIMS), "animations")
