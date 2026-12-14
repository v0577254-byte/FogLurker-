package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.util.SeasonalMenuRule;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The seasonal title screen (Christmas feature 23), client only: fog drifting along the bottom of the title screen's
 * panorama and, now and then, a tall figure standing in it at the edges. Drawn between the panorama and the logo (see
 * mixin/TitleScreenMixin), so the logo, the buttons, the splash text and anything another mod adds stay on top and
 * untouched. Nothing flashes, nothing plays a sound, nothing is loaded from the network. A small button in the top-left
 * corner switches it on and off (saved in the client config, before any world is loaded); with the setting at
 * "december" it only shows in December, by this computer's own calendar.
 */
public final class SeasonalMenu {
    private static final ResourceLocation WISPS = FogLurkerMod.id("textures/misc/fog_wisps.png");
    private static final ResourceLocation FIGURE = FogLurkerMod.id("textures/misc/reflection_silhouette.png");

    /** Dev showcase only: the figures stand there the whole time (to photograph them). */
    public static boolean showcaseFigures;

    private SeasonalMenu() {
    }

    public static boolean shows() {
        try {
            return SeasonalMenuRule.shows(FogLurkerConfig.CLIENT.seasonalMenu.get(), java.time.LocalDate.now().getMonthValue());
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    /** The small switch in the corner of the title screen. */
    public static Button button() {
        return Button.builder(label(), b -> {
            try {
                FogLurkerConfig.CLIENT.seasonalMenu.set(SeasonalMenuRule.toggled(FogLurkerConfig.CLIENT.seasonalMenu.get(),
                        java.time.LocalDate.now().getMonthValue()));
            } catch (IllegalStateException notLoadedYet) {
                return;
            }
            b.setMessage(label());
        }).bounds(4, 4, 74, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("foglurker.menu.seasonal.tooltip"))).build();
    }

    private static Component label() {
        return Component.translatable(shows() ? "foglurker.menu.seasonal.on" : "foglurker.menu.seasonal.off");
    }

    /** Between the panorama and the logo. */
    public static void render(GuiGraphics g, int w, int h, float partialTick) {
        if (!shows() || w <= 0 || h <= 0) {
            return;
        }
        boolean moving = FogLurkerConfig.CLIENT.screenEffects.get(); // (off: the fog holds still)
        double sec = moving ? Util.getMillis() / 1000.0 : 0.0;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // The figures first, so the fog lies over their feet. Each comes and goes over half a minute or so.
        int fh = Math.max(24, (int) (h * 0.34));
        int fw = Math.max(6, fh / 4);
        figure(g, (int) (w * 0.10), (int) (h * 0.90) - fh, fw, fh, visibility(sec, 0.0));
        figure(g, (int) (w * 0.86), (int) (h * 0.88) - fh, fw, fh, visibility(sec, 17.0));
        // The fog: a band thickening toward the bottom, and wisps of it drifting slowly across.
        int top = (int) (h * 0.52);
        g.fillGradient(0, top, w, h, 0x00B4BCC6, 0xC0B4BCC6);
        // (the gradient is drawn and flushed through a render type whose clean-up turns blending off again: back on
        // for the wisps, or they come out as solid blocks)
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        int ww = Math.max(64, (int) (w * 0.7));
        int wh = Math.max(24, (int) (h * 0.30));
        for (int i = 0; i < 4; i++) {
            double speed = 9 + i * 4; // (pixels a second, in GUI units)
            int x = (int) (((sec * speed + i * w * 0.37) % (w + ww)) - ww);
            int y = (int) (h - wh * (0.95 - i * 0.12));
            g.setColor(0.82F, 0.85F, 0.9F, 0.30F - i * 0.04F);
            g.blit(WISPS, x, y, ww, wh, 0F, 0F, 128, 128, 128, 128);
        }
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    /** 0..1: mostly not there; for about a third of the time it slowly appears, stands, and fades. */
    static float visibility(double sec, double offset) {
        if (showcaseFigures) {
            return 1F;
        }
        double phase = ((sec + offset) % 34.0) / 34.0;
        float v = (float) Math.sin(Math.max(0, phase - 0.62) / 0.38 * Math.PI);
        return Mth.clamp(v, 0F, 1F);
    }

    private static void figure(GuiGraphics g, int x, int y, int w, int h, float v) {
        if (v <= 0.01F) {
            return;
        }
        g.setColor(0.04F, 0.04F, 0.06F, 0.55F * v);
        g.blit(FIGURE, x, y, w, h, 0F, 0F, 32, 128, 32, 128);
        g.setColor(1F, 1F, 1F, 1F);
    }
}
