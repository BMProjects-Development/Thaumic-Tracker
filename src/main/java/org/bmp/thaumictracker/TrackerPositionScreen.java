package org.bmp.thaumictracker;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Items;
import org.bmp.thaumictracker.TrackerHud.Bounds;
import org.bmp.thaumictracker.TrackerHud.Panel;
import org.bmp.thaumictracker.TrackerPreferences.Position;
import org.lwjgl.glfw.GLFW;

final class TrackerPositionScreen extends Screen {
    private final TrackerPreferences preferences;
    private final TrackerHud hud;
    private final TrackerSnapshot preview;
    private Position position;
    private Panel panel;
    private Bounds bounds;
    private List<FormattedCharSequence> hint;
    private Button reset;
    private Button done;
    private int titleY;
    private boolean draggingPanel;
    private double grabX;
    private double grabY;

    TrackerPositionScreen(TrackerPreferences preferences, TrackerHud hud, TrackerSnapshot snapshot) {
        super(TrackerSnapshot.tr("position.title"));
        this.preferences = preferences;
        this.hud = hud;
        this.position = preferences.position();
        this.preview = snapshot == null ? example() : snapshot;
    }

    private static TrackerSnapshot example() {
        var iron = Items.IRON_INGOT.getDefaultInstance();
        var planks = Items.OAK_PLANKS.getDefaultInstance();
        return new TrackerSnapshot(TrackerSnapshot.tr("position.example"), TrackerSnapshot.tr("stage", 1, 2),
                List.of(new TrackerSnapshot.Row(iron.getHoverName(), iron, true, "4 / 4"),
                        new TrackerSnapshot.Row(planks.getHoverName(), planks, false, "2 / 4")), false);
    }

    @Override
    protected void init() {
        draggingPanel = false;
        panel = hud.layout(font, preview, width, height);
        hint = font.split(TrackerSnapshot.tr("position.hint"), Math.max(1, width - 16));
        int buttonWidth = Math.clamp((width - 16) / 2, 1, 110);
        reset = addRenderableWidget(Button.builder(TrackerSnapshot.tr("position.reset"), button -> {
            position = null;
            updateBounds();
        }).bounds(width / 2 - buttonWidth - 3, 0, buttonWidth, 20).build());
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 + 3, 0, buttonWidth, 20).build());
        updateBounds();
    }

    private void updateBounds() {
        bounds = panel == null ? null : panel.bounds(width, height, position);
        // Keep the controls on the side with more space around the preview.
        boolean atTop = bounds != null && bounds.y() > height - bounds.y() - bounds.height();
        int buttonsY = atTop ? 22 + 10 * hint.size() : Math.max(0, height - 26);
        titleY = Math.max(0, buttonsY - 16 - 10 * hint.size());
        reset.setY(buttonsY);
        done.setY(buttonsY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        extractTransparentBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (panel != null) TrackerHud.draw(graphics, font, panel, bounds);
        graphics.nextStratum();
        graphics.centeredText(font, title, width / 2, titleY, 0xFFFFFFFF);
        int y = titleY + 13;
        for (var line : hint) {
            graphics.centeredText(font, line, width / 2, y, 0xFFE0E0E0);
            y += 10;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double x = event.x();
        double y = event.y();
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || bounds == null || !bounds.contains(x, y)) return false;
        draggingPanel = true;
        grabX = x - bounds.x();
        grabY = y - bounds.y();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !draggingPanel) return super.mouseDragged(event, dx, dy);
        int travelX = width - bounds.width();
        int travelY = height - bounds.height();
        position = new Position(Math.clamp((event.x() - grabX) / travelX, 0, 1), Math.clamp((event.y() - grabY) / travelY, 0, 1));
        updateBounds();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !draggingPanel) return super.mouseReleased(event);
        draggingPanel = false;
        return true;
    }

    @Override
    public void removed() {
        preferences.setPosition(position);
    }
}
