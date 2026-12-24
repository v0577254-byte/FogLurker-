package com.foglurker.mixin;

import com.foglurker.client.SeasonalMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** In 1.21.1 the widgets are already drawn by the time the logo is rendered. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Redirect(method = "renderPanorama", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/PanoramaRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;IIFF)V"),
            require = 0)
    private void foglurker$background(PanoramaRenderer vanilla, GuiGraphics g, int w, int h, float fade, float tick) {
        if (SeasonalMenu.enabled()) {
            SeasonalMenu.render(g, w, h, tick);
        } else {
            vanilla.render(g, w, h, fade, tick);
        }
    }
}
