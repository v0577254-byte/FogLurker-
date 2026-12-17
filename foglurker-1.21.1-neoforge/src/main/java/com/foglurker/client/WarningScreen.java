package com.foglurker.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The warning: the mod has loud sounds, jumpscares and flashing parts. Shown when a player goes to create a new world
 * (once for each time the Create New World screen is opened), and the first time they join a multiplayer server
 * with the mod (see {@link ServerWarnings}).
 *
 * <p>"I understand, continue" (after a moment to read it) goes on; "Leave" (or Esc) cancels world creation, or
 * disconnects from the server. "Accessibility settings..." opens {@link AccessibilityScreen} and comes back here.
 * While it is open nothing frightening starts: the mod's sounds are silent and no scare, omen or vision begins
 * (see {@link Accessibility#calm}).</p>
 */
public final class WarningScreen extends Screen {
    /** Ticks before "continue" can be pressed (so it is read, not clicked through). */
    static final int READ_TICKS = 30;

    private static final Set<CreateWorldScreen> WARNED = Collections.newSetFromMap(new WeakHashMap<>());
    private static CreateWorldScreen pending;

    private final Runnable onContinue;
    private final Runnable onLeave;
    private Button continueButton;
    private int age;
    private final List<FormattedCharSequence> lines = new ArrayList<>();

    public WarningScreen(CreateWorldScreen next) {
        this(() -> Minecraft.getInstance().setScreen(next), next::popScreen);
    }

    /** @param onContinue run by "I understand, continue"; @param onLeave run by "Leave" and Esc */
    public WarningScreen(Runnable onContinue, Runnable onLeave) {
        super(Component.translatable("foglurker.warning.title"));
        this.onContinue = onContinue;
        this.onLeave = onLeave;
    }

    /** True while a warning (or the settings opened from it) is on screen. */
    public static boolean isOpen() {
        Screen s = Minecraft.getInstance().screen;
        return s instanceof WarningScreen || s instanceof AccessibilityScreen a && a.fromWarning();
    }

    /** A screen was set up: a Create New World screen not yet warned about gets the warning (on the next tick). */
    public static void onScreenInit(Screen screen) {
        if (screen instanceof CreateWorldScreen create && WARNED.add(create)) {
            pending = create;
        }
    }

    /** Each client tick: puts the warning in front of the Create New World screen that just opened. */
    public static void tick(Minecraft mc) {
        CreateWorldScreen create = pending;
        if (create != null) {
            pending = null;
            if (mc.screen == create) {
                mc.setScreen(new WarningScreen(create));
            }
        }
        ServerWarnings.tick(mc);
    }

    /** For the dev showcase: whether "continue" can be pressed yet. */
    public boolean canContinue() {
        return continueButton != null && continueButton.active;
    }

    public void pressContinue() {
        if (canContinue()) {
            continueButton.onPress();
        }
    }

    @Override
    protected void init() {
        lines.clear();
        int width = Math.min(360, this.width - 40);
        for (String key : new String[]{"foglurker.warning.contains", "foglurker.warning.sounds", "foglurker.warning.jumpscares",
                "foglurker.warning.flashing", "", "foglurker.warning.leave", "", "foglurker.warning.settings"}) {
            if (key.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(this.font.split(Component.translatable(key), width));
            }
        }
        int y = Math.min(this.height - 56, this.height / 2 + 4 + lines.size() * 6);
        continueButton = addRenderableWidget(Button.builder(Component.translatable("foglurker.warning.continue"),
                b -> onContinue.run()).bounds(this.width / 2 - 155, y, 150, 20).build());
        continueButton.active = age >= READ_TICKS;
        addRenderableWidget(Button.builder(Component.translatable("foglurker.warning.back"), b -> onClose())
                .bounds(this.width / 2 + 5, y, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("foglurker.warning.accessibility"),
                b -> this.minecraft.setScreen(new AccessibilityScreen(this, true))).bounds(this.width / 2 - 155, y + 24, 310, 20).build());
    }

    @Override
    public void tick() {
        age++;
        if (continueButton != null) {
            continueButton.active = age >= READ_TICKS;
        }
    }

    /** Leave: back where they came from (Cancel on Create New World), or off the server. */
    @Override
    public void onClose() {
        onLeave.run();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // (the background and the buttons)
        drawText(g);
    }

    private void drawText(GuiGraphics g) {
        int top = Math.max(12, this.height / 2 - 24 - lines.size() * 6);
        g.pose().pushPose();
        g.pose().translate(this.width / 2F, top, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawCenteredString(this.font, this.title.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD), 0, 0, 0xFFFFFF);
        g.pose().popPose();
        int y = top + 26;
        for (FormattedCharSequence line : lines) {
            g.drawCenteredString(this.font, line, this.width / 2, y, 0xFFFFFF);
            y += 11;
        }
    }
}
