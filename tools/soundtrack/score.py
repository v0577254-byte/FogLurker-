"""The six soundtrack cues, all built on one recurring theme: his motif.

His motif (D minor, 8 beats):   D F E . | A Bb A .
Its answer (comes home):        D F E D | C .  D .
Transformed in each cue:
  human_past     music box lullaby, worn and warbling like an old memory (minor)
  experiments    only fragments, cold glass, every third note detuned, tritone shifts
  breach         low brass at half speed over an alarm siren and a driving bass
  enraged        fast and screeching, the A bent down to G# (tritone)
  ascended       vast choir, each note held twice as long, turned major (F#, B)
  secret_ending  starts as the lullaby, the answer turns major (F#, C#) and resolves
"""
from synth import (Mix, bass, beep, bell, brass, breath, choir, drone, glass, glide, heartbeat, hz, kick,
                   loop_noise, metal, musicbox, noise_hit, pad, riser, screech, siren, snare, strings, tick, tom)

TONIC = 62  # D4

# (semitones from the tonic, beats)
MOTIF = [(0, 1), (3, 1), (2, 2), (-5, 1), (-4, 1), (-5, 2)]
ANSWER = [(0, 1), (3, 1), (2, 1), (0, 1), (-2, 2), (0, 2)]
MAJOR_MOTIF = [(0, 1), (4, 1), (2, 2), (-5, 1), (-3, 1), (-5, 2)]
MAJOR_ANSWER = [(0, 1), (4, 1), (2, 1), (0, 1), (-1, 2), (0, 2)]
TRITONE_MOTIF = [(0, 1), (3, 1), (2, 2), (-6, 1), (-5, 1), (-6, 2)]


def play(m, phrase, start, voice, base=TONIC, stretch=1.0):
    """Lay a phrase from `start` seconds; voice(f, when, seconds, index) places each note."""
    t = start
    for i, (step, beats) in enumerate(phrase):
        d = m.beats(beats * stretch)
        voice(hz(base + step), t, d, i)
        t += d
    return t


def jitter(rng, ms=10):
    return rng.uniform(-ms, ms) / 1000.0


# ---------------------------------------------------------------- 1. his human past

def cue_human_past(rng):
    m = Mix(bpm=72, bars=16, rng=rng)
    chords = {"Dm": (50, 53, 57), "Bb": (46, 50, 53), "C": (48, 52, 55)}
    for i, name in enumerate(["Dm", "Bb", "Dm", "C"] * 4):
        for note in chords[name]:
            m.put(pad(hz(note), m.beats(4), 1.0, rng, cutoff=900, attack=1.2, release=2.0),
                  m.at(i + 1), gain=0.10, pan=rng.uniform(-0.4, 0.4), rev=0.35)
    m.put_loop(loop_noise(m.length, 1500, 7000, 1.0, rng), gain=0.012)        # tape hiss

    for cycle in range(4):
        bar = 1 + 4 * cycle
        octave = 86 if cycle == 2 else 74

        def box(f, when, dur, i, warble=0.004 if cycle != 3 else 0.007):
            m.put(musicbox(f, 0.8 + 0.2 * rng.random(), rng, warble=warble), when + jitter(rng),
                  gain=0.32, pan=0.15, rev=0.4)
        play(m, MOTIF, m.at(bar), box, base=octave)
        play(m, ANSWER, m.at(bar + 2), box, base=octave)

        if cycle == 1:
            m.put(bell(hz(74), 1.0, rng, length=5.0), m.at(bar), gain=0.10, pan=-0.3, rev=0.5)
            for j, root in enumerate((38, 46, 38, 48)):
                m.put(strings(hz(root), m.beats(4), 1.0, rng), m.at(bar + j), gain=0.14, pan=-0.1, rev=0.3)
        if cycle == 2:
            def hum(f, when, dur, i):
                m.put(choir(f, dur, 1.0, rng, vowel="oo", attack=0.15, release=0.6, voices=2), when,
                      gain=0.07, pan=-0.2, rev=0.5)
            play(m, MOTIF, m.at(bar), hum, base=62)
            play(m, ANSWER, m.at(bar + 2), hum, base=62)
    return m, dict(reverb_seconds=4.5, damp=5000), -21.0


# ---------------------------------------------------------------- 2. the experiments

def cue_experiments(rng):
    m = Mix(bpm=90, bars=24, rng=rng)
    m.put_loop(drone(hz(38), m.length, 1.0, rng), gain=0.16, rev=0.1)
    m.put_loop(drone(hz(45), m.length, 1.0, rng), gain=0.05, rev=0.1)
    m.put_loop(loop_noise(m.length, 200, 1200, 1.0, rng, swell=0.5), gain=0.03)  # air vents

    for beat in range(24 * 4):                                                   # the clock
        m.put(tick(1.0, rng, low=beat % 4 == 0), m.beats(beat), gain=0.10 if beat % 4 else 0.13,
              pan=0.25 if beat % 2 else -0.25, rev=0.12)
    for bar in range(1, 25, 2):                                                  # the monitor
        m.put(beep(988, 1.0), m.at(bar, 0), gain=0.05, pan=0.5, rev=0.25)

    cold = {1: (50, 57, 64), 9: (51, 58, 65), 13: (50, 57, 64), 21: (51, 58, 65)}
    spans = {1: 8, 9: 4, 13: 8, 21: 4}
    for bar, notes in cold.items():
        for note in notes:
            m.put(pad(hz(note), m.beats(4 * spans[bar]), 1.0, rng, cutoff=2500, attack=3.0, release=3.0,
                      spread=(-12, 0, 11)), m.at(bar), gain=0.05, pan=rng.uniform(-0.6, 0.6), rev=0.4)

    def shard(f, when, dur, i):
        if i == 2:
            f *= 2 ** (-35 / 1200)                                                # the wrong note
        m.put(glass(f, 0.9, rng), when, gain=0.16, pan=rng.uniform(-0.5, 0.5), rev=0.45)
    for k, bar in enumerate((3, 7, 11, 15)):
        play(m, MOTIF[:3], m.at(bar), shard, base=74 + (6 if k % 2 else 0))

    def whole(f, when, dur, i):
        if i == len(MOTIF) - 1:                                                   # cut off by the machine
            m.put(beep(988, 1.0), when, gain=0.08, pan=0.5, rev=0.25)
            m.put(beep(988, 1.0), when + 0.18, gain=0.08, pan=0.5, rev=0.25)
        else:
            m.put(glass(f, 0.9, rng), when, gain=0.16, pan=0.0, rev=0.45)
    play(m, MOTIF, m.at(19), whole, base=74)
    return m, dict(reverb_seconds=3.5, damp=7000), -22.0


# ---------------------------------------------------------------- 3. the containment breach

def cue_breach(rng):
    m = Mix(bpm=120, bars=24, rng=rng)
    m.put_loop(siren(m.length, 520, 780, 4.0, 1.0, rng), gain=0.06, pan=-0.3, rev=0.6)
    m.put_loop(drone(hz(74), m.length, 1.0, rng), gain=0.015, pan=0.3, rev=0.3)
    m.put_loop(drone(hz(75), m.length, 1.0, rng), gain=0.012, pan=-0.3, rev=0.3)

    pattern = [0, 0, 0, 0, 1, 0, 0, -2]
    for bar in range(1, 25):
        m.put(kick(1.0, rng), m.at(bar, 0), gain=0.45, rev=0.08)
        m.put(kick(1.0, rng), m.at(bar, 2), gain=0.40, rev=0.08)
        m.put(metal(140 + 40 * rng.random(), 1.0, rng), m.at(bar, 0), gain=0.14,
              pan=rng.uniform(-0.7, 0.7), rev=0.45)
        if rng.random() < 0.35:
            m.put(metal(220 + 80 * rng.random(), 1.0, rng, length=1.0), m.at(bar, 2.5 + rng.choice([0, 1])),
                  gain=0.08, pan=rng.uniform(-0.8, 0.8), rev=0.5)
        for s, step in enumerate(pattern):
            m.put(bass(hz(38 + step), m.beats(0.45), 1.0, rng, cutoff=450, drive=2.5), m.at(bar, s * 0.5),
                  gain=0.22, rev=0.05)
        if bar % 4 == 0:
            for j, f in enumerate((110, 95, 80, 70)):
                m.put(tom(f, 1.0, rng), m.at(bar, 2 + 0.5 * j), gain=0.30, pan=0.4 - 0.25 * j, rev=0.2)

    def horn(f, when, dur, i, fifth=False):
        m.put(brass(f, dur * 0.95, 1.0, rng), when, gain=0.24, pan=-0.1, rev=0.3)
        if fifth:
            m.put(brass(f * 1.5, dur * 0.95, 1.0, rng), when, gain=0.15, pan=0.2, rev=0.3)
    play(m, MOTIF, m.at(5), horn, base=50, stretch=2)
    play(m, ANSWER, m.at(9), horn, base=50, stretch=2)
    play(m, MOTIF, m.at(17), lambda *a: horn(*a, fifth=True), base=50, stretch=2)
    play(m, ANSWER, m.at(21), lambda *a: horn(*a, fifth=True), base=50, stretch=2)
    m.put(riser(m.beats(8), 1.0, rng), m.at(23), gain=0.10, rev=0.3)              # leads back to bar 1
    return m, dict(reverb_seconds=3.0, damp=6000), -17.0


# ---------------------------------------------------------------- 4. ENRAGED

def cue_enraged(rng):
    m = Mix(bpm=140, bars=32, rng=rng)
    m.put_loop(drone(hz(26), m.length, 1.0, rng), gain=0.10)
    m.put(kick(1.0, rng, f0=30, f1=90, tau_p=0.08, tau=0.6, length=2.0), 0.0, gain=0.45, rev=0.2)

    ostinato = [0, 0, 12, 0, 6, 0, 12, 7]                                         # D D D' D G# D D' A
    for bar in range(1, 33):
        for b in (0, 1.5, 2, 3) + ((3.5,) if bar % 4 == 0 else ()):
            m.put(kick(1.0, rng), m.at(bar, b), gain=0.42, rev=0.06)
        for b in (1, 3):
            m.put(snare(1.0, rng), m.at(bar, b), gain=0.22, pan=0.1, rev=0.25)
        for s in range(16):
            m.put(bass(hz(38 + ostinato[s % 8]), m.beats(0.22), 1.0, rng, cutoff=900, drive=3.5),
                  m.at(bar, s * 0.25), gain=0.18, rev=0.04)
        if bar % 4 == 1:
            for b in (0, 2.5):
                for note in (50, 51, 56, 57):                                     # D Eb G# A cluster
                    m.put(brass(hz(note), m.beats(0.35), 1.0, rng, release=0.2), m.at(bar, b),
                          gain=0.07, pan=rng.uniform(-0.5, 0.5), rev=0.35)
        if bar % 4 == 0:
            for j in range(4):
                m.put(tom(120 - 15 * j, 1.0, rng), m.at(bar, 3 + 0.25 * j), gain=0.22, pan=0.5 - 0.3 * j, rev=0.15)
        if bar % 8 == 7:
            m.put(breath(m.beats(6), 1.0, rng), m.at(bar, 2), gain=0.06, pan=-0.4, rev=0.3)

    def scream(f, when, dur, i, low=False):
        m.put(screech(f, dur * 0.9, 1.0, rng), when, gain=0.11, pan=0.15, rev=0.35)
        if low:
            m.put(screech(f / 2, dur * 0.9, 1.0, rng), when, gain=0.08, pan=-0.15, rev=0.35)
    for start, low in ((9, False), (25, True)):
        for k in range(4):
            play(m, TRITONE_MOTIF, m.at(start + 2 * k), lambda *a: scream(*a, low=low), base=74 + (k % 2))
    return m, dict(reverb_seconds=2.5, damp=7000), -15.0


# ---------------------------------------------------------------- 5. ASCENDED FORM

def cue_ascended(rng):
    m = Mix(bpm=50, bars=16, rng=rng)
    m.put_loop(drone(hz(38), m.length, 1.0, rng), gain=0.14, rev=0.2)
    m.put_loop(drone(hz(26), m.length, 1.0, rng), gain=0.12)

    chords = [(54, 57, 62, 66), (56, 59, 64, 68), (54, 59, 62, 66), (56, 59, 64, 68)]  # D, E/D, Bm/D, E/D: Lydian
    for k in range(8):
        for note in chords[k % 4]:
            m.put(choir(hz(note), m.beats(8), 1.0, rng, vowel="ah", attack=2.5, release=3.0),
                  m.at(1 + 2 * k), gain=0.08, pan=rng.uniform(-0.7, 0.7), rev=0.5)
    for bar in (1, 5, 9, 13):
        m.put(heartbeat(1.0, rng), m.at(bar), gain=0.30, rev=0.3)
        m.put(metal(60, 1.0, rng, length=4.0), m.at(bar), gain=0.05, rev=0.6)

    def ascend(f, when, dur, i, low=False):
        m.put(choir(f, dur, 1.0, rng, vowel="oo", attack=0.6, release=1.5, voices=2), when,
              gain=0.12, pan=0.0, rev=0.55)
        m.put(bell(f, 1.0, rng, length=6.0), when, gain=0.08, pan=0.25, rev=0.6)
        if low:
            m.put(choir(f / 2, dur, 1.0, rng, vowel="oo", attack=0.6, release=1.5, voices=2), when,
                  gain=0.09, pan=-0.2, rev=0.55)
    play(m, MAJOR_MOTIF, m.at(5), ascend, base=74, stretch=2)
    play(m, MAJOR_MOTIF, m.at(13), lambda *a: ascend(*a, low=True), base=74, stretch=2)

    lydian = [2, 4, 6, 8, 9, 11, 13]                                              # D E F# G# A B C#
    for bar in range(1, 17):
        for _ in range(1 + int(rng.random() < 0.5)):
            m.put(bell(hz(86 + int(rng.choice(lydian))), 1.0, rng, length=3.0), m.at(bar, rng.uniform(0, 4)),
                  gain=0.035, pan=rng.uniform(-0.9, 0.9), rev=0.75)
    return m, dict(reverb_seconds=7.0, damp=7000), -18.0


# ---------------------------------------------------------------- 6. the secret ending (plays once)

def cue_secret_ending(rng):
    m = Mix(bpm=66, bars=24, rng=rng, loop=False)
    m.put(beep(988, 1.0), m.at(1), gain=0.05, pan=0.5, rev=0.4)                  # the last monitor beep
    m.put(glide(988, 494, 3.0, 1.0), m.at(1, 0.2), gain=0.03, pan=0.5, rev=0.6)   # ...dissolving

    def box(f, when, dur, i, warble=0.004):
        m.put(musicbox(f, 0.8 + 0.2 * rng.random(), rng, warble=warble), when + jitter(rng),
              gain=0.32, pan=0.15, rev=0.4)
    play(m, MOTIF, m.at(2), box, base=74)                                        # the lullaby he remembers
    play(m, ANSWER, m.at(4), box, base=74)

    turn = [(6, (50, 53, 57)), (7, (46, 50, 53)), (8, (50, 53, 57)), (9, (50, 54, 57))]
    for bar, notes in turn:
        for note in notes:
            m.put(pad(hz(note), m.beats(4), 1.0, rng, cutoff=1000, attack=1.0, release=2.0), m.at(bar),
                  gain=0.09, pan=rng.uniform(-0.4, 0.4), rev=0.4)
    play(m, MOTIF, m.at(6), lambda *a: box(*a, warble=0.002), base=74)
    play(m, MAJOR_ANSWER, m.at(8), lambda *a: box(*a, warble=0.0), base=74)       # F# and C#: it turns

    warm = [(10, (50, 54, 57), 38), (11, (55, 59, 62), 43), (12, (50, 54, 57), 38), (13, (52, 57, 61), 45),
            (14, (50, 54, 57), 38), (15, (55, 59, 62), 43), (16, (50, 54, 57), 38), (17, (52, 57, 61), 45)]
    for bar, notes, root in warm:
        for note in notes:
            m.put(pad(hz(note), m.beats(4), 1.0, rng, cutoff=1300, attack=0.8, release=2.0), m.at(bar),
                  gain=0.08, pan=rng.uniform(-0.5, 0.5), rev=0.4)
            m.put(choir(hz(note + 12), m.beats(4), 1.0, rng, vowel="oo", attack=1.0, release=2.0, voices=2),
                  m.at(bar), gain=0.04, pan=rng.uniform(-0.6, 0.6), rev=0.5)
        m.put(strings(hz(root), m.beats(4), 1.0, rng), m.at(bar), gain=0.12, rev=0.3)

    def voice(f, when, dur, i):
        m.put(choir(f, dur, 1.0, rng, vowel="oo", attack=0.2, release=0.8, voices=2), when,
              gain=0.10, pan=-0.1, rev=0.45)
        m.put(musicbox(f * 2, 0.7, rng), when, gain=0.18, pan=0.2, rev=0.45)
    play(m, MAJOR_MOTIF, m.at(10), voice, base=74)
    play(m, MAJOR_ANSWER, m.at(12), voice, base=74)

    def cello(f, when, dur, i):
        m.put(strings(f, dur, 1.0, rng, release=0.8), when, gain=0.14, pan=-0.15, rev=0.35)
    play(m, MAJOR_MOTIF, m.at(14), cello, base=50)
    play(m, MAJOR_ANSWER, m.at(16), cello, base=50)

    play(m, MAJOR_MOTIF, m.at(18), lambda f, w, d, i: box(f, w, d, i, warble=0.0), base=74, stretch=1.5)

    for note in (50, 54, 57, 62):                                                 # home: D major
        m.put(pad(hz(note), m.beats(16), 1.0, rng, cutoff=1200, attack=2.0, release=6.0), m.at(21),
              gain=0.09, pan=rng.uniform(-0.4, 0.4), rev=0.45)
        m.put(choir(hz(note + 12), m.beats(14), 1.0, rng, vowel="oo", attack=3.0, release=6.0, voices=2),
              m.at(21), gain=0.04, pan=rng.uniform(-0.6, 0.6), rev=0.5)
    m.put(bell(hz(74), 1.0, rng, length=7.0), m.at(21), gain=0.10, pan=-0.2, rev=0.6)
    m.put(musicbox(hz(86), 0.8, rng, ring=3.0), m.at(21, 0.05), gain=0.22, pan=0.25, rev=0.6)
    return m, dict(reverb_seconds=5.0, damp=6000), -20.0


CUES = {
    "human_past": cue_human_past,
    "experiments": cue_experiments,
    "breach": cue_breach,
    "enraged": cue_enraged,
    "ascended": cue_ascended,
    "secret_ending": cue_secret_ending,
}
