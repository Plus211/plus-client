package dev.plus.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Chieu diem the gioi len man hinh (tu tinh, khong dung shader/pipeline nen on dinh giua cac ban). */
public final class Proj {
    private Proj() {}

    public static double[] to(Vec3 p, float pt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer pl = mc.player;
        if (pl == null) return null;
        Vec3 eye = pl.getEyePosition(pt);
        double yaw = Math.toRadians(pl.getViewYRot(pt));
        double pitch = Math.toRadians(pl.getViewXRot(pt));
        double cp = Math.cos(pitch), sp = Math.sin(pitch), cy = Math.cos(yaw), sy = Math.sin(yaw);
        double fx = -sy * cp, fy = -sp, fz = cy * cp;
        double rx = -cy, ry = 0, rz = -sy;
        double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
        double dx = p.x - eye.x, dy = p.y - eye.y, dz = p.z - eye.z;
        double z = dx * fx + dy * fy + dz * fz;
        if (z < 0.05) return null;
        double x = dx * rx + dy * ry + dz * rz;
        double y = dx * ux + dy * uy + dz * uz;
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        double t = Math.tan(Math.toRadians((double) mc.options.fov().get()) / 2.0);
        double sx = w / 2.0 * (1 + (x / z) / (t * w / (double) h));
        double sy2 = h / 2.0 * (1 - (y / z) / t);
        return new double[]{sx, sy2, z};
    }

    public static void box(GuiGraphics g, AABB b, float pt, int color) {
        double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
        for (int i = 0; i < 8; i++) {
            Vec3 c = new Vec3((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY, (i & 4) == 0 ? b.minZ : b.maxZ);
            double[] s = to(c, pt);
            if (s == null) return;
            minX = Math.min(minX, s[0]);
            maxX = Math.max(maxX, s[0]);
            minY = Math.min(minY, s[1]);
            maxY = Math.max(maxY, s[1]);
        }
        if (maxX - minX > 2000 || maxY - minY > 2000) return;
        Draw.outline(g, (int) minX, (int) minY, (int) maxX + 1, (int) maxY + 1, color);
    }

    public static void dot(GuiGraphics g, Vec3 p, float pt, int size, int color) {
        double[] s = to(p, pt);
        if (s == null) return;
        int x = (int) s[0], y = (int) s[1];
        g.fill(x - size / 2, y - size / 2, x + (size + 1) / 2, y + (size + 1) / 2, color);
    }

    public static void line3D(GuiGraphics g, Vec3 a, Vec3 b, float pt, int color) {
        double[] s1 = to(a, pt);
        double[] s2 = to(b, pt);
        if (s1 == null || s2 == null) return;
        Draw.line(g, s1[0], s1[1], s2[0], s2[1], color);
    }
}
