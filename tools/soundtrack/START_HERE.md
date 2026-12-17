# Fog Lurker soundtrack motifs: synthesis kit

**For the owner:** unzip this folder, open Claude Code in it and paste:

> Read START_HERE.md and follow it.

---

## For Claude Code

Render six original music cues for the Fog Lurker mod by **synthesizing them in code** with the scripts in this
folder, then report the results to the owner. Everything is made from oscillators and noise: no samples, no downloads,
no online music or AI-audio services.

### What is here

| File | What it is |
| --- | --- |
| `make_soundtrack.py` | The command to run: renders the cues to `out/*.ogg` and prints a check table |
| `score.py` | The music itself: the shared motif and the six cues, as code (edit this to change the music) |
| `synth.py` | The small synthesizer: voices (music box, bell, glass, pad, strings, choir, brass, bass, drums, siren...), reverb, mixing, seamless looping |

### Steps

1. **Check the tools:** Python 3.9 or newer, `numpy`, and `ffmpeg` built with libvorbis
   (`ffmpeg -hide_banner -encoders | grep vorbis`). If numpy or ffmpeg is missing, tell the owner what to install
   and how for their system, and install it only with their OK.
2. **Render:** from this folder run

   ```
   python3 make_soundtrack.py
   ```

   It takes about 3 minutes and writes six stereo Ogg Vorbis files to `out/`. `--only enraged,breach` renders just those
   cues, `--seed 7` gives another take of the random details (the default seed is 1), and `--wav` keeps the WAV files too.
3. **Check the table it prints:**
   - the lengths match the cue table below;
   - every peak is below -1 dB;
   - the loop seam of each looping cue is a small number (about -30 dB or lower): the end runs straight into the
     start with no click.
4. **Report** to the owner the files, their lengths, and how to play them (`ffplay -nodisp -autoexit out/<file>.ogg`,
   or open them in any player). Ask which ones they want changed.
5. **Changes** are made in `score.py`, then re-rendered with `--only <cue>`. When editing:
   - The six cues share one theme, **his motif**, and its answer (top of `score.py`). Every cue must keep using it, so
     it stays recognisable as it returns. If the owner changes the motif, it changes everywhere.
   - Keep everything synthesized in this code. Don't add samples or downloaded audio, and don't imitate the music of
     any existing game, film or song.
   - The looping cues must stay seamless: beds (drones, noise, sirens) are built exactly one loop long, and anything
     that rings past the end is wrapped onto the start by `Mix.render`.

### The six cues

All six are built on one theme. **His motif** (D minor, 8 beats): D F E · | A B♭ A ·. **Its answer**: D F E D | C · D ·.

| Cue | File | Tempo | Length | Plays | How the motif appears |
| --- | --- | --- | --- | --- | --- |
| His human past | `motif_human_past.ogg` | 72 | 53 s | loops | A music-box lullaby with a soft pad, worn and slightly warbling like an old memory; a hummed voice doubles it once |
| The experiments | `motif_experiments.ogg` | 90 | 64 s | loops | Only fragments, on cold glass over a ticking clock and a monitor beep; the third note is wrong, and the fragment jumps a tritone. Once it plays whole, and the machine cuts off its last note |
| Containment breach | `motif_breach.ogg` | 120 | 48 s | loops | Low brass at half speed over a distant two-tone siren, a driving bass, metal hits and toms |
| ENRAGED | `motif_enraged.ogg` | 140 | 55 s | loops | Fast and screeching, with the A bent down to G♯ (a tritone), over a pounding 16th-note bass and dissonant clusters |
| Ascended Form | `motif_ascended.ogg` | 50 | 77 s | loops | Vast choir chords in a bright, unsettling major mode; the motif held twice as long, turned major (F♯, B), with bells |
| Secret ending | `motif_secret_ending.ogg` | 66 | 97 s | once | Starts as the human-past lullaby after one last monitor beep; the answer turns major (F♯, C♯), grows with choir and strings, and comes home to D major |

### Not part of this task

Don't put the files into the mod, and don't change the mod's code, `sounds.json`, version or builds, unless the owner
explicitly says so in this session. If they do, this is how:

- Copy each `.ogg` to `assets/foglurker/sounds/music/` in every active build.
- Register each one in that build's `sounds.json` as a streamed sound, for example:

  ```json
  "music.motif_human_past": {
    "subtitle": "subtitles.foglurker.music.motif_human_past",
    "sounds": [{ "name": "foglurker:music/motif_human_past", "stream": true }]
  }
  ```

  Add the subtitle key to the language files too.
- The files are stereo, which suits music played to the player. A sound meant to come from a place in the world must
  be mono, because Minecraft only positions mono sounds: `ffmpeg -i in.ogg -ac 1 -c:a libvorbis -q:a 5 out.ogg`.
- Then follow the project's own `CLAUDE.md`: game tests on every build, and its versioning rules.
