package dev.plus.client.gui;

import dev.plus.client.PlusClient;
import dev.plus.client.core.Category;
import dev.plus.client.core.Config;
import dev.plus.client.core.Hooks;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.Draw;
import dev.plus.client.util.Keys;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ClickGUI neon tim. Toan bo input dung su kien cua Minecraft 1.21.11
 * (mouseClicked/mouseReleased/mouseDragged/mouseScrolled/keyPressed/charTyped),
 * khong doc trang thai chuot/phim truc tiep tu GLFW.
 *
 * Moi khung hinh, render() ve giao dien va ghi lai cac "vung bam" (Region) cua khung do;
 * cac su kien chuot dung lai danh sach vung nay de biet nguoi dung bam vao dau.
 */
public class ClickGui extends Screen {
    private static final int PURPLE = 0xFF7C4DFF;
    private static final int LILAC = 0xFFB48CFF;
    private static final int PANEL = 0xF0120A22;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFB8A9E8;

    private static final int TAG_NONE = 0;
    private static final int TAG_SEARCH = 1;
    private static final int TAG_BIND = 2;

    /** Vung bam duoc ghi lai trong render(). */
    private static final class Region {
        final int x, y, w, h, clipTop, clipBottom, tag;
        final Runnable action;
        final Setting slider;
        final int barX, barW;

        Region(int x, int y, int w, int h, int clipTop, int clipBottom, int tag, Runnable action,
               Setting slider, int barX, int barW) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.clipTop = clipTop;
            this.clipBottom = clipBottom;
            this.tag = tag;
            this.action = action;
            this.slider = slider;
            this.barX = barX;
            this.barW = barW;
        }

        boolean contains(int px, int py) {
            return px >= x && px < x + w && py >= Math.max(y, clipTop) && py < Math.min(y + h, clipBottom);
        }
    }

    private final List<Region> regions = new ArrayList<>();
    private int clipTop;
    private int clipBottom;

    private int catIndex = Config.guiCat;
    private Module selected;
    private String query = "";
    private boolean searchFocus;
    private boolean listening;
    private final long openedAt = System.currentTimeMillis();
    private int keysSeen;
    private boolean keyWarned;

    private double scrollList;
    private double scrollSet;
    private int listContent;
    private int setContent;

    // viewport (cap nhat moi khung hinh)
    private int listVX, listVW, setVX, setVW, viewTop, viewBottom;

    // trang thai chuot
    private boolean down;
    private boolean moved;
    private Region dragRegion;
    private int pressX;
    private int pressY;
    private int lastY;
    private int scrollTarget; // 0 = khong cuon, 1 = danh sach, 2 = bang cai dat

    public ClickGui() {
        super(Component.literal("Plus Client"));
        Module last = lookup(Config.guiModule);
        if (last != null) {
            selected = last;
            catIndex = last.category.ordinal();
        }
    }

    private static Module lookup(String name) {
        if (name == null || name.isEmpty() || PlusClient.modules == null) return null;
        for (Module m : PlusClient.modules.all) if (m.name.equals(name)) return m;
        return null;
    }

    @Override
    public void removed() {
        Config.guiCat = catIndex;
        Config.guiModule = selected == null ? "" : selected.name;
        Config.save(PlusClient.modules);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =====================================================================
    //  INPUT (su kien Minecraft 1.21.11)
    // =====================================================================

    private Region regionAt(int px, int py) {
        for (int i = regions.size() - 1; i >= 0; i--) {
            Region r = regions.get(i);
            if (r.contains(px, py)) return r;
        }
        return null;
    }

    private boolean inList(int px, int py) {
        return px >= listVX && px < listVX + listVW && py >= viewTop && py < viewBottom;
    }

    private boolean inSet(int px, int py) {
        return px >= setVX && px < setVX + setVW && py >= viewTop && py < viewBottom;
    }

    private void applySlider(Region r, double mouseX) {
        Setting s = r.slider;
        double range = s.max - s.min;
        if (range <= 0 || r.barW <= 0) return;
        double f = Math.max(0, Math.min(1, (mouseX - r.barX) / (double) r.barW));
        double v = s.min + f * range;
        double step = range >= 20 ? 1 : (range >= 5 ? 0.1 : 0.01);
        s.value = Math.max(s.min, Math.min(s.max, Math.round(v / step) * step));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        int mx = (int) event.x();
        int my = (int) event.y();
        down = true;
        moved = false;
        pressX = mx;
        pressY = my;
        lastY = my;
        dragRegion = null;
        scrollTarget = inList(mx, my) ? 1 : (inSet(mx, my) ? 2 : 0);
        Region r = regionAt(mx, my);
        if (r != null && r.slider != null) {
            // bam vao slider: bat dau keo slider, khong cuon danh sach
            dragRegion = r;
            moved = true;
            scrollTarget = 0;
            applySlider(r, event.x());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() != 0 || !down) return super.mouseDragged(event, dragX, dragY);
        if (dragRegion != null) {
            applySlider(dragRegion, event.x());
            return true;
        }
        int my = (int) event.y();
        if (!moved && Math.abs(my - pressY) > 5) moved = true;
        if (moved) {
            if (scrollTarget == 1) scrollList -= (my - lastY);
            else if (scrollTarget == 2) scrollSet -= (my - lastY);
        }
        lastY = my;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != 0) return super.mouseReleased(event);
        boolean click = down && !moved && dragRegion == null;
        down = false;
        dragRegion = null;
        if (click) onClick(pressX, pressY);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inSet((int) mouseX, (int) mouseY)) scrollSet -= scrollY * 16;
        else scrollList -= scrollY * 16;
        return true;
    }

    private void onClick(int mx, int my) {
        Region r = regionAt(mx, my);
        if (r == null || r.tag != TAG_SEARCH) searchFocus = false;
        if (r == null || r.tag != TAG_BIND) listening = false;
        if (r != null && r.action != null) r.action.run();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        // Mixin phim chay o cuoi keyPress nen sau phim thu 2 trong GUI bo dem phai > 0; neu van 0 la mixin chua ap dung
        keysSeen++;
        if (keysSeen >= 2 && Hooks.keyCalls == 0 && !keyWarned) {
            keyWarned = true;
            PlusClient.toast("Mixin phim chua duoc ap dung: RShift va phim tat khi dang choi co the khong chay");
        }
        if (listening && selected != null) {
            if (k == GLFW.GLFW_KEY_ESCAPE) {
                listening = false;
            } else if (k == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                PlusClient.toast("RShift dung de mo/dong GUI, hay chon phim khac");
            } else {
                selected.bind = (k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_BACKSPACE) ? 0 : k;
                listening = false;
            }
            return true;
        }
        if (k == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            // bo qua lan bam RShift vua dung de mo GUI
            if (System.currentTimeMillis() - openedAt > 250) this.onClose();
            return true;
        }
        if (searchFocus) {
            if (k == GLFW.GLFW_KEY_BACKSPACE) {
                if (!query.isEmpty()) {
                    query = query.substring(0, query.length() - 1);
                    selected = null;
                    scrollList = 0;
                }
                return true;
            }
            if (k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) {
                searchFocus = false;
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (searchFocus && !listening) {
            int cp = event.codepoint();
            if (cp >= 32 && cp != 127 && query.length() < 24) {
                query += new String(Character.toChars(cp));
                selected = null;
                scrollList = 0;
            }
            return true;
        }
        return super.charTyped(event);
    }

    // =====================================================================
    //  VE GIAO DIEN
    // =====================================================================

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24) & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24) & 255;
        int r = (int) (ar + (br - ar) * t), g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t), al = (int) (aa + (ba - aa) * t);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }

    private static String fit(String s, int maxW) {
        if (Draw.width(s) <= maxW) return s;
        while (s.length() > 1 && Draw.width(s + "..") > maxW) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void crown(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 3, y + 7, LILAC);
        g.fill(x + 8, y - 2, x + 11, y + 7, LILAC);
        g.fill(x + 16, y, x + 19, y + 7, LILAC);
        g.fill(x, y + 7, x + 19, y + 12, PURPLE);
        g.fill(x + 8, y + 8, x + 11, y + 11, WHITE);
    }

    private void pill(GuiGraphics g, int x, int y, float t) {
        Draw.rr(g, x, y, 26, 12, 6, lerpColor(0x66FFFFFF, LILAC, t));
        int kx = x + 2 + (int) (14 * t);
        Draw.rr(g, kx, y + 2, 8, 8, 4, lerpColor(WHITE, PURPLE, t));
    }

    private void add(int x, int y, int w, int h, int tag, Runnable action) {
        regions.add(new Region(x, y, w, h, clipTop, clipBottom, tag, action, null, 0, 0));
    }

    private void addSlider(int x, int y, int w, int h, Setting s, int barX, int barW) {
        regions.add(new Region(x, y, w, h, clipTop, clipBottom, TAG_NONE, null, s, barX, barW));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        int w = this.width;
        int h = this.height;
        int pw = Math.min(w - 8, 480);
        int ph = Math.min(h - 8, 280);
        int px = (w - pw) / 2;
        int py = (h - ph) / 2;
        int sbW = 82;
        int bodyX = px + sbW + 10;
        int bodyW = pw - sbW - 16;
        int listW = (int) (bodyW * 0.5);
        int setX = bodyX + listW + 6;
        int setW = bodyW - listW - 6;
        int topY = py + 8;
        int colY = py + 32;
        int colH = ph - 32 - 22;
        int viewY = colY + 20;
        int viewH = colH - 22;

        listVX = bodyX;
        listVW = listW;
        setVX = setX;
        setVW = setW;
        viewTop = viewY;
        viewBottom = viewY + viewH;

        regions.clear();
        clipTop = 0;
        clipBottom = h;

        scrollList = clamp(scrollList, 0, Math.max(0, listContent - viewH));
        scrollSet = clamp(scrollSet, 0, Math.max(0, setContent - viewH));

        // ---------------- nen + khung
        g.fill(0, 0, w, h, 0xAA06030F);
        for (int i = 4; i >= 1; i--) {
            int a = 0x16 * (5 - i);
            Draw.rr(g, px - i, py - i, pw + 2 * i, ph + 2 * i, 12 + i, (a << 24) | 0x8A5CFF);
        }
        Draw.glass(g, px, py, pw, ph, 12, PANEL, PURPLE);
        Draw.rr(g, px + 4, py + 4, sbW, ph - 8, 10, 0x55000000);

        crown(g, px + 10, py + 12);
        Draw.text(g, "PLUS", px + 34, py + 9, LILAC);
        Draw.text(g, "CLIENT", px + 34, py + 20, WHITE);

        // ---------------- danh muc
        Category[] cats = Category.values();
        catIndex = Math.max(0, Math.min(cats.length - 1, catIndex));
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (int i = 0; i < cats.length; i++) {
            final int idx = i;
            int y = py + 46 + i * 22;
            boolean sel = i == catIndex && q.isEmpty();
            if (sel) Draw.rr(g, px + 8, y, sbW - 8, 19, 8, PURPLE);
            Draw.text(g, cats[i].label, px + 16, y + 6, sel ? WHITE : GREY);
            String cnt = String.valueOf(PlusClient.modules.of(cats[i]).size());
            Draw.text(g, cnt, px + sbW - 8 - Draw.width(cnt), y + 6, sel ? WHITE : 0xFF7F72A8);
            add(px + 8, y, sbW - 8, 19, TAG_NONE, () -> {
                catIndex = idx;
                query = "";
                selected = null;
                scrollList = 0;
                scrollSet = 0;
            });
        }

        // ---------------- o tim kiem
        int sx = bodyX;
        int sw = bodyW - 50;
        Draw.rr(g, sx, topY, sw, 18, 8, searchFocus ? LILAC : 0xFF4A3590);
        Draw.rr(g, sx + 1, topY + 1, sw - 2, 16, 7, 0xFF0E0719);
        String shown;
        int shownColor;
        if (query.isEmpty() && !searchFocus) {
            shown = "Search modules...";
            shownColor = 0xFF7F72A8;
        } else {
            boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
            shown = query + (searchFocus && caret ? "_" : "");
            shownColor = WHITE;
        }
        Draw.text(g, fit(shown, sw - 12), sx + 7, topY + 5, shownColor);
        add(sx, topY, sw, 18, TAG_SEARCH, () -> {
            searchFocus = true;
            listening = false;
        });

        // ---------------- nut dong
        int cx = px + pw - 30;
        Draw.rr(g, cx, topY, 22, 18, 7, 0xFF2A1A55);
        Draw.text(g, "x", cx + 8, topY + 5, WHITE);
        add(cx, topY, 22, 18, TAG_NONE, this::onClose);

        // ---------------- danh sach module
        List<Module> mods;
        if (q.isEmpty()) {
            mods = PlusClient.modules.of(cats[catIndex]);
        } else {
            mods = new ArrayList<>();
            for (Module m : PlusClient.modules.all) {
                if (m.name.toLowerCase(Locale.ROOT).contains(q)) mods.add(m);
            }
        }
        if (selected == null || !mods.contains(selected)) selected = mods.isEmpty() ? null : mods.get(0);

        Draw.rr(g, bodyX, colY, listW, colH, 8, 0x44000000);
        Draw.text(g, q.isEmpty() ? cats[catIndex].label : "Ket qua", bodyX + 8, colY + 6, WHITE);
        String cntTxt = mods.size() + " modules";
        Draw.text(g, cntTxt, bodyX + listW - 8 - Draw.width(cntTxt), colY + 6, GREY);

        g.enableScissor(bodyX, viewY, bodyX + listW, viewY + viewH);
        clipTop = viewY;
        clipBottom = viewY + viewH;
        int y = viewY - (int) scrollList;
        int rowH = 28;
        for (Module m : mods) {
            m.anim += ((m.enabled ? 1f : 0f) - m.anim) * 0.35f;
            if (y + rowH > viewY && y < viewY + viewH) {
                boolean sel = m == selected;
                Draw.rr(g, bodyX + 4, y, listW - 8, rowH, 7, sel ? 0xFF2B1B58 : 0xFF181029);
                if (sel) Draw.outline(g, bodyX + 4, y, bodyX + listW - 4, y + rowH, 0x887C4DFF);
                Draw.text(g, fit(m.name, listW - 62), bodyX + 12, y + 4, WHITE);
                Draw.text(g, fit(m.desc, listW - 62), bodyX + 12, y + 16, GREY);
                pill(g, bodyX + listW - 38, y + 8, m.anim);
                add(bodyX + 4, y, listW - 8, rowH, TAG_NONE, () -> {
                    selected = m;
                    scrollSet = 0;
                });
                add(bodyX + listW - 46, y, 42, rowH, TAG_NONE, m::toggle);
            }
            y += rowH + 3;
        }
        listContent = y + (int) scrollList - viewY;
        clipTop = 0;
        clipBottom = h;
        g.disableScissor();

        // ---------------- bang cai dat
        Draw.rr(g, setX, colY, setW, colH, 8, 0x44000000);
        if (selected != null) {
            Module m = selected;
            Draw.text(g, fit(m.name + " Settings", setW - 16), setX + 8, colY + 6, WHITE);
            g.enableScissor(setX, viewY, setX + setW, viewY + viewH);
            clipTop = viewY;
            clipBottom = viewY + viewH;
            int sy = viewY - (int) scrollSet;
            int rx = setX + 4;
            int rw = setW - 8;

            // dong phim tat
            if (sy + 22 > viewY && sy < viewY + viewH) {
                Draw.rr(g, rx, sy, rw, 20, 6, 0xFF181029);
                Draw.text(g, "Bind", rx + 8, sy + 6, GREY);
                String bn = listening ? "Bam phim..." : Keys.name(m.bind);
                int bw = Draw.width(bn) + 12;
                Draw.rr(g, rx + rw - bw - 4, sy + 3, bw, 14, 6, listening ? PURPLE : 0xFF2B1B58);
                Draw.text(g, bn, rx + rw - bw + 2, sy + 6, WHITE);
                add(rx, sy, rw, 20, TAG_BIND, () -> listening = !listening);
            }
            sy += 23;

            for (Setting s : m.settings) {
                if (s.isMode()) {
                    if (sy + 20 > viewY && sy < viewY + viewH) {
                        Draw.rr(g, rx, sy, rw, 20, 6, 0xFF181029);
                        Draw.text(g, s.name, rx + 8, sy + 6, GREY);
                        String mn = s.modeName();
                        int bw = Draw.width(mn) + 12;
                        Draw.rr(g, rx + rw - bw - 4, sy + 3, bw, 14, 6, 0xFF2B1B58);
                        Draw.text(g, mn, rx + rw - bw + 2, sy + 6, WHITE);
                        add(rx, sy, rw, 20, TAG_NONE, () -> s.value = (s.i() + 1) % s.modes.length);
                    }
                    sy += 23;
                } else if (s.bool) {
                    if (sy + 20 > viewY && sy < viewY + viewH) {
                        Draw.rr(g, rx, sy, rw, 20, 6, 0xFF181029);
                        Draw.text(g, s.name, rx + 8, sy + 6, GREY);
                        pill(g, rx + rw - 32, sy + 4, s.on() ? 1f : 0f);
                        add(rx, sy, rw, 20, TAG_NONE, () -> s.value = s.on() ? 0 : 1);
                    }
                    sy += 23;
                } else {
                    if (sy + 28 > viewY && sy < viewY + viewH) {
                        Draw.rr(g, rx, sy, rw, 28, 6, 0xFF181029);
                        Draw.text(g, s.name, rx + 8, sy + 4, GREY);
                        double range = Math.max(1e-9, s.max - s.min);
                        String val = range >= 20 ? String.valueOf((int) Math.round(s.value))
                                : String.format(Locale.ROOT, "%.2f", s.value);
                        Draw.text(g, val, rx + rw - 8 - Draw.width(val), sy + 4, WHITE);
                        int bx = rx + 8;
                        int bw = rw - 16;
                        Draw.rr(g, bx, sy + 18, bw, 4, 2, 0x44FFFFFF);
                        int fw = (int) (bw * clamp((s.value - s.min) / range, 0, 1));
                        Draw.rr(g, bx, sy + 18, Math.max(2, fw), 4, 2, LILAC);
                        Draw.rr(g, bx + fw - 3, sy + 15, 7, 10, 3, WHITE);
                        addSlider(bx - 4, sy + 10, bw + 8, 16, s, bx, bw);
                    }
                    sy += 31;
                }
            }
            // dat lai cai dat mac dinh (khong dong vao phim tat)
            if (sy + 22 > viewY && sy < viewY + viewH) {
                Draw.rr(g, rx, sy, rw, 20, 6, 0xFF2A1A55);
                String rs = "Dat lai mac dinh";
                Draw.text(g, rs, rx + (rw - Draw.width(rs)) / 2, sy + 6, WHITE);
                add(rx, sy, rw, 20, TAG_NONE, m::resetSettings);
            }
            sy += 23;
            setContent = sy + (int) scrollSet - viewY;
            clipTop = 0;
            clipBottom = h;
            g.disableScissor();
        } else {
            Draw.text(g, "Chon mot module", setX + 8, colY + 6, GREY);
        }

        // ---------------- thanh trang thai
        int on = 0;
        for (Module m : PlusClient.modules.all) if (m.enabled) on++;
        Draw.text(g, "Status: Ready  |  FPS: " + PlusClient.fps() + "  |  " + on + " dang bat  |  RShift: dong/mo",
                bodyX, py + ph - 15, GREY);
    }
}
