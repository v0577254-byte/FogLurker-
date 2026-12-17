package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.security.ApiKeyStore;
import com.foglurker.world.WorldSetup;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The world setup (see world/WorldSetup): opens by itself the first time a new singleplayer world is entered, before
 * anything of the mod starts there. Six pages (the creature, its rules, scares, mind, Christmas, chat and voice with the
 * Gemini key); Done saves them with the world and starts the mod, SKIP CONFIG (after "Are you sure?") starts it with the
 * config file's values. It cannot be closed with Esc, and the game is paused while it is open.
 */
public final class WorldSetupScreen extends Screen {
    private static final WorldSetup.Page[] PAGES = WorldSetup.Page.values();
    /** Whole-number settings that are chances in percent (shown with "%"). */
    private static final java.util.Set<String> IN_PERCENT = java.util.Set.of("midnightChance", "tellChance", "quietSpellChance",
            "scheduleJitter");

    private final Map<String, Object> values = new HashMap<>();
    private LurkerDifficulty difficulty;
    private boolean natural = true;
    private WorldSetup.Page page = WorldSetup.Page.CREATURE;
    /** What is typed in the key box (kept while switching pages; never logged, never shown, never sent anywhere). */
    private String keyText = "";
    private Component keyProblem;
    private List<FormattedCharSequence> subtitle = List.of();
    /** Whether a key is saved: looked up when the screen is set up, never while drawing (it reads an encrypted file). */
    private Component keyStatus = Component.empty();

    public WorldSetupScreen() {
        super(Component.translatable("foglurker.setup.title"));
        difficulty = FogLurkerConfig.COMMON.parsedDefaultDifficulty();
        for (WorldSetup.Setting s : WorldSetup.settings()) {
            values.put(s.key(), s.current());
        }
    }

    /** Each client tick: opens itself in this game's own new world while it waits for its setup. */
    public static void tick(Minecraft mc) {
        if (mc.player != null && mc.level != null && mc.screen == null && mc.hasSingleplayerServer()
                && WorldSetup.waitingForSetup()) {
            mc.setScreen(new WorldSetupScreen());
        }
    }

    @Override
    protected void init() {
        keyStatus = keyStatus();
        subtitle = this.font.split(Component.translatable("foglurker.setup.subtitle").withStyle(ChatFormatting.GRAY),
                Math.min(400, this.width - 20));
        int cx = this.width / 2;
        int tabsY = 16 + subtitle.size() * 10 + 4;
        // (Each tab as wide as its name where they all fit; else all the same width.)
        Component[] names = new Component[PAGES.length];
        int[] widths = new int[PAGES.length];
        int total = 0;
        for (int i = 0; i < PAGES.length; i++) {
            names[i] = Component.translatable("foglurker.setup.page." + PAGES[i].name().toLowerCase(java.util.Locale.ROOT));
            widths[i] = Math.max(44, this.font.width(names[i]) + 12);
            total += widths[i] + 2;
        }
        if (total > this.width - 8) {
            java.util.Arrays.fill(widths, (this.width - 8) / PAGES.length - 2);
            total = (widths[0] + 2) * PAGES.length;
        }
        int tabX = cx - total / 2;
        for (int i = 0; i < PAGES.length; i++) {
            WorldSetup.Page p = PAGES[i];
            Button tab = Button.builder(names[i], b -> {
                page = p;
                this.minecraft.tell(this::rebuildWidgets); // (after the click: it would focus a button already gone)
            }).bounds(tabX, tabsY, widths[i], 20).build();
            tab.active = p != page;
            addRenderableWidget(tab);
            tabX += widths[i] + 2;
        }

        List<AbstractWidget> ws = new ArrayList<>();
        if (page == WorldSetup.Page.CREATURE) {
            CycleButton<LurkerDifficulty> d = CycleButton.<LurkerDifficulty>builder(v -> Component.literal(v.displayName()))
                    .withValues(LurkerDifficulty.values()).withInitialValue(difficulty)
                    .create(0, 0, 150, 20, Component.translatable("foglurker.setup.difficulty"), (b, v) -> difficulty = v);
            d.setTooltip(Tooltip.create(Component.translatable("foglurker.setup.difficulty.tip")));
            ws.add(d);
            CycleButton<Boolean> n = CycleButton.onOffBuilder(natural)
                    .create(0, 0, 150, 20, Component.translatable("foglurker.setup.naturalSpawning"), (b, v) -> natural = v);
            n.setTooltip(Tooltip.create(Component.translatable("foglurker.setup.naturalSpawning.tip")));
            ws.add(n);
        }
        for (WorldSetup.Setting s : WorldSetup.settings()) {
            if (s.page() == page) {
                ws.add(widget(s));
            }
        }
        int top = tabsY + 26;
        for (int i = 0; i < ws.size(); i++) {
            AbstractWidget w = ws.get(i);
            w.setX(i % 2 == 0 ? cx - 155 : cx + 5);
            w.setY(top + (i / 2) * 24);
            addRenderableWidget(w);
        }
        if (page == WorldSetup.Page.CHAT) {
            int y = top + ((ws.size() + 1) / 2) * 24 + 12;
            KeyBox box = new KeyBox(this.font, cx - 155, y, 310, 20);
            box.setMaxLength(256);
            box.setValue(keyText);
            box.setResponder(t -> {
                keyText = t;
                keyProblem = null;
            });
            box.setTooltip(Tooltip.create(Component.translatable("foglurker.setup.key.tip")));
            addRenderableWidget(box);
        }

        int fy = this.height - 28;
        addRenderableWidget(Button.builder(Component.translatable("foglurker.setup.accessibility"),
                b -> this.minecraft.setScreen(new AccessibilityScreen(this, false))).bounds(cx - 155, fy, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("foglurker.setup.skip"),
                b -> this.minecraft.setScreen(new SkipSetupScreen(this))).bounds(cx - 50, fy, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("foglurker.setup.done"), b -> done())
                .bounds(cx + 55, fy, 100, 20).build());
    }

    private AbstractWidget widget(WorldSetup.Setting s) {
        Component label = Component.translatable("foglurker.setup." + s.key());
        Tooltip tip = Tooltip.create(Component.translatable("foglurker.setup." + s.key() + ".tip"));
        if (s.kind() == WorldSetup.Kind.BOOL) {
            CycleButton<Boolean> b = CycleButton.onOffBuilder(Boolean.TRUE.equals(values.get(s.key())))
                    .create(0, 0, 150, 20, label, (btn, v) -> values.put(s.key(), v));
            b.setTooltip(tip);
            return b;
        }
        Slider slider = new Slider(label, s.min(), s.max(), ((Number) values.get(s.key())).intValue(),
                s.kind() == WorldSetup.Kind.PERCENT || IN_PERCENT.contains(s.key()) ? "%" : "", v -> values.put(s.key(), v));
        slider.setTooltip(tip);
        return slider;
    }

    /** Done: the key (if one was typed) and the world's values go to this game's server, and the mod starts. */
    private void done() {
        String key = keyText.trim();
        if (!key.isEmpty() && !ApiKeyStore.isPlausible(key)) {
            keyProblem = Component.translatable("foglurker.setup.key_bad").withStyle(ChatFormatting.RED);
            page = WorldSetup.Page.CHAT;
            rebuildWidgets();
            return;
        }
        if (!saveKey(key)) {
            return;
        }
        MinecraftServer server = this.minecraft.getSingleplayerServer();
        if (server != null) {
            Map<String, Object> chosen = Map.copyOf(values);
            LurkerDifficulty d = difficulty;
            boolean nat = natural;
            WorldSetup.submitted();
            server.execute(() -> WorldSetup.finish(server, d, nat, chosen));
        }
        this.minecraft.setScreen(null);
    }

    /**
     * Saves a typed key before the menu closes (this game's own server shares this store: nothing is sent anywhere).
     * On failure the menu stays open with a message. @return true if there was nothing to save or it was saved
     */
    private boolean saveKey(String key) {
        if (key.isEmpty()) {
            return true;
        }
        try {
            ApiKeyStore.set(key); // (encrypted in the mod's secure folder; never logged or sent to a player)
            keyText = "";
            return true;
        } catch (IOException | RuntimeException e) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: could not save the Gemini API key ({})", e.getClass().getSimpleName());
            keyProblem = Component.translatable("foglurker.setup.key_failed").withStyle(ChatFormatting.RED);
            page = WorldSetup.Page.CHAT;
            rebuildWidgets();
            return false;
        }
    }

    /** SKIP CONFIG, then PROCEED: the config file's values, and the mod starts. */
    void skip() {
        String key = keyText.trim();
        if (!key.isEmpty() && !ApiKeyStore.isPlausible(key)) {
            keyProblem = Component.translatable("foglurker.setup.key_bad").withStyle(ChatFormatting.RED);
            page = WorldSetup.Page.CHAT;
            this.minecraft.setScreen(this); // (back to the menu: fix it, or empty the box)
            return;
        } else if (!saveKey(key)) {
            this.minecraft.setScreen(this); // (back to the menu, with the message)
            return;
        }
        MinecraftServer server = this.minecraft.getSingleplayerServer();
        if (server != null) {
            WorldSetup.submitted();
            server.execute(() -> WorldSetup.skip(server));
        }
        this.minecraft.setScreen(null);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false; // (Done, or SKIP CONFIG: nothing else starts the mod here)
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    /** For the dev showcase and checks: the page showing, and choosing one. */
    public WorldSetup.Page page() {
        return page;
    }

    public void showPage(WorldSetup.Page p) {
        page = p;
        rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // (the background and the buttons)
        g.drawCenteredString(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), this.width / 2, 6, 0xFFFFFF);
        int y = 18;
        for (FormattedCharSequence line : subtitle) {
            g.drawCenteredString(this.font, line, this.width / 2, y, 0xFFFFFF);
            y += 10;
        }
        if (page == WorldSetup.Page.CHAT) {
            for (var w : this.children()) {
                if (w instanceof KeyBox box) {
                    Component status = keyProblem != null ? keyProblem : keyStatus;
                    g.drawString(this.font, status, box.getX(), box.getY() - 11, 0xFFFFFF);
                }
            }
        }
    }

    private static Component keyStatus() {
        String stored = ApiKeyStore.storedKey();
        if (stored == null && ApiKeyStore.storedKeyBusy()) {
            return Component.translatable("foglurker.setup.key_busy").withStyle(ChatFormatting.GRAY);
        }
        MutableComponent c = stored != null
                ? Component.translatable("foglurker.setup.key_saved")
                : ApiKeyStore.fromEnvironment() ? Component.translatable("foglurker.setup.key_env")
                : Component.translatable("foglurker.setup.key_none");
        return c.withStyle(ChatFormatting.GRAY);
    }

    /** The Gemini key box: shows dots, never the key, and the narrator never reads it out. */
    private static final class KeyBox extends EditBox {
        KeyBox(Font font, int x, int y, int w, int h) {
            super(font, x, y, w, h, Component.translatable("foglurker.setup.key"));
            setFormatter((text, start) -> FormattedCharSequence.forward("\u2022".repeat(text.length()), Style.EMPTY));
            setHint(Component.translatable("foglurker.setup.key_hint").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            return Component.translatable("foglurker.setup.key");
        }

        /** Copy and cut would put the real key on the clipboard: they do nothing here (paste still works). */
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (Screen.isCopy(keyCode) || Screen.isCut(keyCode)) {
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
    }

    /** A whole-number slider from min to max. */
    private static final class Slider extends AbstractSliderButton {
        private final Component label;
        private final int min;
        private final int max;
        private final String unit;
        private final IntConsumer onChange;

        Slider(Component label, int min, int max, int v, String unit, IntConsumer onChange) {
            super(0, 0, 150, 20, Component.empty(), (Math.max(min, Math.min(max, v)) - min) / (double) Math.max(1, max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.unit = unit;
            this.onChange = onChange;
            updateMessage();
        }

        private int current() {
            return min + (int) Math.round(this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(label.copy().append(": " + current() + unit));
        }

        @Override
        protected void applyValue() {
            onChange.accept(current());
        }
    }
}
