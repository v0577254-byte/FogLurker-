package com.foglurker.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The seasonal title screen (client/SeasonalMenu): drawn after the panorama, before the logo and the buttons. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/LogoRenderer;renderLogo(Lnet/minecraft/client/gui/GuiGraphics;IF)V"),
            require = 0) // optional: if another mod draws the title screen its own way, it is simply not drawn
    private void foglurker$seasonal(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        com.foglurker.client.SeasonalMenu.render(g, self.width, self.height, partialTick);
    }
}
