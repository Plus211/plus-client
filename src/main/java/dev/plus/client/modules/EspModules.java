package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.Draw;
import dev.plus.client.util.Proj;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EspModules {
    private EspModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new SkeletonESP());
        l.add(new InvisESP());
        l.add(new EntityEsp("Villager ESP", 0xFF55FF55, EntityType.VILLAGER, EntityType.ZOMBIE_VILLAGER));
        l.add(new EntityEsp("Wandering ESP", 0xFF55FFFF, EntityType.WANDERING_TRADER));
        l.add(new EntityEsp("Llama ESP", 0xFFFFD84A, EntityType.LLAMA, EntityType.TRADER_LLAMA));
        l.add(new EntityEsp("Pillager ESP", 0xFFFF5555, EntityType.PILLAGER));
        l.add(new BlockScan("Piston ESP", 0xFFFFA040, Blocks.PISTON, Blocks.STICKY_PISTON));
        l.add(new BlockScan("Beehive ESP", 0xFFFFE060, Blocks.BEEHIVE, Blocks.BEE_NEST));
        l.add(new BlockScan("Dripstone ESP", 0xFFC8A078, Blocks.POINTED_DRIPSTONE));
        l.add(new BlockScan("Amethyst ESP", 0xFFB48CFF, Blocks.BUDDING_AMETHYST));
        return l;
    }

    // ------------------------------------------------------------------ ESP theo loai thuc the
    static class EntityEsp extends Module {
        private final Set<EntityType<?>> types = new HashSet<>();
        private final int color;
        private final Setting range = num("Range", 96, 16, 256);
        private final Setting tracers = bool("Tracers", false);

        EntityEsp(String name, int color, EntityType<?>... t) {
            super(name, Category.ESP);
            this.color = color;
            types.addAll(Arrays.asList(t));
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.level == null || mc.player == null) return;
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player || !types.contains(e.getType())) continue;
                if (mc.player.distanceTo(e) > range.d()) continue;
                Vec3 off = e.getPosition(pt).subtract(e.position());
                AABB b = e.getBoundingBox().move(off);
                Proj.box(g, b, pt, color);
                if (tracers.on()) {
                    double[] s = Proj.to(b.getCenter(), pt);
                    if (s != null) Draw.line(g, w / 2.0, h, s[0], s[1], color);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Invis ESP
    public static final class InvisESP extends Module {
        private final Setting range = num("Range", 64, 8, 200);

        public InvisESP() {
            super("Invis ESP", Category.ESP);
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.level == null || mc.player == null) return;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player || !e.isInvisible()) continue;
                if (mc.player.distanceTo(e) > range.d()) continue;
                Vec3 off = e.getPosition(pt).subtract(e.position());
                Proj.box(g, e.getBoundingBox().move(off), pt, 0xFFFF6EC7);
            }
        }
    }

    // ------------------------------------------------------------------ Skeleton ESP
    public static final class SkeletonESP extends Module {
        private final Setting range = num("Range", 64, 8, 200);

        public SkeletonESP() {
            super("Skeleton ESP", Category.ESP);
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (mc.level == null || mc.player == null) return;
            for (Player p : mc.level.players()) {
                if (p.isDeadOrDying()) continue;
                if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                if (mc.player.distanceTo(p) > range.d()) continue;
                Vec3 base = p.getPosition(pt);
                double yaw = Math.toRadians(Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
                Vec3 r = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
                Vec3 head = base.add(0, 1.65, 0);
                Vec3 neck = base.add(0, 1.4, 0);
                Vec3 hip = base.add(0, 0.75, 0);
                Vec3 ls = neck.add(r.scale(0.3));
                Vec3 rs = neck.subtract(r.scale(0.3));
                Vec3 lh = ls.add(0, -0.65, 0);
                Vec3 rh = rs.add(0, -0.65, 0);
                Vec3 lhip = hip.add(r.scale(0.12));
                Vec3 rhip = hip.subtract(r.scale(0.12));
                Vec3 lf = lhip.add(0, -0.75, 0);
                Vec3 rf = rhip.add(0, -0.75, 0);
                int c = 0xFFFFFFFF;
                Proj.line3D(g, head, neck, pt, c);
                Proj.line3D(g, neck, hip, pt, c);
                Proj.line3D(g, ls, rs, pt, c);
                Proj.line3D(g, ls, lh, pt, c);
                Proj.line3D(g, rs, rh, pt, c);
                Proj.line3D(g, lhip, rhip, pt, c);
                Proj.line3D(g, lhip, lf, pt, c);
                Proj.line3D(g, rhip, rf, pt, c);
            }
        }
    }

    // ------------------------------------------------------------------ ESP theo loai block
    static class BlockScan extends Module {
        private final Set<Block> targets = new HashSet<>();
        private final int color;
        private final Setting radius = num("Radius", 12, 4, 24);
        private final List<BlockPos> found = new ArrayList<>();
        private int t = 999;

        BlockScan(String name, int color, Block... bs) {
            super(name, Category.ESP);
            this.color = color;
            targets.addAll(Arrays.asList(bs));
        }

        @Override
        public void onWorldChange() {
            onDisable();
        }

        @Override
        public void onDisable() {
            found.clear();
            t = 999;
        }

        @Override
        public void onTick() {
            if (mc.level == null || mc.player == null) return;
            if (++t < 30) return;
            t = 0;
            found.clear();
            int r = radius.i();
            BlockPos c = mc.player.blockPosition();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = -r; x <= r; x++)
                for (int y = -r; y <= r; y++)
                    for (int z = -r; z <= r; z++) {
                        m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                        if (found.size() < 300 && targets.contains(mc.level.getBlockState(m).getBlock())) {
                            found.add(m.immutable());
                        }
                    }
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            for (BlockPos p : found) Proj.box(g, new AABB(p), pt, color);
        }
    }
}
