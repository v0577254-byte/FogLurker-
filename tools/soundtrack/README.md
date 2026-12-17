# Soundtrack motifs (stored, not in the mod)

Six original music cues, synthesized in code from one recurring theme, and the scripts that make them. They are kept
here for later. They are **not** in the mod's assets, `sounds.json` or the jars, and nothing in the game plays them.

- `renders/`: the owner's render (17 Dec 2026, seed 1): six stereo Ogg Vorbis files at 44.1 kHz.
- `START_HERE.md`: what each cue is and how to render or change them (written for Claude Code).
- `make_soundtrack.py`, `score.py`, `synth.py`: the synthesizer and the score. Needs Python 3.9+, numpy and ffmpeg.

`python3 tools/soundtrack/make_soundtrack.py` writes fresh renders to `tools/soundtrack/out/`, which git ignores;
copy them into `renders/` to keep them.

| File | Length | Plays |
| --- | --- | --- |
| `motif_human_past.ogg` | 53.3 s | loops |
| `motif_experiments.ogg` | 64.0 s | loops |
| `motif_breach.ogg` | 48.0 s | loops |
| `motif_enraged.ogg` | 54.9 s | loops |
| `motif_ascended.ogg` | 76.8 s | loops |
| `motif_secret_ending.ogg` | 97.3 s | once |

Checked on arrival: peaks between -3.2 and -8.0 dB, no clipping, and no jump where each loop restarts.
