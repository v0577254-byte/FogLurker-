package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.util.SeasonalMenuRule;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Fixed projection between the vanilla background and logo. Minecraft owns both reloadable textures. */
public final class SeasonalMenu {
    private static final ResourceLocation FOREST = FogLurkerMod.id("textures/menu/winter.png");
    private static final ResourceLocation MIST = FogLurkerMod.id("textures/menu/mist.png");
    private static boolean enabled;

    private SeasonalMenu() {}

    /** Read the calendar at screen init, including when returning from a world. */
    public static boolean initialize() {
        try {
            enabled = SeasonalMenuRule.shows(FogLurkerConfig.CLIENT.seasonalMenu.get(),
                    java.time.LocalDate.now().getMonthValue());
        } catch (IllegalStateException notLoadedYet) {
            enabled = false;
        }
        return enabled;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static Button button() {
        return Button.builder(label(), b -> {
            var fog = FogLurkerConfig.CLIENT.menuFog;
            fog.set(!fog.get());
            FogLurkerConfig.CLIENT_SPEC.save();
            b.setMessage(label());
        }).bounds(4, 4, 74, 16).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("foglurker.menu.seasonal.tooltip"))).build();
    }

    private static Component label() {
        return Component.translatable(FogLurkerConfig.CLIENT.menuFog.get()
                ? "foglurker.menu.seasonal.on" : "foglurker.menu.seasonal.off");
    }

    public static void render(GuiGraphics g, int w, int h, float partialTick) {
        if (w <= 0 || h <= 0 || !enabled) {
            return;
        }
        // Cover without stretching. The eyes are at 71.3% of the plate width.
        int height = Math.max(h, (w * 2 + 4) / 5);
        int width = (height * 5 + 1) / 2;
        int target = Math.max(Math.round(w * .81F), w / 2 + 100 + height / 5);
        int eye = Math.min(target, w - Math.round(height * .288F));
        int left = Math.max(w - width, Math.min(0, eye - Math.round(width * .713F)));
        g.setColor(1F, 1F, 1F, 1F);
        g.blit(FOREST, left, (h - height) / 2, width, height, 0F, 0F, 2560, 1024, 2560, 1024);
        if (!FogLurkerConfig.CLIENT.menuFog.get()) {
            return;
        }
        double speed = FogLurkerConfig.CLIENT.screenEffects.get()
                ? Minecraft.getInstance().options.panoramaSpeed().get() : 0;
        double seconds = Util.getMillis() * speed / 1000.0;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // Transparent edges wrap outside the viewport. Subpixel motion even at large GUI scales.
        for (int i = 0; i < 3; i++) {
            int span = Math.max(1, Math.round(w * (.75F + .13F * i)));
            int band = Math.max(1, Math.round(h * (.32F + .07F * i)));
            int top = Math.round(h * (.43F + .115F * i));
            double offset = ((seconds * (.004 + i * .002) + .21 + i * .38) % 1) * span;
            int start = (int) offset - span;
            float u = (float) (((int) offset - offset) * 1024 / span);
            g.setColor(1F, 1F, 1F, .17F + i * .06F);
            for (int x = start; x < w; x += span) {
                g.blit(MIST, x, top, span, band, u, 0F, 1024, 256, 1024, 256);
            }
        }
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }
}
