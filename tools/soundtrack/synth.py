"""Small offline synthesizer for the Fog Lurker soundtrack motifs.

Everything is made from oscillators and noise with numpy: no samples, no downloads,
no outside services. Every voice returns a mono numpy array peaking at `vel`, so the
gains in score.py read directly as loudness.
"""
import math

import numpy as np

SR = 44100


# ---------------------------------------------------------------- basics

def hz(midi):
    return 440.0 * 2.0 ** ((midi - 69) / 12.0)


def nsamp(seconds):
    return max(1, int(round(seconds * SR)))


def secs(n):
    return np.arange(n) / SR


def norm(x, peak=1.0):
    m = float(np.max(np.abs(x))) if len(x) else 0.0
    return x * (peak / m) if m > 0 else x


def ar(n, attack, release):
    """Linear attack, hold, linear release over n samples."""
    e = np.ones(n)
    na = min(n, max(1, int(attack * SR)))
    e[:na] = np.linspace(0.0, 1.0, na, endpoint=False)
    nr = min(n - na, max(1, int(release * SR)))
    if nr > 0:
        e[n - nr:] *= np.linspace(1.0, 0.0, nr)
    return e


def fft_band(x, lo=None, hi=None, order=4):
    """Smooth band-pass by FFT. The filter is circular, so a loop stays seamless."""
    n = len(x)
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(n, 1.0 / SR)
    mask = np.ones_like(f)
    with np.errstate(divide="ignore", over="ignore"):
        if lo:
            mask *= 1.0 / (1.0 + (lo / np.maximum(f, 1e-9)) ** order)
        if hi:
            mask *= 1.0 / (1.0 + (f / hi) ** order)
    return np.fft.irfft(spec * mask, n)


def fftconv(a, b):
    n = len(a) + len(b) - 1
    size = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(a, size) * np.fft.rfft(b, size), size)[:len(a)]


def loop_freq(f, loop_seconds):
    """Nudge a frequency so it completes a whole number of cycles in the loop."""
    return max(1, round(f * loop_seconds)) / loop_seconds


# ---------------------------------------------------------------- additive core

def saw_w(cutoff, order=2.0):
    return lambda k, fk: (1.0 / k) / math.sqrt(1.0 + (fk / cutoff) ** (2 * order))


VOWELS = {
    "ah": [(800, 1.0, 130), (1150, 0.6, 140), (2900, 0.25, 260)],
    "oo": [(350, 1.0, 90), (600, 0.35, 110), (2400, 0.08, 200)],
    "oh": [(450, 1.0, 100), (800, 0.5, 120), (2830, 0.1, 200)],
}


def formant_w(vowel):
    shape = VOWELS[vowel]
    return lambda k, fk: (1.0 / k ** 0.7) * sum(
        g * math.exp(-((fk - f0) / bw) ** 2) for f0, g, bw in shape) + 0.12 / k


def additive(f, n, weight, rng, vib=0.0, vib_rate=5.0, cents=0.0, top=12000.0, max_h=80):
    f = f * 2.0 ** (cents / 1200.0)
    t = secs(n)
    ph = 2 * np.pi * f * t
    if vib:
        ph = ph + (f * vib / vib_rate) * (1.0 - np.cos(2 * np.pi * vib_rate * t))
    out = np.zeros(n)
    k = 1
    while k * f < top and k <= max_h:
        w = weight(k, k * f)
        if w > 1e-4:
            out += w * np.sin(k * ph + rng.uniform(0, 2 * np.pi))
        k += 1
    return out


# ---------------------------------------------------------------- voices

def musicbox(f, vel, rng, ring=2.2, warble=0.0):
    """Tuned-tine music box; `warble` adds a slow, worn pitch wobble (old memory)."""
    n = nsamp(ring)
    t = secs(n)
    out = np.zeros(n)
    for ratio, amp, tau in ((1.0, 1.0, 1.1), (2.0, 0.12, 0.5), (5.4, 0.22, 0.18), (8.93, 0.07, 0.08)):
        fr = f * ratio
        if fr > 15000:
            continue
        ph = 2 * np.pi * fr * t
        if warble:
            ph = ph + (fr * warble / 0.7) * (1.0 - np.cos(2 * np.pi * 0.7 * t))
        out += amp * np.exp(-t / tau) * np.sin(ph)
    return norm(out * ar(n, 0.002, 0.05), vel)


# Jean-Claude Risset's published additive bell recipe: (ratio, offset Hz, amp, length share)
RISSET = [(0.56, 0, 1.0, 1.0), (0.56, 1.0, 0.67, 0.9), (0.92, 0, 1.0, 0.65), (0.92, 1.7, 1.8, 0.55),
          (1.19, 0, 2.67, 0.325), (1.7, 0, 1.67, 0.35), (2.0, 0, 1.46, 0.25), (2.74, 0, 1.33, 0.2),
          (3.0, 0, 1.33, 0.15), (3.76, 0, 1.0, 0.1), (4.07, 0, 1.33, 0.075)]


def bell(f, vel, rng, length=4.0):
    n = nsamp(length)
    t = secs(n)
    out = np.zeros(n)
    for ratio, add, amp, share in RISSET:
        fr = f * ratio + add
        if fr < 15000:
            out += amp * np.exp(-t / (share * length / 4.0)) * np.sin(2 * np.pi * fr * t + rng.uniform(0, 6.28))
    return norm(out * ar(n, 0.001, 0.05), vel)


def glass(f, vel, rng, length=2.5):
    """Cold glassy tone: a few odd partials, slow decay."""
    n = nsamp(length)
    t = secs(n)
    out = sum(a * np.exp(-t / tau) * np.sin(2 * np.pi * f * k * t)
              for k, a, tau in ((1, 1.0, 1.4), (3, 0.3, 0.6), (5, 0.1, 0.3)) if f * k < 15000)
    return norm(out * ar(n, 0.004, 0.05), vel)


def pad(f, dur, vel, rng, cutoff=1400, attack=1.5, release=2.5, spread=(-7, 0, 6), vib=0.002):
    n = nsamp(dur + release)
    out = sum(additive(f, n, saw_w(cutoff), rng, vib=vib, vib_rate=0.25 + 0.1 * i, cents=c)
              for i, c in enumerate(spread))
    return norm(out, vel) * ar(n, attack, release)


def strings(f, dur, vel, rng, release=1.2):
    """Single warm bowed line (a pad with a quicker attack and gentle vibrato)."""
    return pad(f, dur, vel, rng, cutoff=1800, attack=0.18, release=release, spread=(-5, 4), vib=0.004)


def choir(f, dur, vel, rng, vowel="ah", attack=1.2, release=2.0, voices=3):
    n = nsamp(dur + release)
    w = formant_w(vowel)
    out = sum(additive(f, n, w, rng, vib=0.006, vib_rate=4.6 + 0.45 * i + rng.uniform(-0.2, 0.2),
                       cents=rng.uniform(-9, 9)) for i in range(voices))
    out = norm(out) + 0.04 * norm(fft_band(rng.standard_normal(n), 500, 3500))
    return norm(out, vel) * ar(n, attack, release)


def brass(f, dur, vel, rng, release=0.4):
    n = nsamp(dur + release)
    t = secs(n)
    dark = additive(f, n, saw_w(500 + 2 * f), rng, cents=-4) + additive(f, n, saw_w(500 + 2 * f), rng, cents=5)
    bright = additive(f, n, saw_w(2200 + 4 * f), rng)
    opening = (1 - np.exp(-t / 0.12)) * np.exp(-t / (0.6 * dur + 0.2))
    x = np.tanh(1.6 * (norm(dark) + 0.6 * norm(bright) * opening))
    return norm(x * ar(n, 0.06, release), vel)


def bass(f, dur, vel, rng, cutoff=600, drive=2.0, release=0.08):
    n = nsamp(dur + release)
    t = secs(n)
    x = norm(additive(f, n, saw_w(cutoff), rng) + 0.5 * np.sin(2 * np.pi * f * t))
    x = np.tanh(drive * x) * (0.6 + 0.4 * np.exp(-t / 0.15))
    return norm(x * ar(n, 0.005, release), vel)


def screech(f, dur, vel, rng):
    n = nsamp(dur + 0.15)
    x = sum(additive(f, n, saw_w(5000), rng, vib=0.012, vib_rate=7.0, cents=c) for c in (-18, 0, 15))
    return norm(np.tanh(2.0 * norm(x)) * ar(n, 0.01, 0.15), vel)


def drone(f, loop_seconds, vel, rng):
    """A drone exactly one loop long whose partials all complete whole cycles: seamless."""
    n = nsamp(loop_seconds)
    t = secs(n)
    x = np.zeros(n)
    for ratio, amp in ((1.0, 1.0), (1.0035, 0.5), (2.0, 0.35), (3.01, 0.15)):
        x += amp * np.sin(2 * np.pi * loop_freq(f * ratio, loop_seconds) * t + rng.uniform(0, 6.28))
    lfo = loop_freq(0.07, loop_seconds)
    return norm(x * (0.8 + 0.2 * np.sin(2 * np.pi * lfo * t)), vel)


def loop_noise(loop_seconds, lo, hi, vel, rng, swell=0.0):
    n = nsamp(loop_seconds)
    x = fft_band(rng.standard_normal(n), lo, hi)
    if swell:
        t = secs(n)
        x *= 1.0 - swell * 0.5 * (1 + np.cos(2 * np.pi * loop_freq(1 / 12.0, loop_seconds) * t))
    return norm(x, vel)


def kick(vel, rng, f0=48, f1=140, tau_p=0.035, tau=0.32, length=0.6):
    n = nsamp(length)
    t = secs(n)
    f = f0 + (f1 - f0) * np.exp(-t / tau_p)
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / tau)
    click = norm(fft_band(rng.standard_normal(n), 2000, 8000)) * np.exp(-t / 0.004) * 0.3
    return norm(np.tanh(1.5 * (x + click)) * ar(n, 0.001, 0.02), vel)


def tom(f, vel, rng):
    return kick(vel, rng, f0=f, f1=f * 1.8, tau_p=0.05, tau=0.22, length=0.5)


def noise_hit(vel, rng, lo, hi, tau, length=None):
    length = length or tau * 6
    n = nsamp(length)
    x = fft_band(rng.standard_normal(n), lo, hi) * np.exp(-secs(n) / tau)
    return norm(x * ar(n, 0.001, 0.01), vel)


def tick(vel, rng, low=False):
    return noise_hit(vel, rng, 1200 if low else 3000, 6000 if low else 12000, 0.004, 0.04)


def snare(vel, rng):
    n = nsamp(0.5)
    t = secs(n)
    body = np.sin(2 * np.pi * 185 * t) * np.exp(-t / 0.06)
    return norm(norm(body) * 0.6 + noise_hit(1.0, rng, 300, 6000, 0.09, 0.5), vel)


def metal(f, vel, rng, length=2.0):
    n = nsamp(length)
    t = secs(n)
    x = np.zeros(n)
    for r, tau in ((1, 1.2), (1.47, 0.9), (2.09, 0.7), (2.56, 0.5), (3.18, 0.4), (4.07, 0.3), (5.3, 0.2)):
        x += np.exp(-t / (tau * length / 2)) * np.sin(2 * np.pi * f * r * t + rng.uniform(0, 6.28))
    x = norm(x) + 0.5 * noise_hit(1.0, rng, 2000, 9000, 0.03, length)
    return norm(x * ar(n, 0.001, 0.05), vel)


def beep(f, vel, length=0.12):
    n = nsamp(length)
    return norm(np.sin(2 * np.pi * f * secs(n)) * ar(n, 0.005, 0.02), vel)


def glide(f0, f1, length, vel):
    n = nsamp(length)
    t = secs(n)
    f = f0 * (f1 / f0) ** (t / length)
    return norm(np.sin(2 * np.pi * np.cumsum(f) / SR) * ar(n, 0.01, length * 0.7), vel)


def siren(loop_seconds, f_lo, f_hi, period, vel, rng):
    """Two-tone sweeping siren exactly one loop long (period must divide the loop)."""
    n = nsamp(loop_seconds)
    t = secs(n)
    f = f_lo + (f_hi - f_lo) * (0.5 - 0.5 * np.cos(2 * np.pi * t / period))
    ph = 2 * np.pi * np.cumsum(f) / SR
    x = np.sin(ph) + 0.3 * np.sin(2 * ph) + 0.1 * np.sin(3 * ph)
    return norm(fft_band(x, 200, 2500), vel)


def riser(length, vel, rng):
    n = nsamp(length)
    t = secs(n)
    x = norm(fft_band(rng.standard_normal(n), 800, 9000)) + 0.3 * glide(200, 2000, length, 1.0)[:n]
    return norm(x * (t / length) ** 2 * ar(n, 0.01, 0.03), vel)


def breath(length, vel, rng):
    n = nsamp(length)
    t = secs(n)
    env = np.minimum(1.0, t / (0.8 * length)) ** 2
    env[int(0.9 * n):] *= np.linspace(1, 0, n - int(0.9 * n))
    return norm(fft_band(rng.standard_normal(n), 300, 2000) * env, vel)


def heartbeat(vel, rng):
    a = kick(1.0, rng, f0=40, f1=70, tau_p=0.03, tau=0.15, length=0.6)
    b = kick(0.7, rng, f0=38, f1=65, tau_p=0.03, tau=0.15, length=0.6)
    out = np.zeros(nsamp(0.9))
    out[:len(a)] += a
    i = nsamp(0.28)
    out[i:i + len(b)] += b[:len(out) - i]
    return norm(out, vel)


# ---------------------------------------------------------------- mixing

def reverb(send, seconds, rng, damp=6000.0):
    n = nsamp(seconds)
    t = secs(n)
    pre = nsamp(0.02)
    wet = np.zeros_like(send)
    for ch in range(2):
        ir = fft_band(rng.standard_normal(n) * np.exp(-6.91 * t / seconds), 80, damp)
        ir = np.concatenate([np.zeros(pre), ir / math.sqrt(float(np.sum(ir ** 2)))])
        wet[ch] = fftconv(send[ch], ir)
    return wet


class Mix:
    """A stereo timeline in bars and beats (bars count from 1)."""

    def __init__(self, bpm, bars, rng, beats_per_bar=4, loop=True, tail=10.0):
        self.spb = 60.0 / bpm
        self.bpb = beats_per_bar
        self.length = bars * beats_per_bar * self.spb
        self.loop = loop
        self.rng = rng
        n = nsamp(self.length + tail)
        self.dry = np.zeros((2, n))
        self.send = np.zeros((2, n))

    def at(self, bar, beat=0.0):
        return ((bar - 1) * self.bpb + beat) * self.spb

    def beats(self, b):
        return b * self.spb

    def put(self, x, when, gain=1.0, pan=0.0, rev=0.25):
        i = int(round(max(0.0, when) * SR))
        n = min(len(x), self.dry.shape[1] - i)
        if n <= 0:
            return
        a = (pan + 1) * math.pi / 4
        gl, gr = math.cos(a) * math.sqrt(2), math.sin(a) * math.sqrt(2)
        seg = x[:n] * gain
        self.dry[0, i:i + n] += seg * gl
        self.dry[1, i:i + n] += seg * gr
        if rev:
            self.send[0, i:i + n] += seg * gl * rev
            self.send[1, i:i + n] += seg * gr * rev

    def put_loop(self, x, gain=1.0, pan=0.0, rev=0.0):
        """A bed exactly one loop long (drone, noise, siren), laid from 0."""
        self.put(x[:nsamp(self.length)], 0.0, gain, pan, rev)

    def render(self, reverb_seconds=4.0, damp=6000.0):
        out = self.dry + reverb(self.send, reverb_seconds, self.rng, damp)
        end = nsamp(self.length)
        if self.loop:
            tail = out[:, end:]
            out = out[:, :end].copy()
            k = min(tail.shape[1], end)
            out[:, :k] += tail[:, :k]          # wrap the tail onto the start: seamless loop
            return out
        loud = np.where(np.max(np.abs(out), axis=0) > 10 ** (-70 / 20) * np.max(np.abs(out)))[0]
        last = min(out.shape[1], (loud[-1] if len(loud) else end) + nsamp(0.5))
        out = out[:, :last].copy()
        fade = min(last, nsamp(0.05))
        out[:, last - fade:] *= np.linspace(1, 0, fade)
        return out


def master(x, target_db):
    rms = math.sqrt(float(np.mean(x ** 2)))
    x = x * (10 ** (target_db / 20) / rms)
    ceiling = 0.89                             # about -1 dBFS
    return ceiling * np.tanh(x / ceiling)
