# Fog Lurker: Divine Hand animations (Christmas update)

## What this is

A Crucifix stops the Fog Lurker's killing blow. Then the ground rumbles, the clouds part, and two huge hands come down.
One reaches down, closes round the creature and carries it up into the sky (**banished**). Sometimes it tears itself
free instead and falls back, enraged (**escaped**). The other hand waits up by the clouds and watches.

The hands are now a jointed rig of 28 blocks each. That is 4 fingers of 3 joints, a thumb of 3 joints, knuckles, nails,
the ball of the thumb, a sleeve of light and a gold cuff.

The game moves them with simple built-in gestures for now. `current_procedural.json` holds those gestures as clips.

**Please make the 13 clips below more detailed and alive.** For example:
- fingers that don't move as one block
- weight and follow-through
- overshoot and settle
- small asymmetries
- the grip visibly straining
- the hand recoiling as it is torn open

## The rig (`divine_hand_rig.json`, `divine_hand_rig.py`)

**Hand space:**
- The wrist is at the origin and the fingers point down (-y).
- The palm faces +z, and the thumb is on the +x side. This is a right hand.
- The left hand is the same rig mirrored by the game, so animate it as if it were a right hand.
- One unit = one block before the game's scale of 2.6. The whole hand is about 8 units (21 blocks) tall in the sky.

**How bones turn:**
- Each bone turns about its own joint by **(x, y, z) degrees, applied x, then y, then z**, inside its parent's turn.
- **A finger curls towards the palm with a NEGATIVE x.** About -100 on each joint makes a closed fist.
- z on a finger's first joint spreads it sideways.

**Bones you can animate:**
- `pinky_1`…`_3`, `ring_1`…`_3`, `middle_1`…`_3`, `index_1`…`_3`
- `thumb_1`…`_3`
- `palm_pad`

The knuckles and nails ride on their finger, and the sleeve and cuff ride on the wrist.

**The wrist:** a track of `[tick, pitch, yaw, roll]`. That is a turn of the whole hand: pitch tips the fingers forward
or back, yaw turns it, roll tilts it sideways. The game moves the hand up and down itself, so don't animate position.

## The clips

All times are in ticks (20 a second). Keep each length **exactly** as shown: the scene's timing depends on it.

| Clip | Length | Loop | When it plays and what it should show |
|---|---|---|---|
| `right_descend` | 40 | no | Scene ticks 80–120. It comes down through the parted clouds: loose, fingers trailing and rippling like something very large moving slowly. |
| `right_reach` | 38 | no | Ticks 120–158. It opens wide and reaches down. Fingers spread and flex, with a slight claw. |
| `right_anticipate` | 12 | no | Ticks 158–170. The breath before the grab: the fingers draw in a little and the wrist cocks back. |
| `right_grab` | 12 | no | Ticks 170–182. It closes round the creature: little finger first, index last, thumb over the top. Overshoot, then settle. |
| `right_hold` | 40 | yes | From 182 while it holds it. A firm fist, squeezing now and then, with a slow sway. |
| `right_struggle` | 30 | no | Ticks 195–225, escaped only. The creature fights: the grip is forced open bit by bit and snaps shut again. The fingers tremble, and the wrist shakes harder towards the end. |
| `right_torn_open` | 20 | no | Ticks 225–245, escaped only. Torn open: the fingers fly back past straight and spread, the wrist recoils, then the hand slowly closes, hurt, as it withdraws. |
| `right_carry_off` | 80 | no | Ticks 185–265, banished only. It carries it up into the clouds, turning slowly, and squeezes once more. In the last ~10 ticks it opens, empty. |
| `left_descend` | 40 | no | Ticks 80–120. It comes down to the clouds and stays there, calm. |
| `left_wait` | 60 | yes | From 120. Open, breathing slowly, turned towards the scene. |
| `left_tense` | 10 | no | Ticks 170–180. It tenses as the other hand closes: the fingers curl a little. |
| `left_flinch` | 12 | no | Ticks 225–237, escaped only. It flinches as the creature breaks free. |
| `left_bless` | 30 | no | Ticks 235–265, banished only. It opens wide, palm down, over the carry-off: calm, final. |

A loop's last key must equal its first.

## Limits (`clips.py`; `check.py` enforces them)

- **Finger joints, x (curl):**
  - first joint: -30 to 115
  - middle joint: -25 to 120
  - tip: -25 to 100
- **Finger joints, other axes:**
  - first joint: y -10 to 10, z -28 to 28 (spread)
  - other joints: y and z within ±5
- **Thumb:**
  - `thumb_1`: x -70 to 30, y ±35, z -35 to 70
  - `thumb_2` and `thumb_3`: x -100 to 25, y and z ±10
- **`palm_pad`:** ±15 on each axis.
- **Wrist:** pitch ±45, yaw ±60, roll ±35.
- **Speed:** at most 18 degrees a tick on any bone. The snappy clips may go faster: `right_grab` 40, `right_torn_open` 45,
  `left_flinch` 30.
- **No stiff or rest-pose (T-pose-like) frames:** a hand is never perfectly flat with all fingers straight and
  together. Hold a slight natural curl unless the clip calls for straining open.
- **Readable from 40 blocks away.** Favour big, clear silhouettes over tiny twitches. Add small secondary motion on top.

## The format you send back

Send one file, `divine_hand_animations.json`:

```json
{
  "format": "foglurker_divine_hand_animations/1",
  "clips": {
    "right_grab": {
      "length": 12,
      "loop": false,
      "wrist": [[0, -2, 0, 0], [12, -6, 0, 3]],
      "bones": {
        "pinky_1": [[0, -25, 0, 0], [5, -95, 0, 2], [8, -102, 0, 0], [12, -98, 0, 0]],
        "...": []
      }
    }
  }
}
```

**Keys:**
- Each key is `[tick, x, y, z]`, linear between keys.
- The ticks go up, start at 0 and end at the clip's length.
- A bone left out of a clip stays at its rest (0, 0, 0).
- Keys every 1–3 ticks are plenty.

## Tools in this kit

```
python3 divine_hand_rig.py                                   # writes divine_hand_rig.json
python3 preview.py rig rig.png                               # the rig: open, relaxed, fist; right and left
python3 preview.py clip divine_hand_animations.json right_grab grab.png   # 8 frames of one clip, front and side
python3 check.py divine_hand_animations.json                 # RESULT: OK when it can go in the game
python3 reference.py current_procedural.json                 # the game's current gestures, as clips
```

`current_procedural.json` already passes `check.py`. Start from it, or from scratch.

**Done means:**
- `check.py` says **RESULT: OK** for all 13 clips.
- A preview strip of each clip is included (in `previews/`).

## Please send back

- `divine_hand_animations.json`
- `previews/*.png`, one strip per clip
- a short `NOTES.md` covering what each clip does and anything you changed about the rig. **Don't change the rig's
  bones**: if you think the hand needs another bone, say so in NOTES.md instead.
