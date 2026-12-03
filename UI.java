package dev.pvp.visuals;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Общий стиль: цвета и скруглённые прямоугольники. */
public final class UI {
    public static final int ACCENT = 0xFF8B6CFF, PANEL = 0xF2101018, SIDE = 0xF20B0B12,
            CARD = 0xFF1B1B27, CARD_HOT = 0xFF252536, OFF = 0xFF3A3A4A, TEXT = 0xFFE6E6F0, DIM = 0xFF8A8A9C;

    private UI() {}

    public static void rr(DrawContext c, int x, int y, int w, int h, int r, int col) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        c.fill(x, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int in = (int) Math.ceil(r - Math.sqrt(r * r - dy * dy));
            c.fill(x + in, y + i, x + w - in, y + i + 1, col);
            c.fill(x + in, y + h - i - 1, x + w - in, y + h - i, col);
        }
    }

    /** Кнопка в стиле мода. */
    public static void button(DrawContext c, TextRenderer tr, int x, int y, int w, int h,
                              String label, boolean hot, boolean active) {
        rr(c, x, y, w, h, 4, hot && active ? CARD_HOT : CARD);
        if (hot && active) rr(c, x + 4, y + h - 2, w - 8, 1, 0, ACCENT);
        c.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, active ? TEXT : DIM, false);
    }
}
