package dev.plus.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Uoc luong sat thuong vu no (crystal power = 6, respawn anchor power = 5) len mot sinh vat.
 * Cong thuc theo vanilla: ban kinh = power * 2, sat thuong = (impact^2 + impact) / 2 * 7 * ban kinh + 1,
 * nhan he so do kho (chi voi nguoi choi), roi giam theo giap + do ben giap.
 * Khong tinh enchant bao ve / hieu ung thuoc, nen day la UOC LUONG (hoi cao hon thuc te neu doi thu co enchant).
 */
public final class Dmg {
    private Dmg() {}

    public static float explosion(Vec3 center, LivingEntity e, float power) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0f;
        double radius = power * 2.0;
        double dist = Math.sqrt(e.distanceToSqr(center)) / radius;
        if (dist > 1.0) return 0f;
        double impact = (1.0 - dist) * exposure(center, e);
        float dmg = (float) (int) ((impact * impact + impact) / 2.0 * 7.0 * radius + 1.0);

        if (e instanceof Player) {
            Difficulty d = mc.level.getDifficulty();
            switch (d.getId()) {
                case 0:
                    return 0f;
                case 1:
                    dmg = Math.min(dmg / 2f + 1f, dmg);
                    break;
                case 3:
                    dmg = dmg * 3f / 2f;
                    break;
                default:
                    break;
            }
        }

        double armor = e.getArmorValue();
        double toughness = e.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        float f = 2f + (float) toughness / 4f;
        float reduced = (float) Mth.clamp(armor - dmg / f, armor * 0.2, 20.0);
        dmg = dmg * (1f - reduced / 25f);
        return Math.max(0f, dmg);
    }

    /** Ti le co the nhin thay tam no: 12 tia (4 do cao x 3 diem ngang). */
    public static double exposure(Vec3 center, Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0.0;
        AABB b = e.getBoundingBox();
        double cx = (b.minX + b.maxX) / 2.0;
        double cz = (b.minZ + b.maxZ) / 2.0;
        double hx = (b.maxX - b.minX) / 2.0 * 0.8;
        double hz = (b.maxZ - b.minZ) / 2.0 * 0.8;
        double[][] offsets = {{0, 0}, {hx, hz}, {-hx, -hz}};
        int levels = 4;
        int hit = 0;
        int total = 0;
        for (int i = 0; i < levels; i++) {
            double y = Mth.lerp(i / (double) (levels - 1), b.minY + 0.05, b.maxY - 0.05);
            for (double[] o : offsets) {
                Vec3 p = new Vec3(cx + o[0], y, cz + o[1]);
                total++;
                ClipContext ctx = new ClipContext(p, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e);
                if (mc.level.clip(ctx).getType() == HitResult.Type.MISS) hit++;
            }
        }
        return hit / (double) total;
    }

    /** Sat thuong len chinh minh co chap nhan duoc khong (gioi han + khong tu sat). */
    public static boolean selfSafe(float self, float maxSelf, boolean antiSuicide) {
        Minecraft mc = Minecraft.getInstance();
        if (self > maxSelf) return false;
        return !(antiSuicide && mc.player != null
                && self >= mc.player.getHealth() + mc.player.getAbsorptionAmount() - 1f);
    }
}
