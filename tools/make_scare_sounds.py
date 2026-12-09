"""Made the mod's first scare sounds, synthesized from scratch: no recordings and no vanilla sounds go into them. The
mod now ships a fuller set (assets/foglurker/sounds/scare/), so this writes to a folder of its own by default and never
over them. Run from the repository root: python3 tools/make_scare_sounds.py [OUT_DIR]
Needs numpy and ffmpeg (with libvorbis). The same seed gives the same files.

Made here: a heartbeat, a hum that rises and cuts off, a breathy whisper drifting past in the fog, sniffing at your
neck, and something heavy slamming into a wall. The screams, roars, shrieks, the giggle and breaking glass are better
made another way (see docs/SOUND_PROMPTS.md).
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

RATE = 44100
rng = np.random.default_rng(44)


def t_axis(seconds):
    return np.arange(int(seconds * RATE)) / RATE


PAD = int(0.25 * RATE)  # zeros round a sound before filtering it by FFT, so nothing wraps from its end to its start


def fft_filter(x, gain_of):
    padded = np.concatenate([np.zeros(PAD), x, np.zeros(PAD)])
    spec = np.fft.rfft(padded)
    f = np.fft.rfftfreq(len(padded), 1 / RATE)
    return np.fft.irfft(spec * gain_of(f), len(padded))[PAD:PAD + len(x)]


def band(x, lo, hi, soft=0.15):
    """Band-pass with soft edges (lo/hi in Hz)."""
    return fft_filter(x, lambda f: 1 / (1 + np.exp(-(f - lo) / max(lo * soft, 1))) / (1 + np.exp((f - hi) / max(hi * soft, 1))))


def formants(x, peaks):
    """Shapes noise like a voiceless vowel: a sum of resonances (centre Hz, width Hz, gain)."""
    return fft_filter(x, lambda f: sum(a * np.exp(-0.5 * ((f - c) / w) ** 2) for c, w, a in peaks))


def env(n, attack, release, curve=2.0):
    """Attack/release envelope over n samples (seconds)."""
    e = np.ones(n)
    a = max(1, int(attack * RATE))
    r = max(1, int(release * RATE))
    e[:a] = np.linspace(0, 1, a) ** curve
    e[-r:] *= np.linspace(1, 0, r) ** curve
    return e


def room(x, decay=0.35, delays=(0.031, 0.047, 0.061, 0.083)):
    """A small, dark room: a few feedback echoes."""
    out = np.concatenate([x, np.zeros(int(0.6 * RATE))])
    for d in delays:
        k = int(d * RATE)
        tail = np.zeros_like(out)
        g = decay
        pos = k
        while g > 0.01 and pos < len(out):
            tail[pos:] += g * out[:len(out) - pos]
            pos += k
            g *= decay
        out = out + 0.25 * tail
    return out


def norm(x, peak_db=-3.0):
    x = x - np.mean(x)
    m = np.max(np.abs(x)) or 1.0
    return x / m * 10 ** (peak_db / 20)


def thump(seconds, f0, f1, decay):
    t = t_axis(seconds)
    freq = f1 + (f0 - f1) * np.exp(-t * 18)
    phase = 2 * np.pi * np.cumsum(freq) / RATE
    body = np.sin(phase) * np.exp(-t * decay)
    click = band(rng.standard_normal(len(t)), 40, 300) * np.exp(-t * 60) * 0.25
    return body + click


def heartbeat(variant):
    """Lub-dub, low and close, like hearing your own pulse in your ears."""
    n = int(0.95 * RATE)
    out = np.zeros(n)
    lub = thump(0.35, 75 + 4 * variant, 42, 14)
    dub = thump(0.30, 68 + 3 * variant, 40, 17) * 0.7
    s = int((0.27 + 0.02 * variant) * RATE)
    out[:len(lub)] += lub
    out[s:s + len(dub)] += dub[:n - s]
    return norm(band(out, 25, 220), -2.0)


def hum(variant):
    """A low hum rising in your ears, beating against itself, then cut off dead (a scream follows in the game)."""
    t = t_axis(1.75)
    f = 52 * (1 + 1.25 * (t / t[-1]) ** 2) * (1 + 0.03 * variant)
    phase = 2 * np.pi * np.cumsum(f) / RATE
    x = np.zeros_like(t)
    for k, a in [(1, 1.0), (2, 0.55), (3, 0.35), (4.02, 0.22), (5.97, 0.12)]:
        x += a * np.sin(k * phase + 0.7 * np.sin(2 * np.pi * (0.8 + 0.4 * k) * t))
    x += 0.6 * np.sin(phase * 1.012)  # a second voice a little off: the beating
    air = band(rng.standard_normal(len(t)), 900, 3500) * 0.08 * (t / t[-1]) ** 3
    x = x * (0.15 + 0.85 * (t / t[-1]) ** 2.2) + air
    x *= env(len(t), 0.25, 0.012, 1.5)  # rises slowly, ends abruptly
    return norm(x, -3.0)


def whisper(variant):
    """Unvoiced, breathy syllables drifting past: no words, just the shape of someone whispering."""
    vowels = [[(700, 110, 1.0), (1220, 140, 0.7), (2600, 260, 0.35)],  # a
              [(300, 80, 1.0), (2300, 220, 0.6), (3000, 300, 0.3)],  # i
              [(450, 90, 1.0), (850, 120, 0.7), (2500, 260, 0.25)],  # o
              [(550, 100, 1.0), (1750, 170, 0.6), (2500, 260, 0.3)]]  # e
    total = int(1.9 * RATE)
    out = np.zeros(total)
    pos = int(0.05 * RATE)
    for i in range(5 + variant):
        length = rng.uniform(0.13, 0.26)
        n = int(length * RATE)
        if pos + n >= total:
            break
        noise = rng.standard_normal(n)
        syl = formants(noise, vowels[rng.integers(len(vowels))])
        if rng.random() < 0.45:  # a hissed consonant before it
            m = int(0.07 * RATE)
            hiss = band(rng.standard_normal(m), 4200, 9000) * 0.55 * env(m, 0.02, 0.04)
            out[pos:pos + m] += hiss
            pos += int(m * 0.7)
            if pos + n >= total:
                break
        out[pos:pos + n] += syl * env(n, 0.035, 0.09, 1.6) * rng.uniform(0.6, 1.0)
        pos += n + int(rng.uniform(0.02, 0.09) * RATE)
    breath = band(rng.standard_normal(total), 300, 2500) * 0.05
    x = (out + breath) * env(total, 0.2, 0.45)
    return norm(room(x, 0.3), -4.0)


def sniff(variant):
    """Two quick sniffs right behind your head."""
    total = int(0.55 * RATE)
    out = np.zeros(total)
    for i, start in enumerate([0.0, 0.19 + 0.02 * variant]):
        n = int(rng.uniform(0.11, 0.15) * RATE)
        s = int(start * RATE)
        x = formants(rng.standard_normal(n), [(1400, 400, 1.0), (2900, 600, 0.6), (5200, 900, 0.3)])
        e = env(n, 0.012, 0.07, 1.3) * (1 - 0.25 * i)
        out[s:s + n] += x * e
    return norm(out, -5.0)


def slam(variant):
    """Something heavy thrown against a wooden wall: a deep thud, the planks ringing, a rattle."""
    t = t_axis(0.8)
    thud = np.sin(2 * np.pi * np.cumsum(58 + 60 * np.exp(-t * 25)) / RATE) * np.exp(-t * 9)
    wood = sum(a * np.sin(2 * np.pi * f * t) * np.exp(-t * d)
               for f, a, d in [(182 + 7 * variant, 0.5, 22), (317, 0.35, 30), (529, 0.2, 40), (811, 0.12, 55)])
    hit = band(rng.standard_normal(len(t)), 80, 2500) * np.exp(-t * 45) * 0.8
    rattle = band(rng.standard_normal(len(t)), 1500, 5000) * np.exp(-((t - 0.09) / 0.05) ** 2) * 0.15
    return norm(room((thud + wood + hit + rattle) * env(len(t), 0.0005, 0.15), 0.25), -1.5)


MAKERS = {"heartbeat": heartbeat, "hum": hum, "fog_whisper": whisper, "sniff": sniff, "wall_slam": slam}


def write_ogg(path, x):
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "s.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", wav, "-c:a", "libvorbis", "-q:a", "4",
                        "-map_metadata", "-1", "-fflags", "+bitexact", path], check=True)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "build/scare_sounds"
    os.makedirs(out, exist_ok=True)
    for name, make in MAKERS.items():
        for v in (1, 2):
            p = os.path.join(out, f"{name}_{v}.ogg")
            write_ogg(p, make(v))
            print(p)


if __name__ == "__main__":
    main()
