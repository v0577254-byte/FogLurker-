"""Synthesizes the Christmas update's sounds from scratch (numpy + ffmpeg/libvorbis): no recordings, no samples, nothing
taken from another game. The same seed gives the same files.

  sounds/music/chase.ogg               the enraged chase: about 48 s, loops cleanly (140 bpm, D minor, drums, bass, strings)
  sounds/event/divine_intervention.ogg the crucifix: a rumble that builds, a thunder crack as the clouds part, a held chord
  sounds/omen/church_bell.ogg          a cracked church bell tolling three times far away (low, beating, the last toll flat)
  sounds/omen/false_salvation.ogg      a choir-like chord swells as the sky opens, then sags a semitone and dies away

Run from the repository root: python3 tools/sounds/make_christmas_sounds.py [RESOURCES_DIR ...]
(default: the Forge resources; pass several folders to write the same files into each build).
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

RATE = 44100
rng = np.random.default_rng(2512)


def t_axis(seconds):
    return np.arange(int(seconds * RATE)) / RATE


def lowpass(x, cutoff):
    """One-pole low-pass, run twice (cheap and smooth enough for these)."""
    a = np.exp(-2 * np.pi * cutoff / RATE)
    for _ in range(2):
        y = np.empty_like(x)
        acc = 0.0
        for i, v in enumerate(x):
            acc = (1 - a) * v + a * acc
            y[i] = acc
        x = y
    return x


def fft_band(x, lo, hi):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / RATE)
    spec[(f < lo) | (f > hi)] = 0
    return np.fft.irfft(spec, len(x))


def env(n, attack, release):
    e = np.ones(n)
    a = min(n, int(attack * RATE))
    r = min(n - a, int(release * RATE))
    if a:
        e[:a] = np.linspace(0, 1, a)
    if r:
        e[n - r:] = np.linspace(1, 0, r) ** 2
    return e


def midi(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def saw(freq, t, detune=0.0):
    ph = (freq * (1 + detune)) * t
    return 2 * (ph - np.floor(ph + 0.5))


# ------------------------------------------------------------------ the chase

BPM = 140
BEAT = 60 / BPM
BARS = 28  # 28 bars of 4/4 at 140 bpm = 48 s


def kick(n):
    t = np.arange(n) / RATE
    f = 120 * np.exp(-t * 28) + 42
    ph = 2 * np.pi * np.cumsum(f) / RATE
    return np.sin(ph) * np.exp(-t * 9)


def snare(n):
    t = np.arange(n) / RATE
    noise = fft_band(rng.standard_normal(n), 900, 9000)
    noise /= np.max(np.abs(noise)) + 1e-9
    return (0.7 * noise + 0.4 * np.sin(2 * np.pi * 190 * t)) * np.exp(-t * 22)


def hat(n):
    t = np.arange(n) / RATE
    noise = fft_band(rng.standard_normal(n), 7000, 16000)
    noise /= np.max(np.abs(noise)) + 1e-9
    return noise * np.exp(-t * 70)


def taiko(n):
    t = np.arange(n) / RATE
    f = 70 * np.exp(-t * 6) + 48
    ph = 2 * np.pi * np.cumsum(f) / RATE
    body = np.sin(ph) + 0.3 * np.sin(2 * ph)
    return body * np.exp(-t * 4)


def chase():
    total = int(BARS * 4 * BEAT * RATE)
    out = np.zeros(total)
    step = BEAT / 4  # sixteenths

    def add(sig, at_s, gain):
        i = int(at_s * RATE)
        j = min(total, i + len(sig))
        out[i:j] += gain * sig[: j - i]

    # A pulsing bass on D with a half-step stab (D-D-Eb-D), every sixteenth: the run that never stops.
    bass_notes = [38, 38, 39, 38, 38, 38, 41, 38, 38, 38, 39, 38, 36, 38, 37, 38]
    sixteenth = int(step * RATE)
    for bar in range(BARS):
        shift = [0, 0, 3, -2][(bar // 2) % 4]  # Dm, Dm, Fm, C: four-bar climb
        for s in range(16):
            at = (bar * 16 + s) * step
            n = int(sixteenth * 0.9)
            tt = np.arange(n) / RATE
            note = midi(bass_notes[s] + shift)
            sig = lowpass(saw(note, tt) + 0.6 * saw(note, tt, 0.006), 700) * env(n, 0.004, 0.04)
            add(sig, at, 0.22 if s % 4 == 0 else 0.15)
        # drums: kick on 1 and 3 (and the "and" of 4), snare on 2 and 4, hats on the off sixteenths
        for b in range(4):
            add(kick(int(0.35 * RATE)), (bar * 4 + b) * BEAT if b % 2 == 0 else (bar * 4 + b + 0.75) * BEAT, 0.65)
            if b % 2 == 1:
                add(snare(int(0.25 * RATE)), (bar * 4 + b) * BEAT, 0.45)
            for h in (1, 3):
                add(hat(int(0.06 * RATE)), (bar * 4 + b) * BEAT + h * step, 0.12)
        if bar % 4 == 3:
            for k in range(4):  # a taiko roll into every fourth bar
                add(taiko(int(0.8 * RATE)), (bar * 4 + 3) * BEAT + k * step, 0.5)

    # Strings: a tremolo cluster that rises a semitone every 8 bars (stays tense, never resolves).
    t = t_axis(total / RATE)
    strings = np.zeros(total)
    for i, m in enumerate((62, 63, 69, 74)):
        rise = np.floor(t / (8 * 4 * BEAT)) * (1 if i % 2 else 0)
        f = midi(m + rise)
        ph = 2 * np.pi * np.cumsum(f * (1 + 0.004 * np.sin(2 * np.pi * 5.5 * t + i))) / RATE
        voice = np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.15 * np.sin(3 * ph)
        strings += voice
    tremolo = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * (BPM / 60 * 4) * t))
    strings = lowpass(strings * tremolo, 3500)
    out += 0.05 * strings

    # A metallic hit every 8 bars (inharmonic partials).
    for bar in range(0, BARS, 8):
        n = int(2.5 * RATE)
        tt = np.arange(n) / RATE
        hit = sum(np.sin(2 * np.pi * f0 * tt) * np.exp(-tt * d) for f0, d in ((211, 1.5), (377, 2.0), (589, 2.8), (811, 3.5)))
        add(hit, bar * 4 * BEAT, 0.12)

    # Seamless loop: a short crossfade of the tail into the head.
    fade = int(0.08 * RATE)
    head = out[:fade].copy()
    out[:fade] = head * np.linspace(0, 1, fade) + out[-fade:] * np.linspace(1, 0, fade)
    out = out[:-fade]
    return out / (np.max(np.abs(out)) + 1e-9) * 0.9


# ------------------------------------------------------------------ the intervention

def intervention():
    total = int(12.5 * RATE)
    t = t_axis(12.5)
    # A deep rumble that builds for 4 s and fades under the chord.
    noise = rng.standard_normal(total)
    rumble = lowpass(noise, 60) * 8
    rumble *= np.clip(t / 4, 0, 1) * np.clip((11 - t) / 3, 0, 1)
    # The clouds part: a thunder crack at 4 s.
    crack = np.zeros(total)
    i = int(4.0 * RATE)
    n = int(3.0 * RATE)
    tt = np.arange(n) / RATE
    burst = fft_band(rng.standard_normal(n), 60, 6000) * (np.exp(-tt * 3) + 0.6 * np.exp(-tt * 0.8) * (tt > 0.15))
    crack[i:i + n] = burst / (np.max(np.abs(burst)) + 1e-9)
    # A held, bright major chord (many slightly detuned voices: a choir-like swell), from 4.5 s.
    chord = np.zeros(total)
    for m in (50, 57, 62, 66, 69, 74, 78):
        for d in (-0.004, 0.0, 0.005):
            f = midi(m) * (1 + d)
            ph = 2 * np.pi * np.cumsum(f * (1 + 0.003 * np.sin(2 * np.pi * 4.8 * t + m))) / RATE
            chord += np.sin(ph) + 0.25 * np.sin(2 * ph)
    shape = np.clip((t - 4.5) / 2.5, 0, 1) * np.clip((12.5 - t) / 2.5, 0, 1)
    chord = lowpass(chord, 4000) * shape
    out = 0.9 * rumble / (np.max(np.abs(rumble)) + 1e-9) + 0.7 * crack + 0.5 * chord / (np.max(np.abs(chord)) + 1e-9)
    return out / (np.max(np.abs(out)) + 1e-9) * 0.9


def reverb(x, seconds=3.0, decay=0.9, wet=0.45):
    """A plain hall: the dry sound convolved with decaying noise (FFT convolution)."""
    n = int(seconds * RATE)
    tt = np.arange(n) / RATE
    ir = rng.standard_normal(n) * np.exp(-tt / decay)
    ir = lowpass(ir, 3000)
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    size = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)[:len(x)]
    return (1 - wet) * x + wet * y / (np.max(np.abs(y)) + 1e-9) * np.max(np.abs(x))


def toll(n, f0):
    """One strike of a cracked bell: inharmonic partials, each a beating pair, and a short buzzing rattle (the crack)."""
    tt = np.arange(n) / RATE
    out = np.zeros(n)
    # hum, prime, tierce (a minor third: the church-bell sound), quint, nominal, and two upper partials
    for ratio, amp, decay in ((0.5, 0.9, 4.5), (1.0, 0.7, 3.2), (1.19, 0.55, 2.6), (1.5, 0.35, 2.0),
                              (2.0, 0.45, 1.8), (2.61, 0.25, 1.1), (3.32, 0.15, 0.8)):
        for d in (-0.0035, 0.0035):  # a crack splits each partial in two: it beats
            out += amp * np.sin(2 * np.pi * f0 * ratio * (1 + d) * tt) * np.exp(-tt / decay)
    rattle = fft_band(rng.standard_normal(n), 300, 1600) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 23 * tt)))
    out += 0.35 * rattle * np.exp(-tt / 0.25)
    strike = fft_band(rng.standard_normal(n), 800, 5000) * np.exp(-tt / 0.03)
    return out + 0.3 * strike


def church_bell():
    seconds = 15.0
    total = int(seconds * RATE)
    out = np.zeros(total)
    f0 = 98.0  # low: a big old bell, well below a village bell's bright ring
    for start, pitch, amp in ((0.0, 1.0, 1.0), (4.6, 1.0, 0.95), (9.2, 0.965, 0.85)):  # the last one is flat: wrong
        i = int(start * RATE)
        n = total - i
        out[i:] += amp * toll(n, f0 * pitch)
    out = lowpass(out, 1700)  # far away: the highs are gone
    out = reverb(out, seconds=3.5, decay=1.1, wet=0.5)
    out *= np.clip((seconds - t_axis(seconds)) / 2.0, 0, 1)
    return out / (np.max(np.abs(out)) + 1e-9) * 0.9


def false_salvation():
    seconds = 9.5
    total = int(seconds * RATE)
    t = t_axis(seconds)
    # High voices swell as the clouds open... then the whole chord sags a semitone and thins out to nothing.
    bend = np.where(t < 4.5, 1.0, 2 ** (-np.clip((t - 4.5) / 3.0, 0, 1) / 12))
    chord = np.zeros(total)
    for k, m in enumerate((62, 69, 74, 78, 81, 86)):
        for d in (-0.005, 0.0, 0.006):
            f = midi(m) * (1 + d) * bend * (1 + 0.004 * np.sin(2 * np.pi * 5.1 * t + k))
            ph = 2 * np.pi * np.cumsum(f) / RATE
            fade = np.clip((7.5 - k * 0.35 - t) / 2.0, 0, 1)  # the voices drop out one by one
            chord += (np.sin(ph) + 0.2 * np.sin(2 * ph)) * fade
    chord = lowpass(chord, 5000) * np.clip(t / 2.5, 0, 1)
    wind = lowpass(rng.standard_normal(total), 400) * np.clip((t - 6.0) / 2.0, 0, 1) * np.clip((seconds - t) / 1.0, 0, 1)
    out = chord / (np.max(np.abs(chord)) + 1e-9) + 1.2 * wind / (np.max(np.abs(wind)) + 1e-9) * 0.25
    out = reverb(out, seconds=3.0, decay=1.0, wet=0.4)
    out *= np.clip((seconds - t) / 1.0, 0, 1)
    return out / (np.max(np.abs(out)) + 1e-9) * 0.85


def write_ogg(samples, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(samples, -1, 1) * 32767).astype(np.int16)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "x.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "3",
                        "-fflags", "+bitexact", "-map_metadata", "-1", path], check=True)


def main():
    roots = sys.argv[1:] or [os.path.join("src", "main", "resources")]
    music = chase()
    event = intervention()
    bell = church_bell()
    salvation = false_salvation()
    for root in roots:
        base = os.path.join(root, "assets", "foglurker", "sounds")
        write_ogg(music, os.path.join(base, "music", "chase.ogg"))
        write_ogg(event, os.path.join(base, "event", "divine_intervention.ogg"))
        write_ogg(bell, os.path.join(base, "omen", "church_bell.ogg"))
        write_ogg(salvation, os.path.join(base, "omen", "false_salvation.ogg"))
        print("wrote", base)


if __name__ == "__main__":
    main()
