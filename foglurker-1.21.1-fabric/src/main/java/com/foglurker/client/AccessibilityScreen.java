package com.foglurker.client;

import com.foglurker.config.ConfigSpec;
import com.foglurker.config.FogLurkerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * Fog Lurker's accessibility settings, opened from the warning ("Accessibility settings..."): each one is saved to
 * config/foglurker-client.toml at once, and only changes what this player sees and hears.
 */
public final class AccessibilityScreen extends Screen {
    private final Screen parent;
    private final boolean fromWarning;

    public AccessibilityScreen(Screen parent, boolean fromWarning) {
        super(Component.translatable("foglurker.accessibility.title"));
        this.parent = parent;
        this.fromWarning = fromWarning;
    }

    boolean fromWarning() {
        return fromWarning;
    }

    @Override
    protected void init() {
        var c = FogLurkerConfig.CLIENT;
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = Math.max(32, this.height / 2 - 76);
        addRenderableWidget(toggle("reduced_glitch", c.reducedGlitch, left, y));
        addRenderableWidget(toggle("flashes", c.flashes, right, y));
        y += 24;
        addRenderableWidget(new Slider("jumpscare_volume", left, y, c.jumpscareVolume.get(), v -> slide(c.jumpscareVolume, v)));
        addRenderableWidget(new Slider("screen_shake", right, y, c.screenShake.get(), v -> slide(c.screenShake, v)));
        y += 24;
        addRenderableWidget(toggle("sudden_loud_sounds", c.suddenLoudSounds, left, y));
        addRenderableWidget(toggle("hallucinations", c.hallucinations, right, y));
        y += 24;
        addRenderableWidget(new Slider("scare_volume", left, y, c.scareVolume.get(), v -> slide(c.scareVolume, v)));
        addRenderableWidget(toggle("faces", c.jumpscareFaces, right, y));
        y += 36;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(this.width / 2 - 100, y, 200, 20).build());
    }

    private CycleButton<Boolean> toggle(String key, ConfigSpec.BooleanValue value, int x, int y) {
        return CycleButton.onOffBuilder(value.get())
                .withTooltip(v -> Tooltip.create(Component.translatable("foglurker.accessibility." + key + ".tip")))
                .create(x, y, 150, 20, Component.translatable("foglurker.accessibility." + key), (b, v) -> set(value, v));
    }

    private static <T> void set(ConfigSpec.ConfigValue<T> value, T v) {
        value.set(v);
        FogLurkerConfig.CLIENT_SPEC.save(); // (written to config/foglurker-client.toml at once)
    }

    /**
     * A slider moved: set at once, saved when it is let go or the screen closes, not on every step. (Opened from the
     * warning, the mod's sounds stay silent: nothing frightening plays while it is open.)
     */
    private void slide(ConfigSpec.ConfigValue<Integer> value, int v) {
        value.set(v);
        unsaved = true;
    }

    private boolean unsaved;

    private void saveSliders() {
        if (unsaved) {
            unsaved = false;
            FogLurkerConfig.CLIENT_SPEC.save();
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        saveSliders();
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // (the background and the buttons)
        g.drawCenteredString(this.font, this.title, this.width / 2, Math.max(12, this.height / 2 - 100), 0xFFFFFF);
    }

    /** A 0..100 % slider. */
    private static final class Slider extends AbstractSliderButton {
        private final String key;
        private final IntConsumer onChange;

        Slider(String key, int x, int y, int percent, IntConsumer onChange) {
            super(x, y, 150, 20, Component.empty(), Math.max(0, Math.min(100, percent)) / 100.0);
            this.key = key;
            this.onChange = onChange;
            setTooltip(Tooltip.create(Component.translatable("foglurker.accessibility." + key + ".tip")));
            updateMessage();
        }

        private int percent() {
            return (int) Math.round(this.value * 100);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("foglurker.accessibility." + key).append(": " + percent() + "%"));
        }

        @Override
        protected void applyValue() {
            onChange.accept(percent());
        }

        /** Moved with the arrow keys: saved at once (there is no letting go). */
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            boolean used = super.keyPressed(keyCode, scanCode, modifiers);
            if (used && Minecraft.getInstance().screen instanceof AccessibilityScreen screen) {
                screen.saveSliders();
            }
            return used;
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            if (Minecraft.getInstance().screen instanceof AccessibilityScreen screen) {
                screen.saveSliders();
            }
        }
    }
}
