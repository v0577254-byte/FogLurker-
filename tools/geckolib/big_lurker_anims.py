"""The big one's animations, written out as a GeckoLib animation file.

Usage: python3 tools/geckolib/big_lurker_anims.py OUT.animation.json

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


def tail_pose(P, wave_phase, sway=0.15, droop=0.9, hang=False, curl=0.0):
    """Lays the tail from the hips: down to the ground and along it behind (dragging), swinging in a wave that runs
    down it from the root to the tip. Hanging, it hangs (toward the model's -y, the world's down once it is flipped)."""
    n = len(TAIL)
    spec = []
    for k in range(n):
        f = (k + 1) / n
        side = sway * math.sin(TAU * wave_phase - k * 0.9) * (0.3 + f) + curl * f
        spec.append((-droop if hang else droop, side))
    dirs = G.drape(P.pivot_world(TAIL[0]), spec, TAIL_LEN, TAIL_HALF, -1e9 if hang else GROUND)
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


def tpose(t):
    """The reference pose (the showcase uses it to show the whole body): upright and straight, legs straight under the
    hips, arms and fingers straight out to the sides, the neck up out of the chest and the head facing forward."""
    P = Pose()
    pel = I("pelvis")
    P.rot[pel] = [-1.55, 0, 0]
    reach = 0.99 * (REST_POS[I("shin_r")][1] + REST_POS[I("foot_r")][1])
    hip_local = REST_POS[I("leg_r")]
    off = (euler(P.rot[pel]) @ hip_local)[1]
    ankle_y = GROUND - 1.6
    P.pos[pel] = [0, ankle_y - reach - off, 4]
    for n, s in SIDES:
        hip = P.pivot_world(I("leg_" + n))
        plant_foot(P, n, s, np.array([hip[0] + s * 1.2, ankle_y, hip[2]]), pole=(s * 0.1, 0.0, -1.0))
    P.aim_z(I("neck"), (0, -1.0, -0.35))
    P.aim_z(I("neck2"), (0, -0.4, -1.0))
    P.aim_z(I("head"), (0, 0.05, -1.0))
    for n, s in SIDES:
        for b in ("arm_", "forearm_", "hand_"):
            P.aim_y(I(b + n), (s, 0.0, 0.0))
    tail_pose(P, 0.0, sway=0.0, droop=5.0)
    return P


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


# ------------------------------------------------------------------ export
def wrap(a):
    return (a + math.pi) % TAU - math.pi


def sample(name, fn, length, frames, loop, extra=None):
    times = [length * k / frames for k in range(frames + (0 if loop else 1))]
    rots = []
    poss = []
    for t in times:
        P = fn(t)
        rots.append(P.rot - REST_ROT)
        poss.append(P.pos - REST_POS)
    rots = np.unwrap(np.array([[[wrap(v) for v in b] for b in r] for r in rots]), axis=0)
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
    sample("tpose", tpose, 1.0, 1, True),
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
