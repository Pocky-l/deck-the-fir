package com.pockyl.deck_the_fir.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The dressing box for a tree worked by tracked hands (VR), where the station shows no screen of its own: the same box as at
 * the screen's edge, in a screen that the VR mod hangs before the eyes and points at with a controller. The world goes on behind
 * it, so each change shows on the tree at once. Shutting the box by its bauble closes it, as does the controller's menu button.
 */
final class DressingScreen extends Screen {
    private final DecorPanel panel;

    DressingScreen(DecorPanel panel) {
        super(Component.translatable("deck_the_fir.decor.open"));
        this.panel = panel;
    }

    @Override
    protected void init() {
        panel.openNow();
    }

    @Override
    public void tick() {
        if (panel.isShut() && minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        panel.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        panel.pointerHeld = button == 0;
        panel.mouseClicked(mouseX, mouseY, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        panel.pointerHeld = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        panel.mouseScrolled(mouseX, mouseY, scrollY);
        return true;
    }

    @Override
    public void removed() {
        panel.pointerHeld = false;
        panel.onClosed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
