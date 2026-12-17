package com.foglurker.brain;

import com.foglurker.chat.MimicChat;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.learning.RecentChat;
import com.foglurker.voice.AudioFx;
import com.foglurker.voice.VoiceClone;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What one creature types in chat as the player it copies: lines written (by {@link MimicChat}, Gemini or not) in the
 * background, "typed" for a human moment, then sent under that player's name; replies to what its victim says; and
 * the lines it already said, as context for the next. Lines written for a moment that has passed (the mask came off,
 * it changed victim) are never sent. Part of {@link LurkerBrain}, which decides when it speaks.
 */
final class LurkerChat {
    private final LurkerBrain brain;

    /** Its last few lines (context for the next one). */
    private final List<String> said = new ArrayList<>();
    private boolean inFlight;
    @Nullable
    private String pending;
    private int pendingAt;
    /** Something its victim said, to answer once nothing else is being written. */
    @Nullable
    private String heardPending;
    /** A planned line that came while another was still being written; said as soon as that one is out. */
    @Nullable
    private MimicChat.Intent queuedIntent;
    /** Bumped when the mask comes off or it switches victim: chat written before that is never sent. */
    private int gen;
    /** A tell (see MimicTells): the next line comes this much later than a person would answer. */
    private int extraDelay;

    LurkerChat(LurkerBrain brain) {
        this.brain = brain;
    }

    /** Every tick it has a victim: sends a line that is "typed", then the next planned line or a reply. */
    void tick(ServerPlayer t) {
        deliver(t);
        if (queuedIntent != null && heardPending == null && !inFlight && pending == null) {
            MimicChat.Intent next = queuedIntent;
            queuedIntent = null;
            say(t, next, null);
        }
        if (heardPending != null && !inFlight && pending == null) {
            String heard = heardPending;
            heardPending = null;
            say(t, MimicChat.Intent.REPLY, heard);
        }
    }

    /** Its victim said something: answered when nothing else is being written. */
    void hear(String text) {
        heardPending = text;
    }

    /**
     * A new phase: a line planned for the last one does not belong in it. With the mask off, nothing written or
     * "typed" before is ever sent.
     */
    void newPhase(boolean maskOff) {
        queuedIntent = null;
        if (maskOff) {
            extraDelay = 0; // (a late reply planned for the copy is not kept for later)
            pending = null; // a line it was still "typing" is never sent
            heardPending = null; // ...nor a reply to something said before
            gen++; // ...and one still being written is thrown away when it arrives
        }
    }

    /** A line written for one victim is never said to another (it quotes them and uses their name). */
    void forgetForVictimChange() {
        extraDelay = 0;
        pending = null;
        queuedIntent = null;
        heardPending = null;
        gen++;
    }

    void say(ServerPlayer t, MimicChat.Intent intent, @Nullable String heard) {
        Encounter enc = brain.encounter();
        if (!FogLurkerConfig.COMMON.impersonateInChat.get() || enc.copiedName() == null || copiedOptedOut()) {
            return;
        }
        if (inFlight || pending != null) {
            if (heard == null) {
                queuedIntent = intent; // not lost: said after the current line
            }
            return;
        }
        inFlight = true;
        int startedGen = gen;
        MimicChat.Context ctx = new MimicChat.Context(enc.copiedName(), t.getGameProfile().getName(), brain.copiedProfile(),
                brain.woodsDir(), brain.woodsHasTrees(), brain.mob().level().isNight(), List.copyOf(said));
        MinecraftServer server = brain.server();
        // Their words go to Gemini only if the server keeps chat at all (learnChat) and they did not opt out.
        boolean shareHeard = heard == null
                || (FogLurkerConfig.COMMON.learnChat.get() && !brain.savedData().profile(t.getUUID()).chatLearningOff);
        MimicChat.compose(ctx, intent, heard, shareHeard, brain.random()).whenComplete((text, err) -> server.execute(() -> {
            inFlight = false;
            if (err != null || text == null || text.isBlank() || brain.isEnded() || startedGen != gen) {
                extraDelay = 0; // (a late reply was for this line: not for some later one)
                return; // failed, or written for a moment that has passed (it revealed itself or changed victim)
            }
            pending = text;
            pendingAt = brain.age() + typingTime(text) + extraDelay;
            extraDelay = 0;
        }));
    }

    /**
     * How long the line takes to "type": the copied player's own usual time to answer, when it has learned it from
     * their chat (only while they let it learn from their chat), else a human typing time for the length of the line.
     */
    private int typingTime(String text) {
        PlayerBehaviorProfile p = brain.copiedProfile();
        int typing = 10 + Math.min(80, text.length() * 2);
        if (p != null && !p.chatLearningOff && FogLurkerConfig.COMMON.learnChat.get() && FogLurkerConfig.COMMON.adaptive.get()
                && p.replyDelayTicks > 0) {
            // Their pace, roughly: never instant, never so slow it looks broken (a tell is for that).
            return Math.max(12, Math.min(160, Math.round((p.replyDelayTicks + typing) / 2F)));
        }
        return typing;
    }

    /** A tell: its next line comes far too late, as if it had to think about what a person would say. */
    void delayNext(int ticks) {
        extraDelay = Math.max(0, ticks);
        if (pending != null) {
            pendingAt += extraDelay;
            extraDelay = 0;
        }
    }

    /**
     * A tell: something the copied player once really typed, said again now, where it does not fit. Only their own
     * lines learned with their consent (learnChat on, chat learning not turned off), and only where fake chat is
     * allowed. @return true if a line was queued
     */
    boolean sayOld(ServerPlayer t) {
        Encounter enc = brain.encounter();
        PlayerBehaviorProfile p = brain.copiedProfile();
        if (!FogLurkerConfig.COMMON.impersonateInChat.get() || !FogLurkerConfig.COMMON.learnChat.get() || enc.copiedName() == null
                || copiedOptedOut() || p == null || p.chatLearningOff || inFlight || pending != null || p.chatSamples.isEmpty()) {
            return false;
        }
        List<String> lines = new ArrayList<>(p.chatSamples);
        lines.removeAll(said);
        lines.removeIf(l -> l.isBlank() || l.startsWith("/"));
        if (lines.isEmpty()) {
            return false;
        }
        pending = lines.get(brain.random().nextInt(lines.size()));
        pendingAt = brain.age() + 15 + brain.random().nextInt(30);
        return true;
    }

    /** The player it copies keeps their name out of fake chat (/fglurk chatlearning off). */
    private boolean copiedOptedOut() {
        UUID id = brain.encounter().copiedId();
        PlayerBehaviorProfile prof = id == null ? null : brain.savedData().profileOrNull(id);
        return prof != null && prof.chatLearningOff;
    }

    private void deliver(ServerPlayer t) {
        if (pending == null || brain.age() < pendingAt) {
            return;
        }
        String text = pending;
        pending = null;
        if (!FogLurkerConfig.COMMON.impersonateInChat.get() || copiedOptedOut()) {
            return; // turned off while the line was being written
        }
        said.add(text);
        if (said.size() > 8) {
            said.remove(0);
        }
        Encounter enc = brain.encounter();
        ServerPlayer copied = brain.copiedPlayer();
        Component name = copied != null ? copied.getDisplayName() : Component.literal(enc.copiedName());
        Component line = Component.translatable("chat.type.text", name, Component.literal(text));
        if (FogLurkerConfig.COMMON.chatVisibility.get() == FogLurkerConfig.ChatVisibility.EVERYONE) {
            brain.server().getPlayerList().broadcastSystemMessage(line, false);
        } else {
            t.sendSystemMessage(line);
        }
        // With a copy of their voice, it often says it out loud too, as if they had said it in voice chat.
        UUID voice = enc.copiedId();
        if (voice != null && VoiceClone.has(voice) && brain.random().nextFloat() < 0.6F
                && brain.mob().distanceToSqr(t) < Math.pow(FogLurkerConfig.COMMON.voiceDistance.get(), 2)
                && VoiceClone.say(brain.mob(), voice, text, AudioFx.Style.NATURAL)) {
            brain.voiceUsed();
        }
        // Remembered as context for the next line, unless the copied player keeps their chat out of it.
        PlayerBehaviorProfile copiedProf = enc.copiedId() == null ? null : brain.savedData().profileOrNull(enc.copiedId());
        if (FogLurkerConfig.COMMON.learnChat.get() && (copiedProf == null || !copiedProf.chatLearningOff)) {
            RecentChat.add(enc.copiedName(), text);
        }
    }
}
