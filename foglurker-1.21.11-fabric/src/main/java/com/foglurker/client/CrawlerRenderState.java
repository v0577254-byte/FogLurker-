package com.foglurker.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** What the crawler model needs each frame, on top of the usual walk, head and age values. */
public class CrawlerRenderState extends LivingEntityRenderState {
    /** The bite, 0 to 1 while it swings. */
    public float attackTime;
    /** Hunting: the jaw gapes. */
    public boolean aggressive;
    /** Gives each creature its own twitch timing. */
    public int seed;
    /** Doing the Macarena (and how far into it). */
    public boolean dancing;
    public float danceTime;
    /** Lying flat in cover. */
    public boolean lying;
    /** Shaking while it changes shape. */
    public boolean transforming;
    /** Turned onto a wall (90) or under a ceiling (180) while it climbs. */
    public float cling;
    /** 0 on all fours, 1 risen up to its full height (the big one). */
    public float stand;
    /** Hanging upside down under a branch (the big one). */
    public boolean hanging;
    /** Which body: the old crawler, the bruised stray, or the big one. */
    public byte form;
    /** The big one's kick, 0 to 1 while its leg swings, -1 otherwise. */
    public float kick = -1F;
    /** 0 on all fours, 1 risen up at its normal size (the upright sighting). */
    public float upright;
    /** Kicked: how far it has turned over, tumbling through the air (degrees). */
    public float tumble;
    /** The big one's GeckoLib body is drawn (else the built-in model), and what its animation reads. */
    public boolean geo;
    public final BigLurkerRig.In rigIn = new BigLurkerRig.In();
    public Object rigState;
    /** The small crawler's flinch, scream, leap, swim, fall and death (see CrawlerModel.Moves). */
    public final CrawlerModel.Moves moves = new CrawlerModel.Moves();
    /** How much the big one is stretched as it rises. */
    public float stretch = 1F;
}
