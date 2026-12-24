package dev.plus.client.modules;

import dev.plus.client.PlusClient;
import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HudModules {
    private HudModules() {}

    /** Khung HUD co the dat vi tri bang X/Y (%) trong cai dat. */
    abstract static class Hud extends Module {
        final Setting x;
        final Setting y;

        Hud(String name, int dx, int dy) {
            super(name, Category.HUD);
            x = num("X", dx, 0, 100);
            y = num("Y", dy, 0, 100);
        }

        abstract List<String> lines();

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.player == null || mc.level == null) return;
            List<String> ls = lines();
            if (ls == null || ls.isEmpty()) return;
            int w = 0;
            for (String s : ls) w = Math.max(w, Draw.width(s));
            w += 10;
            int h = ls.size() * 11 + 4;
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            int px = (int) ((sw - w) * x.d() / 100.0);
            int py = (int) ((sh - h) * y.d() / 100.0);
            Draw.rr(g, px, py, w, h, 5, 0x99221844);
            int ty = py + 3;
            for (String s : ls) {
                Draw.text(g, s, px + 5, ty, 0xFFFFFFFF);
                ty += 11;
            }
        }
    }

    private static String armorLine(String label, ItemStack s) {
        if (s.isEmpty()) return label + ": -";
        int max = s.getMaxDamage();
        if (max <= 0) return label + ": ok";
        int pct = (int) (100.0 * (max - s.getDamageValue()) / max);
        return label + ": " + pct + "%";
    }

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();

        l.add(new Hud("FPS", 1, 12) {
            @Override
            List<String> lines() {
                return List.of("FPS: " + PlusClient.fps());
            }
        });

        l.add(new Hud("Ping", 1, 18) {
            @Override
            List<String> lines() {
                var c = mc.getConnection();
                if (c == null) return List.of("Ping: ?");
                var info = c.getPlayerInfo(mc.player.getUUID());
                return List.of("Ping: " + (info == null ? "?" : info.getLatency() + " ms"));
            }
        });

        l.add(new Hud("CPS", 1, 24) {
            private final ArrayDeque<Long> left = new ArrayDeque<>();
            private final ArrayDeque<Long> right = new ArrayDeque<>();
            private boolean pl;
            private boolean pr;

            @Override
            public void onWorldChange() {
                left.clear();
                right.clear();
                pl = false;
                pr = false;
            }

            @Override
            public void onTick() {
                long n = System.currentTimeMillis();
                boolean a = mc.options.keyAttack.isDown();
                boolean b = mc.options.keyUse.isDown();
                if (a && !pl) left.add(n);
                if (b && !pr) right.add(n);
                pl = a;
                pr = b;
                while (!left.isEmpty() && n - left.peekFirst() > 1000) left.pollFirst();
                while (!right.isEmpty() && n - right.peekFirst() > 1000) right.pollFirst();
            }

            @Override
            List<String> lines() {
                return List.of("CPS: " + left.size() + " | " + right.size());
            }
        });

        l.add(new Hud("Coordinates", 1, 94) {
            @Override
            List<String> lines() {
                return List.of(String.format(Locale.ROOT, "XYZ: %d / %d / %d", (int) Math.floor(mc.player.getX()),
                        (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ())));
            }
        });

        l.add(new Hud("Direction HUD", 50, 1) {
            @Override
            List<String> lines() {
                return List.of("Huong: " + mc.player.getDirection().toString());
            }
        });

        l.add(new Hud("Armor HUD", 99, 50) {
            @Override
            List<String> lines() {
                return List.of(
                        armorLine("Mu", mc.player.getItemBySlot(EquipmentSlot.HEAD)),
                        armorLine("Ao", mc.player.getItemBySlot(EquipmentSlot.CHEST)),
                        armorLine("Quan", mc.player.getItemBySlot(EquipmentSlot.LEGS)),
                        armorLine("Giay", mc.player.getItemBySlot(EquipmentSlot.FEET)));
            }
        });

        l.add(new Hud("Potion HUD", 1, 40) {
            @Override
            List<String> lines() {
                List<String> out = new ArrayList<>();
                for (MobEffectInstance e : mc.player.getActiveEffects()) {
                    String n = e.getEffect().value().getDisplayName().getString();
                    int d = e.getDuration();
                    String t = d < 0 ? "inf" : String.format(Locale.ROOT, "%d:%02d", d / 1200, (d / 20) % 60);
                    out.add(n + " " + (e.getAmplifier() + 1) + " (" + t + ")");
                }
                return out;
            }
        });

        l.add(new Hud("Keystrokes", 1, 60) {
            @Override
            List<String> lines() {
                var o = mc.options;
                return List.of(
                        (o.keyUp.isDown() ? "[W]" : " W "),
                        (o.keyLeft.isDown() ? "[A]" : " A ") + (o.keyDown.isDown() ? "[S]" : " S ")
                                + (o.keyRight.isDown() ? "[D]" : " D "),
                        (o.keyJump.isDown() ? "[SPACE]" : " SPACE "));
            }
        });

        l.add(new Hud("Session Info", 99, 96) {
            private final long start = System.currentTimeMillis();
            private int deaths;
            private boolean dead;

            @Override
            public void onWorldChange() {
                dead = false;
            }

            @Override
            public void onTick() {
                boolean d = mc.player.isDeadOrDying();
                if (d && !dead) deaths++;
                dead = d;
            }

            @Override
            List<String> lines() {
                long s = (System.currentTimeMillis() - start) / 1000;
                return List.of(String.format(Locale.ROOT, "Choi: %d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60),
                        "Chet: " + deaths);
            }
        });

        l.add(new Hud("Combo Counter", 50, 62) {
            private int combo;
            private long last;

            @Override
            public void onWorldChange() {
                combo = 0;
            }

            @Override
            public void onAttack(Entity target) {
                combo++;
                last = System.currentTimeMillis();
            }

            @Override
            public void onTick() {
                if (mc.player.hurtTime == 9) combo = 0;
                if (combo > 0 && System.currentTimeMillis() - last > 3000) combo = 0;
            }

            @Override
            List<String> lines() {
                return combo > 0 ? List.of("Combo: " + combo) : List.of();
            }
        });

        l.add(new Hud("Target HUD", 50, 74) {
            private LivingEntity last;
            private long seen;

            @Override
            public void onWorldChange() {
                last = null;
            }

            @Override
            public void onTick() {
                if (mc.crosshairPickEntity instanceof LivingEntity le) {
                    last = le;
                    seen = System.currentTimeMillis();
                }
            }

            @Override
            List<String> lines() {
                if (last == null || last.isRemoved() || System.currentTimeMillis() - seen > 2500) return List.of();
                return List.of(last.getName().getString(),
                        String.format(Locale.ROOT, "HP: %.1f / %.1f", last.getHealth(), last.getMaxHealth()),
                        "Armor: " + last.getArmorValue(),
                        String.format(Locale.ROOT, "Dist: %.1f", mc.player.distanceTo(last)));
            }
        });

        l.add(new Hud("Biome Display", 1, 88) {
            @Override
            List<String> lines() {
                String n = mc.level.getBiome(mc.player.blockPosition()).getRegisteredName();
                return List.of("Biome: " + n.replace("minecraft:", "").replace('_', ' '));
            }
        });

        l.add(new Hud("World Time", 99, 90) {
            @Override
            List<String> lines() {
                long t = mc.level.getDayTime() % 24000L;
                int h = (int) ((t / 1000 + 6) % 24);
                int m = (int) ((t % 1000) * 60 / 1000);
                return List.of(String.format(Locale.ROOT, "Gio: %02d:%02d", h, m));
            }
        });

        l.add(new Hud("Weather HUD", 99, 84) {
            @Override
            List<String> lines() {
                String w = mc.level.isThundering() ? "Giong bao" : (mc.level.isRaining() ? "Mua" : "Troi quang");
                return List.of("Thoi tiet: " + w);
            }
        });

        l.add(new Hud("Block Info", 50, 12) {
            @Override
            List<String> lines() {
                if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) return List.of();
                var p = br.getBlockPos();
                return List.of(mc.level.getBlockState(p).getBlock().getName().getString(),
                        p.getX() + ", " + p.getY() + ", " + p.getZ());
            }
        });

        return l;
    }
}
