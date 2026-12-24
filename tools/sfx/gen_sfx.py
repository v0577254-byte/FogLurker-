#!/usr/bin/env python3
"""Generate the Fog Lurker sound effects through a running Mirli app.

Reads the Mirli prompt sheet, renders every take with a fresh seed through
Mirli's local HTTP API, trims each take to its final length and writes mono
Ogg Vorbis files (Minecraft only positions mono sounds) to tools/sfx/out/.

Usage: python3 tools/sfx/gen_sfx.py PROMPTS.txt [--only lurker.scream,...] [--force]
Needs: Mirli open (http://127.0.0.1:17494) with the Stable Audio SFX model, ffmpeg.
Spoken lines (quoted prompts) are read by Mirli's Chatterbox Turbo voice model
(enable and download it in Mirli first), then turned into a two-layer whisper.
"""
import argparse
import json
import random
import re
import subprocess
import sys
import tempfile
import time
import urllib.request
from pathlib import Path

API = "http://127.0.0.1:17494"
MODEL = "audiocpp-stable-audio-3-sfx"
VOICE_MODEL = "audiocpp-chatterbox-turbo"
OUT = Path(__file__).resolve().parent / "out"
FADE_S = 0.02


def parse_takes(spec):
    """'2.3 s' -> [2.3]; '2 × 1 s' -> [1, 1]; '1.8 s / 1.9 s' -> [1.8, 1.9]."""
    m = re.fullmatch(r"(\d+)\s*×\s*([\d.]+)\s*s", spec)
    if m:
        return [float(m.group(2))] * int(m.group(1))
    return [float(x) for x in re.findall(r"([\d.]+)\s*s", spec)]


def parse_sheet(text):
    entries, section, lines = [], None, [l.strip() for l in text.splitlines()]
    for i, line in enumerate(lines):
        if i + 1 < len(lines) and set(lines[i + 1]) == {"─"}:
            section = line
        m = re.fullmatch(r"([a-z_]+\.[a-z_]+)\s*\|\s*(.+)", line)
        if not m:
            continue
        prompt = next(l for l in lines[i + 1:] if l)
        entries.append({"name": m.group(1), "takes": parse_takes(m.group(2)),
                        "prompt": prompt, "section": section,
                        "spoken": prompt[:1] in "\"“"})
    return entries


def api(method, path, body=None):
    req = urllib.request.Request(API + path, method=method,
                                 data=json.dumps(body).encode() if body else None,
                                 headers={"content-type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.read() if path.startswith("/files/") else json.loads(r.read())


def render(prompt, duration, seed, negative, name):
    job = api("POST", "/api/generate", {
        "model": MODEL, "prompt": prompt, "duration_s": duration, "seed": seed,
        "negative_prompt": negative, "tags": ["foglurker", name]})["job_id"]
    while True:
        j = api("GET", f"/api/jobs/{job}")
        if j["status"] == "done":
            return j["result"]["sounds"][0]
        if j["status"] in ("error", "cancelled"):
            raise RuntimeError(f"{name}: {j['status']}: {(j.get('error') or '')[-300:]}")
        time.sleep(1)


def speak(text, seed, name):
    job = api("POST", "/api/speak", {"model": VOICE_MODEL, "lines": [{"text": text}],
                                     "seed": seed, "tags": ["foglurker", name]})["job_id"]
    while True:
        j = api("GET", f"/api/jobs/{job}")
        if j["status"] == "done":
            return j["result"]["sounds"][0]
        if j["status"] in ("error", "cancelled"):
            raise RuntimeError(f"{name}: {j['status']}: {(j.get('error') or '')[-300:]}")
        time.sleep(1)


def whisper_ogg(wav_bytes, length, dest):
    """Two layers: an unvoiced whisper (ffmpeg's documented phase-randomising afftfilt)
    over a quiet copy of the voice pitched down 5 semitones. Sped up to fit `length`."""
    with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
        tmp.write(wav_bytes)
        tmp.flush()
        spoken = float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
                                       "-of", "csv=p=0", tmp.name],
                                      check=True, capture_output=True, text=True).stdout)
        tempo = min(1.6, max(1.0, spoken / length))
        down = 2 ** (-5 / 12)
        graph = (
            f"[0:a]aformat=sample_rates=24000:channel_layouts=mono,atempo={tempo},asplit[a][b];"
            "[a]afftfilt=real='hypot(re,im)*cos((random(0)*2-1)*2*3.14)'"
            ":imag='hypot(re,im)*sin((random(1)*2-1)*2*3.14)':win_size=256:overlap=0.75,"
            "highpass=f=350,volume=1.6[w];"
            f"[b]asetrate={24000 * down:.0f},aresample=24000,atempo={1 / down:.4f},"
            "lowpass=f=1800,volume=0.22[v];"
            f"[w][v]amix=inputs=2:normalize=0,loudnorm=I=-18,apad=whole_dur={length},"
            f"afade=t=out:st={max(0.0, length - 0.08)}:d=0.08"
        )
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", tmp.name, "-filter_complex", graph,
                        "-t", str(length), "-ar", "44100", "-ac", "1",
                        "-c:a", "libvorbis", "-q:a", "5", str(dest)], check=True)


def to_ogg(wav_bytes, length, dest):
    with tempfile.NamedTemporaryFile(suffix=".wav") as tmp:
        tmp.write(wav_bytes)
        tmp.flush()
        fade_at = max(0.0, length - FADE_S)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", tmp.name, "-t", str(length),
                        "-af", f"afade=t=out:st={fade_at}:d={FADE_S}", "-ac", "1",
                        "-c:a", "libvorbis", "-q:a", "5", str(dest)], check=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("sheet")
    ap.add_argument("--only", default="")
    ap.add_argument("--force", action="store_true", help="re-render takes that already exist")
    a = ap.parse_args()
    only = set(filter(None, a.only.split(",")))
    entries = parse_sheet(Path(a.sheet).read_text(encoding="utf-8"))
    todo = [e for e in entries if not only or e["name"] in only]
    assert sum(len(e["takes"]) for e in entries if not e["spoken"]) == 64, "sheet promises 64 SFX takes"
    assert sum(len(e["takes"]) for e in entries if e["spoken"]) == 6, "sheet promises 6 spoken takes"

    OUT.mkdir(exist_ok=True)
    manifest_path = OUT / "manifest.json"
    manifest = json.loads(manifest_path.read_text()) if manifest_path.exists() else {}
    for e in todo:
        # Music-like output is wrong for creatures and foley; the winter events want the choir.
        negative = None if e["section"] == "Winter events" else "music, melody, speech"
        for n, length in enumerate(e["takes"], 1):
            dest = OUT / f"{e['name'].replace('.', '/')}_{n}.ogg"
            if dest.exists() and not a.force:
                continue
            dest.parent.mkdir(parents=True, exist_ok=True)
            seed = random.randrange(2 ** 31)
            if e["spoken"]:
                sound_id = speak(e["prompt"].strip("\"“”"), seed, e["name"])
                whisper_ogg(api("GET", f"/files/{sound_id}.wav"), length, dest)
            else:
                sound_id = render(e["prompt"], max(1.0, length), seed, negative, e["name"])
                to_ogg(api("GET", f"/files/{sound_id}.wav"), length, dest)
            manifest[str(dest.relative_to(OUT))] = {"seed": seed, "length_s": length,
                                                    "mirli_sound_id": sound_id, "prompt": e["prompt"]}
            manifest_path.write_text(json.dumps(manifest, indent=2))
            print(f"ok {dest.relative_to(OUT)} seed={seed}", flush=True)


if __name__ == "__main__":
    sys.exit(main())
