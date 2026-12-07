"""Makes the Fog Lurker's spoken whispers (the voices it whispers in your ear) as mono OGG files.

usage: python tools/make_whispers.py <assets/foglurker dir>

Needs espeak-ng (its "whisper" voices) and ffmpeg (with libvorbis). Each line is spoken twice, by espeak-ng's two
whisper voices, slowed and pitched down a little; the second voice is laid under the first a moment later, so it is
never quite one voice, with a short echo. Each line gets two takes (the voices the other way round) for variety.
"""
import os
import subprocess
import sys
import tempfile

LINES = {
    "can_you_see_me": "can you see me",
    "dont_be_scared": "don't be scared",
    "interesting_house": "interesting house",
}


def speak(text, voice, speed, pitch, path):
    subprocess.run(["espeak-ng", "-v", voice, "-s", str(speed), "-p", str(pitch), "-a", "170", "-w", path, text],
                   check=True)


def make(text, out, first, second):
    with tempfile.TemporaryDirectory() as tmp:
        a = os.path.join(tmp, "a.wav")
        b = os.path.join(tmp, "b.wav")
        speak(text, first, 105, 22, a)
        speak(text, second, 98, 18, b)
        graph = (
            "[0:a]aresample=44100,asetrate=44100*0.9,aresample=44100,volume=1.0[x];"
            "[1:a]aresample=44100,asetrate=44100*0.86,aresample=44100,adelay=70,volume=0.55[y];"
            "[x][y]amix=inputs=2:duration=longest:normalize=0,"
            "highpass=f=180,lowpass=f=7000,aecho=0.7:0.5:45|90:0.25|0.12,"
            "dynaudnorm=f=150:g=7,afade=t=in:d=0.05,areverse,afade=t=in:d=0.25,areverse,"
            "apad=pad_dur=0.2,aformat=channel_layouts=mono"
        )
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", a, "-i", b, "-filter_complex", graph,
                        "-ac", "1", "-ar", "44100", "-c:a", "libvorbis", "-q:a", "4", out], check=True)


def main():
    out_dir = os.path.join(sys.argv[1], "sounds", "whisper")
    os.makedirs(out_dir, exist_ok=True)
    for name, text in LINES.items():
        make(text, os.path.join(out_dir, name + "_1.ogg"), "en-us+whisper", "en-us+whisperf")
        make(text, os.path.join(out_dir, name + "_2.ogg"), "en-us+whisperf", "en-us+whisper")
        print("wrote", name)


if __name__ == "__main__":
    main()
