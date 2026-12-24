package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Hooks;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.mixin.GameRendererAccessor;
import dev.plus.client.mixin.ItemInHandRendererAccessor;
import dev.plus.client.mixin.OptionInstanceAccessor;
import dev.plus.client.util.Proj;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class VisualModules {
    private VisualModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new Chams());
        l.add(new SwingHand());
        l.add(new HandView());
        l.add(new Fog());
        l.add(new JumpCircle());
        l.add(new HatCircle());
        l.add(new Fullbright());
        return l;
    }

    // ------------------------------------------------------------------ Chams (vien phat sang qua tuong)
    public static final class Chams extends Module {
        private final Setting self = bool("Self", false);

        public Chams() {
            super("Chams", Category.VISUAL);
        }

        @Override
        public void onTick() {
            if (mc.level == null) return;
            for (Player p : mc.level.players()) {
                if (p == mc.player && !self.on()) continue;
                p.setGlowingTag(true);
            }
        }

        @Override
        public void onDisable() {
            if (mc.level == null) return;
            for (Player p : mc.level.players()) p.setGlowingTag(false);
        }
    }

    // ------------------------------------------------------------------ Swing Hand
    public static final class SwingHand extends Module {
        private final Setting dur = num("Duration", 12, 1, 24);

        public SwingHand() {
            super("Swing Hand", Category.VISUAL);
        }

        @Override
        public void onEnable() {
            Hooks.swingDuration = dur.i();
        }

        @Override
        public void onTick() {
            Hooks.swingDuration = dur.i();
        }

        @Override
        public void onDisable() {
            Hooks.swingDuration = -1;
        }
    }

    // ------------------------------------------------------------------ Hand View
    public static final class HandView extends Module {
        private final Setting height = num("HandHeight", 0.7, 0.1, 1.0);

        public HandView() {
            super("Hand View", Category.VISUAL);
        }

        private ItemInHandRendererAccessor acc() {
            return (ItemInHandRendererAccessor) (Object) ((GameRendererAccessor) (Object) mc.gameRenderer).plus$getItemInHandRenderer();
        }

        @Override
        public void onTick() {
            if (mc.player == null) return;
            ItemInHandRendererAccessor a = acc();
            // Chi giu chieu cao khi vat pham dang hien thi trung voi vat pham dang cam.
            // Khi doi vat pham, de game tu chay hieu ung doi tay (neu khong se bi ket hinh cu).
            if (!net.minecraft.world.item.ItemStack.isSameItem(a.plus$getMainHandItem(), mc.player.getMainHandItem())) return;
            float h = height.f();
            a.plus$setMainHandHeight(h);
            a.plus$setOMainHandHeight(h);
        }
    }

    // ------------------------------------------------------------------ Fog (lop phu mau)
    public static final class Fog extends Module {
        private final Setting density = num("Density", 25, 0, 80);
        private final Setting r = num("Red", 170, 0, 255);
        private final Setting gr = num("Green", 150, 0, 255);
        private final Setting b = num("Blue", 255, 0, 255);

        public Fog() {
            super("Fog", Category.VISUAL);
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            int a = (int) (density.d() / 100.0 * 255);
            int col = ((a & 0xFF) << 24) | (r.i() << 16) | (gr.i() << 8) | b.i();
            g.fill(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), col);
        }
    }

    // ------------------------------------------------------------------ Jump Circle
    public static final class JumpCircle extends Module {
        private static final class Ring {
            final Vec3 pos;
            int age;

            Ring(Vec3 p) {
                pos = p;
            }
        }

        private final Setting maxRadius = num("Radius", 1.8, 0.5, 4);
        private final List<Ring> rings = new ArrayList<>();
        private boolean wasGround = true;

        public JumpCircle() {
            super("Jump Circle", Category.VISUAL);
        }

        @Override
        public void onDisable() {
            rings.clear();
        }

        @Override
        public void onWorldChange() {
            rings.clear();
            wasGround = true;
        }

        @Override
        public void onTick() {
            if (mc.player == null) return;
            boolean og = mc.player.onGround();
            if (wasGround && !og && mc.player.getDeltaMovement().y > 0.1) rings.add(new Ring(mc.player.position()));
            wasGround = og;
            for (Iterator<Ring> it = rings.iterator(); it.hasNext(); ) {
                Ring r = it.next();
                if (++r.age >= 20) it.remove();
            }
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            for (Ring r : rings) {
                float a = (r.age + pt) / 20f;
                double rad = 0.3 + a * maxRadius.d();
                int alpha = (int) (210 * (1 - a));
                if (alpha < 8) continue;
                int col = ((alpha & 0xFF) << 24) | 0xB48CFF;
                for (int i = 0; i < 28; i++) {
                    double ang = i * Math.PI * 2 / 28;
                    Proj.dot(g, r.pos.add(Math.cos(ang) * rad, 0.05, Math.sin(ang) * rad), pt, 2, col);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Hat Circle
    public static final class HatCircle extends Module {
        private final Setting radius = num("Radius", 0.4, 0.2, 1.0);
        private final Setting self = bool("Self", true);

        public HatCircle() {
            super("Hat Circle", Category.VISUAL);
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.level == null || mc.player == null) return;
            double spin = (mc.level.getGameTime() + pt) * 0.12;
            for (Player p : mc.level.players()) {
                if (p == mc.player && (!self.on() || mc.options.getCameraType().isFirstPerson())) continue;
                if (p.isDeadOrDying() || mc.player.distanceTo(p) > 48) continue;
                Vec3 c = p.getPosition(pt).add(0, p.getBbHeight() + 0.25, 0);
                for (int i = 0; i < 18; i++) {
                    double ang = spin + i * Math.PI * 2 / 18;
                    Proj.dot(g, c.add(Math.cos(ang) * radius.d(), 0, Math.sin(ang) * radius.d()), pt, 2, 0xFFD8C8FF);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Fullbright (kieu gamma, khong phai night vision)
    public static final class Fullbright extends Module {
        private final Setting gamma = num("Gamma", 12, 2, 15);
        private Double old;

        public Fullbright() {
            super("Fullbright", Category.VISUAL);
        }

        private void apply(double v) {
            ((OptionInstanceAccessor) (Object) mc.options.gamma()).plus$setValue(v);
        }

        @Override
        public void onEnable() {
            old = mc.options.gamma().get();
            apply(gamma.d());
        }

        @Override
        public void onTick() {
            apply(gamma.d());
        }

        @Override
        public void onDisable() {
            apply(old == null ? 0.5 : old);
            old = null;
        }
    }
}
