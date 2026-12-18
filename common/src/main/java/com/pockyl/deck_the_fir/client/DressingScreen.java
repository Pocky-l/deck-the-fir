package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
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
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // No dimmed or blurred world behind the box: each change shows on the tree at once.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        panel.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int button = button(event);
        panel.pointerHeld = button == 0;
        panel.mouseClicked(event.x(), event.y(), button);
        return true;
    }

    /** The button as the panel counts it (0 left, 1 right, 2 middle), whatever the game's input names it. */
    private static int button(MouseButtonEvent event) {
        return switch (event.button()) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> event.button();
        };
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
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
