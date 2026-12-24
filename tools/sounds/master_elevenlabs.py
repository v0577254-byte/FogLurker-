"""Masters the five ElevenLabs Sound Effects recordings for the mod (lurker.scream, lurker.reveal, lurker.whisper,
scare.face_shriek, scare.distant_scream): python3 -I tools/sounds/master_elevenlabs.py SRC_DIR OUT_DIR

SRC_DIR holds the original MP3s from tools/sounds/elevenlabs_manifest.json, named after their event with the dot as an
underscore (lurker_scream.mp3, ...); the files land in OUT_DIR/elevenlabs/..., ready for
src/main/resources/assets/foglurker/sounds/. Needs ffmpeg with libvorbis.

Per file, all in float, encoded to Vorbis once: stereo to mono (average of the channels), leading silence trimmed to
10 ms (a scare starts when it is played), trailing silence trimmed to 150 ms, a 5 ms fade in and a 60 ms fade out (no
clicks, no abrupt cut), gain to the loudness of the sound it replaces, a 4x oversampled limiter at -1.5 dBFS for the
loudest peaks only, then mono 44.1 kHz Vorbis. The result is decoded and measured again: the true peak must be at or
under -1.0 dBTP and the loudness within 1 LU of the target, or the gain is lowered and it is made again.
"""
import json
import os
import re
import subprocess
import sys

SRC, OUT = sys.argv[1], sys.argv[2]
# source file -> (output path under sounds/, target integrated loudness in LUFS: that of the sound it replaces)
JOBS = {
    "lurker_scream.mp3": ("elevenlabs/lurker/scream", -14.5),
    "lurker_reveal.mp3": ("elevenlabs/lurker/reveal", -13.5),
    "lurker_whisper.mp3": ("elevenlabs/lurker/whisper", -17.0),
    "scare_face_shriek.mp3": ("elevenlabs/scare/face_shriek", -10.0),
    "scare_distant_scream.mp3": ("elevenlabs/scare/distant_scream", -13.0),
}
MAX_LIMITING_DB = 4.0  # more than this and the limiter audibly squashes it: the target is lowered instead


def run(args):
    return subprocess.run(args, check=True, capture_output=True, text=True)


def measure(path, extra=""):
    """Integrated loudness, true peak and sample peak (dB) of a file, after an optional filter chain."""
    chain = (extra + "," if extra else "") + "ebur128=peak=true+sample"
    err = subprocess.run(["ffmpeg", "-nostats", "-i", path, "-af", chain, "-f", "null", "-"],
                         capture_output=True, text=True).stderr
    summary = err[err.rindex("Summary:"):]
    i = float(re.search(r"I:\s+(-?[\d.]+|-inf) LUFS", summary).group(1))
    tp = float(re.search(r"True peak:\s+Peak:\s+(-?[\d.]+|-inf)", summary).group(1))
    sp = float(re.search(r"Sample peak:\s+Peak:\s+(-?[\d.]+|-inf)", summary).group(1))
    return i, tp, sp


PRE = ("pan=mono|c0=0.5*c0+0.5*c1,"
       "silenceremove=start_periods=1:start_threshold=-60dB:start_silence=0.01,"
       "areverse,silenceremove=start_periods=1:start_threshold=-60dB:start_silence=0.15,areverse,"
       "afade=t=in:d=0.005")

report = {}
for src, (rel, target) in JOBS.items():
    # stage 1: mono, trimmed, faded in, still float (measured from here on)
    path = os.path.join(OUT, os.path.basename(rel) + "_" + src.split("_")[0] + ".trim.wav")
    run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", os.path.join(SRC, src), "-af", PRE,
         "-c:a", "pcm_f32le", path])
    dur = float(run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path]).stdout)
    base_i, base_tp, _ = measure(path)
    goal = target
    while True:
        gain = goal - base_i
        over = base_tp + gain - (-1.5)  # how far its loudest peak would go over the limiter
        if over <= MAX_LIMITING_DB:
            break
        goal -= 0.5
    dest = os.path.join(OUT, rel + ".ogg")
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    for attempt in range(6):
        chain = ("volume=%.2fdB,aresample=176400,alimiter=limit=%.4f:attack=1:release=60:level=disabled,"
                 "aresample=44100,afade=t=out:st=%.3f:d=0.06") % (gain, 10 ** (-1.5 / 20), max(0.0, dur - 0.06))
        run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", path, "-af", chain, "-ac", "1", "-ar", "44100",
             "-c:a", "libvorbis", "-q:a", "6", "-map_metadata", "-1", dest])
        i, tp, sp = measure(dest)
        if tp <= -1.0 and abs(i - goal) <= 1.0:
            break
        gain -= max(0.3, tp + 1.0) if tp > -1.0 else 0.0
        gain += 0.0 if tp > -1.0 else (goal - i) * 0.8
    info = json.loads(run(["ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", dest]).stdout)
    st = info["streams"][0]
    report[rel] = {"codec": st["codec_name"], "channels": st["channels"], "rate": st["sample_rate"],
                   "seconds": round(float(info["format"]["duration"]), 3), "lufs": i, "true_peak": tp,
                   "sample_peak": sp, "target": target, "used": goal, "gain_db": round(gain, 2),
                   "limited_db": round(max(0.0, base_tp + gain + 1.5), 2)}
    print(rel, report[rel])
json.dump(report, open(os.path.join(OUT, "master_report.json"), "w"), indent=1)
