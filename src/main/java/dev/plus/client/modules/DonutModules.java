package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.Draw;
import dev.plus.client.util.Proj;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DonutModules {
    private DonutModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new StrongESP());
        l.add(new BlockESP());
        l.add(new CaveAnalyzer());
        return l;
    }

    private static Map<Block, Integer> oreColors() {
        Map<Block, Integer> m = new HashMap<>();
        m.put(Blocks.DIAMOND_ORE, 0xFF55FFFF);
        m.put(Blocks.DEEPSLATE_DIAMOND_ORE, 0xFF55FFFF);
        m.put(Blocks.ANCIENT_DEBRIS, 0xFFC08040);
        m.put(Blocks.EMERALD_ORE, 0xFF55FF55);
        m.put(Blocks.DEEPSLATE_EMERALD_ORE, 0xFF55FF55);
        m.put(Blocks.GOLD_ORE, 0xFFFFD84A);
        m.put(Blocks.DEEPSLATE_GOLD_ORE, 0xFFFFD84A);
        m.put(Blocks.SPAWNER, 0xFFFF5577);
        return m;
    }

    // ------------------------------------------------------------------ Block ESP
    public static final class BlockESP extends Module {
        private final Setting radius = num("Radius", 16, 6, 24);
        private final Map<Block, Integer> colors = oreColors();
        private final List<BlockPos> found = new ArrayList<>();
        private final List<Integer> foundCol = new ArrayList<>();
        private int t = 999;

        public BlockESP() {
            super("Block ESP", Category.DONUT);
        }

        @Override
        public void onWorldChange() {
            onDisable();
        }

        @Override
        public void onDisable() {
            found.clear();
            foundCol.clear();
            t = 999;
        }

        @Override
        public void onTick() {
            if (mc.level == null || mc.player == null) return;
            if (++t < 30) return;
            t = 0;
            found.clear();
            foundCol.clear();
            int r = radius.i();
            BlockPos c = mc.player.blockPosition();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = -r; x <= r; x++)
                for (int y = -r; y <= r; y++)
                    for (int z = -r; z <= r; z++) {
                        m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                        Integer col = colors.get(mc.level.getBlockState(m).getBlock());
                        if (col != null && found.size() < 300) {
                            found.add(m.immutable());
                            foundCol.add(col);
                        }
                    }
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            for (int i = 0; i < found.size(); i++) {
                Proj.box(g, new AABB(found.get(i)), pt, foundCol.get(i));
            }
        }
    }

    // ------------------------------------------------------------------ Cave Analyzer
    public static final class CaveAnalyzer extends Module {
        private final Setting radius = num("Radius", 12, 6, 16);
        private final Map<Block, Integer> colors = oreColors();
        private final List<BlockPos> exposed = new ArrayList<>();
        private final List<Integer> exposedCol = new ArrayList<>();
        private int caveAir;
        private int total;
        private int t = 999;

        public CaveAnalyzer() {
            super("Cave Analyzer", Category.DONUT);
        }

        @Override
        public void onWorldChange() {
            onDisable();
        }

        @Override
        public void onDisable() {
            exposed.clear();
            exposedCol.clear();
            t = 999;
        }

        @Override
        public void onTick() {
            if (mc.level == null || mc.player == null) return;
            if (++t < 40) return;
            t = 0;
            exposed.clear();
            exposedCol.clear();
            caveAir = 0;
            total = 0;
            int r = radius.i();
            BlockPos c = mc.player.blockPosition();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = -r; x <= r; x++)
                for (int y = -r; y <= r; y++)
                    for (int z = -r; z <= r; z++) {
                        m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                        total++;
                        var s = mc.level.getBlockState(m);
                        if (s.isAir()) {
                            if (!mc.level.canSeeSky(m)) caveAir++;
                            continue;
                        }
                        Integer col = colors.get(s.getBlock());
                        if (col == null || exposed.size() >= 200) continue;
                        for (Direction d : Direction.values()) {
                            if (mc.level.getBlockState(m.relative(d)).isAir()) {
                                exposed.add(m.immutable());
                                exposedCol.add(col);
                                break;
                            }
                        }
                    }
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            for (int i = 0; i < exposed.size(); i++) {
                Proj.box(g, new AABB(exposed.get(i)), pt, exposedCol.get(i));
            }
            double pct = total == 0 ? 0 : caveAir * 100.0 / total;
            String s = String.format(Locale.ROOT, "Cave: %d air (%.1f%%) | exposed: %d", caveAir, pct, exposed.size());
            Draw.rr(g, 6, 28, Draw.width(s) + 10, 14, 5, 0x88201844);
            Draw.text(g, s, 11, 31, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------ Strong ESP (tam giac hoa Eye of Ender)
    public static final class StrongESP extends Module {
        private final Map<Integer, double[]> origin = new HashMap<>();
        private final Set<Integer> done = new HashSet<>();
        private final List<double[]> lines = new ArrayList<>();
        private double estX;
        private double estZ;
        private boolean has;

        public StrongESP() {
            super("Strong ESP", Category.DONUT);
        }

        @Override
        public void onWorldChange() {
            onDisable();
        }

        @Override
        public void onDisable() {
            origin.clear();
            done.clear();
            lines.clear();
            has = false;
        }

        @Override
        public void onTick() {
            if (mc.level == null || mc.player == null) return;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e.getType() != EntityType.EYE_OF_ENDER) continue;
                int id = e.getId();
                if (done.contains(id)) continue;
                double[] o = origin.get(id);
                if (o == null) {
                    origin.put(id, new double[]{e.getX(), e.getZ()});
                    continue;
                }
                double dx = e.getX() - o[0], dz = e.getZ() - o[1];
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len >= 1.5) {
                    lines.add(new double[]{o[0], o[1], dx / len, dz / len});
                    if (lines.size() > 6) lines.remove(0);
                    done.add(id);
                    solve();
                }
            }
            if (origin.size() > 200) origin.clear();
        }

        private void solve() {
            if (lines.size() < 2) {
                has = false;
                return;
            }
            double a11 = 0, a12 = 0, a22 = 0, b1 = 0, b2 = 0;
            for (double[] l : lines) {
                double dx = l[2], dz = l[3];
                double m11 = 1 - dx * dx, m12 = -dx * dz, m22 = 1 - dz * dz;
                a11 += m11;
                a12 += m12;
                a22 += m22;
                b1 += m11 * l[0] + m12 * l[1];
                b2 += m12 * l[0] + m22 * l[1];
            }
            double det = a11 * a22 - a12 * a12;
            if (Math.abs(det) < 0.05) {
                has = false;
                return;
            }
            estX = (b1 * a22 - b2 * a12) / det;
            estZ = (a11 * b2 - a12 * b1) / det;
            has = true;
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.player == null) return;
            String s;
            if (has) {
                double d = Math.sqrt(Math.pow(estX - mc.player.getX(), 2) + Math.pow(estZ - mc.player.getZ(), 2));
                s = String.format(Locale.ROOT, "Stronghold ~ %d, %d  (%d blocks)", (int) estX, (int) estZ, (int) d);
                Proj.dot(g, new Vec3(estX, mc.player.getEyeY(), estZ), pt, 6, 0xFFFFD84A);
            } else {
                s = "Stronghold: throw eye of ender from 2 different spots (" + lines.size() + "/2)";
            }
            Draw.rr(g, 6, 28, Draw.width(s) + 10, 14, 5, 0x88201844);
            Draw.text(g, s, 11, 31, 0xFFFFFFFF);
        }
    }
}
