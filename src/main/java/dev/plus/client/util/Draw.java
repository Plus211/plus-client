package dev.plus.client.util;

import net.minecraft.client.gui.GuiGraphics;

public final class Draw {
    private Draw() {}

    public static void rr(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < r; i++) {
            double k = r - i - 0.5;
            int dx = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - k * k)));
            g.fill(x + dx, y + i, x + w - dx, y + i + 1, color);
            g.fill(x + dx, y + h - 1 - i, x + w - dx, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    public static void glass(GuiGraphics g, int x, int y, int w, int h, int r, int fill, int border) {
        rr(g, x, y, w, h, r, border);
        rr(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    public static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y1 + 1, color);
        g.fill(x1, y2 - 1, x2, y2, color);
        g.fill(x1, y1, x1 + 1, y2, color);
        g.fill(x2 - 1, y1, x2, y2, color);
    }

    public static void text(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(net.minecraft.client.Minecraft.getInstance().font, s, x, y, color, false);
    }

    public static int width(String s) {
        return net.minecraft.client.Minecraft.getInstance().font.width(s);
    }

    public static void line(GuiGraphics g, double x1, double y1, double x2, double y2, int color) {
        double dx = x2 - x1, dy = y2 - y1;
        int n = (int) Math.min(300, Math.max(Math.abs(dx), Math.abs(dy)));
        if (n <= 0) return;
        for (int i = 0; i <= n; i++) {
            int x = (int) (x1 + dx * i / n);
            int y = (int) (y1 + dy * i / n);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
