package dev.plus.client.gui;

import dev.plus.client.PlusClient;
import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** ClickGUI kinh mo, bo tron. Doc chuot bang GLFW nen khong phu thuoc chu ky ham input cua tung ban MC. */
public class ClickGui extends Screen {
    private static final int FILL = 0xC0221844;
    private static final int BORDER = 0x66C9B6FF;
    private static final int ACCENT = 0xAA8B5CF6;
    private static final int SOFT = 0x2AFFFFFF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFC9C9D8;

    private Category cat = Category.COMBAT;
    private Module open;
    private Setting drag;
    private int dragX;
    private int dragW;
    private double scroll;
    private int contentH;
    private boolean prevDown;
    private boolean moved;
    private boolean pressEdge;
    private boolean clickPending;
    private int pressX;
    private int pressY;
    private int lastY;

    public ClickGui() {
        super(Component.literal("Plus Client"));
    }

    @Override
    public void removed() {
        dev.plus.client.core.Config.save(PlusClient.modules);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= scrollY * 16;
        return true;
    }

    private static boolean hit(int px, int py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long win = GLFW.glfwGetCurrentContext();
        boolean down = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        pressEdge = false;
        clickPending = false;
        if (down && !prevDown) {
            pressEdge = true;
            pressX = mx;
            pressY = my;
            lastY = my;
            moved = false;
        } else if (down) {
            if (drag == null) {
                if (Math.abs(my - pressY) > 5) moved = true;
                if (moved) scroll -= (my - lastY);
                lastY = my;
            }
        } else if (prevDown) {
            if (!moved && drag == null) clickPending = true;
            drag = null;
        }
        prevDown = down;

        if (drag != null && down) {
            double f = Math.max(0, Math.min(1, (mx - dragX) / (double) dragW));
            double v = drag.min + f * (drag.max - drag.min);
            double range = drag.max - drag.min;
            double step = range >= 20 ? 1 : (range >= 5 ? 0.1 : 0.01);
            drag.value = Math.max(drag.min, Math.min(drag.max, Math.round(v / step) * step));
        }

        int w = this.width;
        int h = this.height;
        g.fill(0, 0, w, h, 0x99080812);
        int pw = Math.min(w - 10, 340);
        int ph = Math.min(h - 10, 260);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        Draw.glass(g, px, py, pw, ph, 10, FILL, BORDER);

        Draw.text(g, "Plus Client", px + 12, py + 10, WHITE);
        int count = 0;
        for (Module m : PlusClient.modules.all) if (m.enabled) count++;
        String cs = count + " on";
        Draw.text(g, cs, px + pw - 30 - Draw.width(cs), py + 10, 0xFFC9B6FF);
        Draw.text(g, "x", px + pw - 18, py + 10, WHITE);
        if (clickPending && hit(pressX, pressY, px + pw - 26, py + 4, 22, 18)) {
            this.onClose();
            return;
        }

        Category[] cats = Category.values();
        int gap = 6;
        int tw = (pw - 20 - gap * (cats.length - 1)) / cats.length;
        int ty = py + 26;
        for (int i = 0; i < cats.length; i++) {
            int x = px + 10 + i * (tw + gap);
            boolean sel = cats[i] == cat;
            Draw.rr(g, x, ty, tw, 18, 8, sel ? ACCENT : SOFT);
            String label = cats[i].label;
            Draw.text(g, label, x + (tw - Draw.width(label)) / 2, ty + 5, WHITE);
            if (clickPending && hit(pressX, pressY, x, ty, tw, 18) && cats[i] != cat) {
                cat = cats[i];
                scroll = 0;
                open = null;
            }
        }

        int lx = px + 10;
        int ly = py + 52;
        int lw = pw - 20;
        int lh = ph - 62;
        double maxScroll = Math.max(0, contentH - lh);
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        boolean pressInList = pressY >= ly && pressY < ly + lh;

        g.enableScissor(lx, ly, lx + lw, ly + lh);
        int y = ly - (int) scroll;
        for (Module m : PlusClient.modules.of(cat)) {
            int rh = 24;
            Draw.rr(g, lx, y, lw, rh, 8, m.enabled ? ACCENT : SOFT);
            Draw.text(g, m.name, lx + 10, y + 8, WHITE);
            boolean hasSettings = !m.settings.isEmpty();
            if (hasSettings) Draw.text(g, open == m ? "v" : ">", lx + lw - 16, y + 8, GREY);
            int pillX = lx + lw - 50;
            Draw.rr(g, pillX, y + 7, 24, 10, 5, m.enabled ? WHITE : 0x55FFFFFF);
            int knobX = m.enabled ? pillX + 14 : pillX + 2;
            Draw.rr(g, knobX, y + 9, 8, 6, 3, m.enabled ? 0xFF7C4DFF : WHITE);
            if (clickPending && pressInList && hit(pressX, pressY, lx, y, lw, rh)) {
                if (hasSettings && pressX >= lx + lw - 24) open = (open == m) ? null : m;
                else m.toggle();
            }
            y += rh + 4;

            if (open == m) {
                for (Setting s : m.settings) {
                    if (s.bool) {
                        int sh = 18;
                        Draw.rr(g, lx + 8, y, lw - 16, sh, 6, 0x22FFFFFF);
                        Draw.text(g, s.name, lx + 16, y + 5, GREY);
                        int px2 = lx + lw - 16 - 22;
                        Draw.rr(g, px2, y + 4, 20, 10, 5, s.on() ? WHITE : 0x55FFFFFF);
                        Draw.rr(g, s.on() ? px2 + 11 : px2 + 2, y + 6, 7, 6, 3, s.on() ? 0xFF7C4DFF : WHITE);
                        if (clickPending && pressInList && hit(pressX, pressY, lx + 8, y, lw - 16, sh)) {
                            s.value = s.on() ? 0 : 1;
                        }
                        y += sh + 2;
                    } else {
                        int sh = 28;
                        Draw.rr(g, lx + 8, y, lw - 16, sh, 6, 0x22FFFFFF);
                        Draw.text(g, s.name, lx + 16, y + 4, GREY);
                        double range = s.max - s.min;
                        String val = range >= 20 ? String.valueOf((int) Math.round(s.value))
                                : String.format(Locale.ROOT, "%.2f", s.value);
                        Draw.text(g, val, lx + lw - 16 - Draw.width(val) - 4, y + 4, WHITE);
                        int bx = lx + 16;
                        int bw = lw - 40;
                        Draw.rr(g, bx, y + 18, bw, 4, 2, 0x44FFFFFF);
                        int fw = (int) (bw * ((s.value - s.min) / range));
                        Draw.rr(g, bx, y + 18, Math.max(2, fw), 4, 2, 0xFFB48CFF);
                        Draw.rr(g, bx + fw - 3, y + 15, 7, 10, 3, WHITE);
                        if (pressEdge && pressInList && hit(pressX, pressY, bx - 4, y + 10, bw + 8, 16)) {
                            drag = s;
                            dragX = bx;
                            dragW = bw;
                            moved = true;
                        }
                        y += sh + 2;
                    }
                }
                y += 2;
            }
        }
        contentH = y + (int) scroll - ly;
        g.disableScissor();
    }
}
