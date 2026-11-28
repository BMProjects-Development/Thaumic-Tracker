package org.bmp.thaumictracker;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.bmp.thaumictracker.TrackerPreferences.Position;

/** A compact, quiet panel; all content shares the same scale for crisp item/text alignment. */
public final class TrackerHud {
    private static final float SCALE = 0.8f;
    private static final int WIDTH = 216;
    private static final int TEXT = 0xFFE2DBE9;
    private static final int MUTED = 0xFFA99EB2;
    private static final int MET = 0xFF8CC8A1;
    private int page;
    private int pages = 1;
    private Component lastStatus;

    private record RowLayout(TrackerSnapshot.Row row, List<FormattedCharSequence> lines, int textOffset, int height) {}

    record Bounds(int x, int y, int width, int height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    record Panel(int width, int height, int header, List<FormattedCharSequence> title,
                 List<FormattedCharSequence> status, List<FormattedCharSequence> ready,
                 List<RowLayout> rows, List<FormattedCharSequence> footer) {
        Bounds bounds(int guiWidth, int guiHeight, Position position) {
            int pixelWidth = (int) Math.ceil(width * SCALE);
            int pixelHeight = (int) Math.ceil(height * SCALE);
            int travelX = Math.max(0, guiWidth - pixelWidth);
            int travelY = Math.max(0, guiHeight - pixelHeight);
            int x = position == null ? Math.max(0, travelX - 8) : (int) Math.round(travelX * position.x());
            int y = position == null ? Math.min(54, travelY) : (int) Math.round(travelY * position.y());
            return new Bounds(x, y, pixelWidth, pixelHeight);
        }
    }

    public void nextPage() { page = (page + 1) % pages; }
    public void reset() { page = 0; pages = 1; lastStatus = null; }

    public void render(GuiGraphics graphics, TrackerSnapshot snapshot, Position position) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) return;
        Panel panel = layout(mc.font, snapshot, graphics.guiWidth(), graphics.guiHeight());
        if (panel != null) draw(graphics, mc.font, panel, panel.bounds(graphics.guiWidth(), graphics.guiHeight(), position));
    }

    Panel layout(Font font, TrackerSnapshot snapshot, int guiWidth, int guiHeight) {
        int width = Math.min(WIDTH, (int) ((guiWidth - 16) / SCALE));
        if (width < 120 || guiHeight < 130) return null;
        var title = lines(font, snapshot.title(), width - 14, 2);
        var status = lines(font, snapshot.status(), width - 14, 2);
        var ready = snapshot.ready() ? lines(font, TrackerSnapshot.tr("ready"), width - 14, 2)
                : List.<FormattedCharSequence>of();
        int header = 7 + title.size() * 10 + 3 + status.size() * 9 + 7;
        int readyHeight = ready.isEmpty() ? 0 : ready.size() * 9 + 5;
        int rowBudget = Math.max(24, (int) ((guiHeight - 54 - 48) / SCALE) - header - readyHeight - 16);
        List<List<RowLayout>> sections = paginate(font, snapshot.rows(), width, rowBudget);
        pages = sections.size();
        if (!snapshot.status().equals(lastStatus)) { page = 0; lastStatus = snapshot.status(); }
        page = Math.floorMod(page, pages);
        List<RowLayout> visible = sections.get(page);
        int rowsHeight = visible.stream().mapToInt(RowLayout::height).sum();
        var footer = pages > 1 ? lines(font,
                TrackerSnapshot.tr("page", page + 1, pages, ThaumicTracker.NEXT_PAGE.getTranslatedKeyMessage()),
                width - 14, 1) : List.<FormattedCharSequence>of();
        int height = header + rowsHeight + readyHeight + (footer.isEmpty() ? 0 : 13) + 4;
        return new Panel(width, height, header, title, status, ready, visible, footer);
    }

    static void draw(GuiGraphics graphics, Font font, Panel panel, Bounds bounds) {
        int width = panel.width();
        graphics.pose().pushPose();
        graphics.pose().translate(bounds.x(), bounds.y(), 0);
        graphics.pose().scale(SCALE, SCALE, 1);
        try {
            graphics.fill(0, 0, width, panel.height(), 0xA0181520);
            graphics.fill(0, 0, width, 1, 0x605F4E70);
            graphics.fill(0, 0, 26, 1, 0xC0B69ACB);
            int lineY = 7;
            for (var line : panel.title()) {
                graphics.drawString(font, line, 7, lineY, TEXT, false);
                lineY += 10;
            }
            lineY += 3;
            for (var line : panel.status()) {
                graphics.drawString(font, line, 7, lineY, MUTED, false);
                lineY += 9;
            }
            int rowY = panel.header();
            graphics.fill(7, rowY - 4, width - 7, rowY - 3, 0x205F4E70);
            for (RowLayout layout : panel.rows()) {
                var row = layout.row();
                int color = row.met() ? MET : TEXT;
                if (row.met()) {
                    graphics.fill(6, rowY + 5, 7, rowY + 7, MET);
                    graphics.fill(7, rowY + 7, 8, rowY + 8, MET);
                    graphics.fill(8, rowY + 5, 9, rowY + 7, MET);
                    graphics.fill(9, rowY + 3, 10, rowY + 5, MET);
                } else {
                    graphics.fill(7, rowY + 6, 9, rowY + 8, 0x907D708C);
                }
                if (!row.icon().isEmpty()) {
                    graphics.pose().pushPose();
                    graphics.pose().translate(14, rowY + 1, 0);
                    graphics.pose().scale(0.75f, 0.75f, 1);
                    graphics.renderItem(row.icon(), 0, 0);
                    graphics.pose().popPose();
                }
                int textY = rowY + (layout.lines().size() == 1 ? 3 : 0);
                for (var line : layout.lines()) {
                    graphics.drawString(font, line, layout.textOffset(), textY, color, false);
                    textY += 9;
                }
                if (!row.count().isEmpty()) graphics.drawString(font, row.count(),
                        width - 7 - font.width(row.count()), rowY + 3, row.met() ? MET : MUTED, false);
                rowY += layout.height();
            }
            if (!panel.ready().isEmpty()) {
                rowY += 3;
                for (var line : panel.ready()) {
                    graphics.drawString(font, line, 7, rowY, MET, false);
                    rowY += 9;
                }
                rowY += 2;
            }
            for (var line : panel.footer()) graphics.drawString(font, line, 7, rowY + 2, MUTED, false);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static List<List<RowLayout>> paginate(Font font, List<TrackerSnapshot.Row> rows, int width, int budget) {
        List<List<RowLayout>> sections = new ArrayList<>();
        List<RowLayout> current = new ArrayList<>();
        int height = 0;
        for (var row : rows) {
            int offset = row.icon().isEmpty() ? 15 : 31;
            int countWidth = row.count().isEmpty() ? 0 : font.width(row.count()) + 7;
            var text = lines(font, row.text(), Math.max(24, width - offset - 7 - countWidth), 2);
            int rowHeight = Math.max(14, text.size() * 9) + 3;
            if (!current.isEmpty() && (current.size() >= 5 || height + rowHeight > budget)) {
                sections.add(current);
                current = new ArrayList<>();
                height = 0;
            }
            current.add(new RowLayout(row, text, offset, rowHeight));
            height += rowHeight;
        }
        sections.add(current);
        return sections;
    }

    private static List<FormattedCharSequence> lines(Font font, Component text, int width, int limit) {
        var wrapped = font.split(text, width);
        if (wrapped.size() <= limit) return wrapped;
        // Reserve room for an ellipsis rather than silently cutting off a long requirement.
        wrapped = font.split(text, Math.max(12, width - font.width("…")));
        List<FormattedCharSequence> clipped = new ArrayList<>(wrapped.subList(0, limit));
        clipped.set(limit - 1, FormattedCharSequence.composite(clipped.getLast(),
                FormattedCharSequence.forward("…", Style.EMPTY)));
        return clipped;
    }
}
