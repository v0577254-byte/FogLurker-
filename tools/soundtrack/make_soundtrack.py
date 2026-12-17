#!/usr/bin/env python3
"""Render the Fog Lurker soundtrack motifs to Ogg Vorbis.

Usage:
  python3 make_soundtrack.py                         all six cues to ./out
  python3 make_soundtrack.py --only enraged,breach   just those
  python3 make_soundtrack.py --seed 7                another take (the default seed is 1)
  python3 make_soundtrack.py --wav                   keep the .wav files too
Needs: Python 3.9+, numpy, ffmpeg with libvorbis.
"""
import argparse
import math
import shutil
import subprocess
import sys
import time
import wave
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from score import CUES  # noqa: E402
from synth import SR, master  # noqa: E402

FILES = {
    "human_past": "motif_human_past",
    "experiments": "motif_experiments",
    "breach": "motif_breach",
    "enraged": "motif_enraged",
    "ascended": "motif_ascended",
    "secret_ending": "motif_secret_ending",
}


def write_wav(path, x):
    data = (np.clip(x, -1, 1) * 32767).astype("<i2").T.tobytes()
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data)


def db(v):
    return 20 * math.log10(max(v, 1e-12))


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", default="", help="comma-separated cue names: " + ", ".join(CUES))
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--out", default=str(Path(__file__).resolve().parent / "out"))
    ap.add_argument("--wav", action="store_true", help="keep the .wav files")
    args = ap.parse_args()

    if not shutil.which("ffmpeg"):
        sys.exit("ffmpeg was not found: install it (with libvorbis) and run again.")
    names = [n.strip() for n in args.only.split(",") if n.strip()] or list(CUES)
    unknown = [n for n in names if n not in CUES]
    if unknown:
        sys.exit(f"Unknown cue(s): {', '.join(unknown)}. Known: {', '.join(CUES)}")
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    print(f"{'cue':<15}{'file':<26}{'length':>8}{'peak':>9}{'rms':>9}{'loop seam':>11}{'time':>7}")
    for name in names:
        started = time.time()
        rng = np.random.default_rng(args.seed * 1000003 + zlib.crc32(name.encode()))
        mix, render_args, target_db = CUES[name](rng)
        x = master(mix.render(**render_args), target_db)
        wav = out / (FILES[name] + ".wav")
        ogg = out / (FILES[name] + ".ogg")
        write_wav(wav, x)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "5",
                        str(ogg)], check=True)
        if not args.wav:
            wav.unlink()
        seam = f"{db(float(np.max(np.abs(x[:, -1] - x[:, 0])))):.0f} dB" if mix.loop else "one-shot"
        print(f"{name:<15}{ogg.name:<26}{x.shape[1] / SR:>7.1f}s{db(float(np.max(np.abs(x)))):>7.1f}dB"
              f"{db(math.sqrt(float(np.mean(x ** 2)))):>7.1f}dB{seam:>11}{time.time() - started:>6.0f}s")
    print(f"\nWritten to {out}")


if __name__ == "__main__":
    main()
