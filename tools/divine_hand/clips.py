"""The 13 clips the crucifix scene needs from the divine hands, when each plays, and the limits they must keep to.
Shared by check.py (which checks a returned file) and reference.py (which writes what the game does now as clips).

Times are in ticks (20 a second). Rotations are degrees. See ANIMATION_PROMPT.md for what each one should look like.
"""

FORMAT = "foglurker_divine_hand_animations/1"

# name: (length in ticks, loops, when it plays in the scene)
CLIPS = {
    "right_descend": (40, False, "ticks 80-120: comes down through the parted clouds"),
    "right_reach": (38, False, "ticks 120-158: opens wide and reaches down for it"),
    "right_anticipate": (12, False, "ticks 158-170: the breath before the grab"),
    "right_grab": (12, False, "ticks 170-182: closes round it, little finger first, thumb last"),
    "right_hold": (40, True, "from 182 while it holds it (banished, and escaping until the struggle)"),
    "right_struggle": (30, False, "ticks 195-225, escaping only: it fights the grip open"),
    "right_torn_open": (20, False, "ticks 225-245, escaping only: torn open, recoils, withdraws"),
    "right_carry_off": (80, False, "ticks 185-265, banished only: carries it up into the clouds, opens empty at the end"),
    "left_descend": (40, False, "ticks 80-120: comes down and stays up by the clouds"),
    "left_wait": (60, True, "from 120: waits open, breathing, turned towards the scene"),
    "left_tense": (10, False, "ticks 170-180: tenses as the other closes"),
    "left_flinch": (12, False, "ticks 225-237, escaping only: flinches as it breaks free"),
    "left_bless": (30, False, "ticks 235-265, banished only: opens wide, palm down, over the carry-off"),
}

# Per bone (by the end of its name), the turn it may take: (min, max) for x, y and z.
LIMITS = {
    "_1": ((-30, 115), (-10, 10), (-28, 28)),   # first finger joints: curl, a little twist, spread
    "_2": ((-25, 120), (-5, 5), (-5, 5)),
    "_3": ((-25, 100), (-5, 5), (-5, 5)),
    "thumb_1": ((-70, 30), (-35, 35), (-35, 70)),
    "thumb_2": ((-100, 25), (-10, 10), (-10, 10)),
    "thumb_3": ((-100, 25), (-10, 10), (-10, 10)),
    "palm_pad": ((-15, 15), (-15, 15), (-15, 15)),
}
WRIST_LIMITS = ((-45, 45), (-60, 60), (-35, 35))  # pitch, yaw, roll

# The most a bone may turn in one tick (degrees), except in the snappy clips.
MAX_PER_TICK = 18
SNAPPY = {"right_grab": 40, "right_torn_open": 45, "left_flinch": 30}


def limits_for(bone):
    if bone in LIMITS:
        return LIMITS[bone]
    for suffix in ("_1", "_2", "_3"):
        if bone.endswith(suffix) and not bone.startswith("thumb"):
            return LIMITS[suffix]
    return None
