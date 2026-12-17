package com.foglurker.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** SKIP CONFIG asks first: "Are you sure?", with [CANCEL] (back to the setup) and [PROCEED]. */
public final class SkipSetupScreen extends Screen {
    private final WorldSetupScreen parent;
    private List<FormattedCharSequence> message = List.of();

    public SkipSetupScreen(WorldSetupScreen parent) {
        super(Component.translatable("foglurker.setup.skip.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        message = this.font.split(Component.translatable("foglurker.setup.skip.message"), Math.min(360, this.width - 40));
        int y = Math.min(this.height - 40, this.height / 2 + 10 + message.size() * 6);
        addRenderableWidget(Button.builder(Component.translatable("foglurker.setup.skip.cancel"), b -> onClose())
                .bounds(this.width / 2 - 155, y, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("foglurker.setup.skip.proceed"), b -> parent.skip())
                .bounds(this.width / 2 + 5, y, 150, 20).build());
    }

    /** Esc is [CANCEL]: back to the setup. */
    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    /** For the dev showcase: PROCEED. */
    public void pressProceed() {
        parent.skip();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick); // (the background and the buttons)
        int top = Math.max(20, this.height / 2 - 30 - message.size() * 6);
        g.pose().pushPose();
        g.pose().translate(this.width / 2F, top, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawCenteredString(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), 0, 0, 0xFFFFFF);
        g.pose().popPose();
        int y = top + 28;
        for (FormattedCharSequence line : message) {
            g.drawCenteredString(this.font, line, this.width / 2, y, 0xFFFFFF);
            y += 11;
        }
    }
}
