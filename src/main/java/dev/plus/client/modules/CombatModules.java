package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Hooks;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.mixin.AbstractContainerScreenAccessor;
import dev.plus.client.util.Dbg;
import dev.plus.client.util.Dmg;
import dev.plus.client.util.U;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CombatModules {
    private CombatModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new KillAura());
        l.add(new AnchorAura());
        l.add(new AnchorMacro());
        l.add(new CrystalAura());
        l.add(new CrystalMacro());
        l.add(new Hitbox());
        l.add(new WTap());
        l.add(new STap());
        l.add(new TriggerBot());
        l.add(new JumpReset());
        l.add(new HoverTotem());
        l.add(new DoubleTotem());
        l.add(new InvTotem());
        return l;
    }

    // ------------------------------------------------------------------ KillAura
    public static final class KillAura extends Module {
        private final Setting range = num("Range", 3.0, 2, 6);
        private final Setting cd = num("Cooldown", 0.92, 0.3, 1);
        private final Setting rotate = bool("Rotate", true);
        private final Setting mobs = bool("Mobs", false);

        public KillAura() {
            super("KillAura", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (!U.cooldown(cd.f())) return;
            Entity best = null;
            double bd = 1e9;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player || !(e instanceof LivingEntity le) || le.isDeadOrDying()) continue;
                boolean ok = e instanceof Player p ? !p.isSpectator() : (mobs.on() && e instanceof Monster);
                if (!ok) continue;
                double d = mc.player.distanceTo(e);
                if (d > range.d() || d >= bd) continue;
                bd = d;
                best = e;
            }
            if (best == null) return;
            if (rotate.on()) U.face(best.getBoundingBox().getCenter());
            U.attack(best);
        }
    }

    // ------------------------------------------------------------------ Anchor Aura
    /**
     * Doc trang thai THAT cua anchor moi chu ky (khong dem buoc): chua co -> dat; CHARGE = 0 -> nap glowstone;
     * CHARGE > 0 -> kiem tra sat thuong roi no. Co timeout, dem that bai, tu bo qua Nether, reset khi doi the gioi.
     */
    public static final class AnchorAura extends Module {
        private final Setting range = num("Range", 6, 3, 10);
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting minTarget = num("MinTargetDamage", 6, 1, 20);
        private final Setting maxSelf = num("MaxSelfDamage", 8, 0, 20);
        private final Setting antiSuicide = bool("AntiSuicide", true);
        private final Setting timeout = num("Timeout", 60, 20, 200);
        private final Setting rotate = bool("Rotate", false);
        private final Setting switchBack = bool("SwitchBack", true);
        private final Setting debug = bool("Debug", false);

        private static final class Cand {
            final BlockPos pos;
            final BlockPos base;
            final Direction face;

            Cand(BlockPos pos, BlockPos base, Direction face) {
                this.pos = pos;
                this.base = base;
                this.face = face;
            }
        }

        private final Dbg dbg = new Dbg("AnchorAura");
        private final Map<BlockPos, Long> blacklist = new HashMap<>();
        private Player target;
        private BlockPos anchor;
        private boolean exploded;
        private int age;
        private int failures;
        private int t;
        private long now;
        private long cooldownUntil;
        private long actionWait;
        private long statNanos;
        private int statCycles;
        private int statEvals;
        private int statDone;
        private int statFail;
        private long statSince = System.currentTimeMillis();

        public AnchorAura() {
            super("Anchor Aura", Category.COMBAT);
        }

        private void reset() {
            target = null;
            anchor = null;
            exploded = false;
            age = 0;
            failures = 0;
            t = 0;
            cooldownUntil = 0;
            actionWait = 0;
            blacklist.clear();
            dbg.clear();
        }

        @Override
        public void onEnable() {
            reset();
        }

        @Override
        public void onDisable() {
            reset();
        }

        @Override
        public void onWorldChange() {
            reset();
        }

        private void why(String key, String msg) {
            if (debug.on()) dbg.say(key, msg, 1500);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            now++;
            if (mc.screen != null || mc.player.isDeadOrDying()) return;
            if (++t < delay.i()) return;
            t = 0;
            long t0 = debug.on() ? System.nanoTime() : 0L;
            try {
                cycle();
            } finally {
                if (debug.on()) report(System.nanoTime() - t0);
            }
        }

        private void report(long nanos) {
            statNanos += nanos;
            statCycles++;
            if (System.currentTimeMillis() - statSince >= 3000) {
                dbg.say("stats", String.format(Locale.ROOT, "%d chu ky, %.2fms/chu ky, danh gia %d, xong %d, that bai %d",
                        statCycles, statCycles == 0 ? 0 : statNanos / 1e6 / statCycles, statEvals, statDone, statFail), 0);
                statNanos = 0;
                statCycles = 0;
                statEvals = 0;
                statDone = 0;
                statFail = 0;
                statSince = System.currentTimeMillis();
            }
        }

        private boolean accept(float self, float dt) {
            return dt >= minTarget.f() && Dmg.selfSafe(self, maxSelf.f(), antiSuicide.on());
        }

        private boolean validTarget(Player p) {
            return p != null && !p.isRemoved() && mc.level.getEntity(p.getId()) == p && !p.isDeadOrDying()
                    && !p.isSpectator() && !p.isCreative() && mc.player.distanceTo(p) <= range.d() + 1;
        }

        private Player pickTarget() {
            if (validTarget(target)) return target;
            target = null;
            List<Player> es = U.enemies(range.d());
            if (!es.isEmpty()) target = es.get(0);
            return target;
        }

        private void fail(String reason) {
            statFail++;
            why("fail", "That bai: " + reason);
            anchor = null;
            exploded = false;
            age = 0;
            failures = 0;
            cooldownUntil = now + 10;
        }

        private void cycle() {
            blacklist.values().removeIf(v -> now - v > 40);
            if (now < cooldownUntil) return;
            if (mc.level.dimension() == Level.NETHER) {
                why("nether", "Dang o Nether: anchor khong no, module tam dung");
                if (anchor != null) fail("doi sang Nether");
                return;
            }
            Player tg = pickTarget();
            if (anchor != null) {
                advance(tg);
                return;
            }
            if (tg == null) {
                why("target", "Khong co muc tieu hop le");
                return;
            }
            placeAnchor(tg);
        }

        private boolean interact(int slot) {
            int prev = U.selected();
            if (slot != prev) U.select(slot);
            if (rotate.on()) U.face(Vec3.atCenterOf(anchor));
            boolean ok = U.useOn(anchor, Direction.UP, InteractionHand.MAIN_HAND);
            if (switchBack.on() && slot != prev) U.select(prev);
            return ok;
        }

        private void interactFailed() {
            if (++failures >= 3) fail("tuong tac that bai 3 lan lien tiep");
            else why("interact", "Tuong tac that bai (" + failures + "/3)");
        }

        private int nonGlowSlot() {
            int sel = U.selected();
            for (int k = 0; k < 9; k++) {
                int i = (sel + k) % 9;
                if (!mc.player.getInventory().getItem(i).is(Items.GLOWSTONE)) return i;
            }
            return -1;
        }

        private void advance(Player tg) {
            age += delay.i();
            if (age > timeout.i()) {
                fail("het thoi gian xu ly anchor (" + timeout.i() + " tick)");
                return;
            }
            BlockState st = mc.level.getBlockState(anchor);
            if (!st.is(Blocks.RESPAWN_ANCHOR)) {
                if (exploded) {
                    statDone++;
                    why("done", "Anchor da no");
                    anchor = null;
                    exploded = false;
                    age = 0;
                    failures = 0;
                    cooldownUntil = now + 4;
                } else {
                    fail("anchor khong con ton tai");
                }
                return;
            }
            if (exploded) return;               // da no: cho server cap nhat, khong thao tac lai
            if (now < actionWait) return;       // vua thao tac: cho server phan hoi truoc khi doc lai trang thai
            if (!U.inReach(anchor, 4.8)) {
                fail("anchor nam ngoai tam voi");
                return;
            }
            int charge;
            try {
                charge = st.getValue(RespawnAnchorBlock.CHARGE);
            } catch (IllegalArgumentException e) {
                fail("khong doc duoc muc nap cua anchor");
                return;
            }
            if (charge == 0) {
                int g = U.hotbar(Items.GLOWSTONE);
                if (g < 0) {
                    fail("het glowstone");
                    return;
                }
                if (interact(g)) {
                    failures = 0;
                    actionWait = now + 4;
                } else {
                    interactFailed();
                }
                return;
            }
            if (tg == null) {
                fail("muc tieu da roi di");
                return;
            }
            Vec3 c = Vec3.atCenterOf(anchor);
            float self = Dmg.explosion(c, mc.player, 5f);
            float dt = Dmg.explosion(c, tg, 5f);
            statEvals++;
            if (!accept(self, dt)) {
                fail(String.format(Locale.ROOT, "sat thuong khong dat (muc tieu %.1f, ban %.1f)", dt, self));
                return;
            }
            int slot = nonGlowSlot();
            if (slot < 0) {
                fail("khong co o hotbar khong chua glowstone");
                return;
            }
            if (interact(slot)) {
                exploded = true;
                failures = 0;
                actionWait = now + 4;
            } else {
                interactFailed();
            }
        }

        private void placeAnchor(Player tg) {
            int a = U.hotbar(Items.RESPAWN_ANCHOR);
            if (a < 0) {
                why("noanchor", "Het respawn anchor trong hotbar");
                return;
            }
            if (U.hotbar(Items.GLOWSTONE) < 0) {
                why("noglow", "Het glowstone trong hotbar");
                return;
            }
            Vec3 eye = mc.player.getEyePosition();
            BlockPos tp = tg.blockPosition();
            List<Cand> cands = new ArrayList<>();
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    for (int dy = 0; dy <= 2; dy++) {
                        if (dx == 0 && dz == 0 && dy <= 1) continue;
                        BlockPos c = tp.offset(dx, dy, dz);
                        if (blacklist.containsKey(c) || !mc.level.getBlockState(c).isAir()) continue;
                        if (eye.distanceTo(Vec3.atCenterOf(c)) > 4.8) continue;
                        for (Direction d : Direction.values()) {
                            BlockPos n = c.relative(d);
                            BlockState ns = mc.level.getBlockState(n);
                            if (ns.isAir() || ns.canBeReplaced() || !ns.getFluidState().isEmpty()) continue;
                            cands.add(new Cand(c, n, d.getOpposite()));
                            break;
                        }
                    }
            if (cands.isEmpty()) {
                why("nocand", "Khong co o dat anchor hop le quanh muc tieu");
                return;
            }
            cands.sort(Comparator.comparingDouble(k -> Vec3.atCenterOf(k.pos).distanceToSqr(tg.position())));
            Cand best = null;
            float bestScore = -1e9f;
            int evals = 0;
            for (Cand k : cands) {
                if (evals >= 6) break;
                if (!mc.level.getEntities((Entity) null, new AABB(k.pos), e -> !e.isSpectator()).isEmpty()) continue;
                Vec3 c = Vec3.atCenterOf(k.pos);
                float self = Dmg.explosion(c, mc.player, 5f);
                float dt = Dmg.explosion(c, tg, 5f);
                evals++;
                statEvals++;
                if (!accept(self, dt)) continue;
                float score = dt - self * 0.5f;
                if (score > bestScore) {
                    bestScore = score;
                    best = k;
                }
            }
            if (best == null) {
                why("nodmg", "Khong co vi tri du sat thuong va an toan");
                return;
            }
            int prev = U.selected();
            U.select(a);
            if (rotate.on()) U.face(Vec3.atCenterOf(best.pos));
            boolean ok = U.useOn(best.base, best.face, InteractionHand.MAIN_HAND);
            if (switchBack.on()) U.select(prev);
            if (ok) {
                anchor = best.pos;
                exploded = false;
                age = 0;
                failures = 0;
            } else {
                blacklist.put(best.pos, now);
                why("placefail", "Dat anchor that bai");
            }
        }
    }

    // ------------------------------------------------------------------ Anchor Macro
    public static final class AnchorMacro extends Module {
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting explodeSlot = num("ExplodeSlot", 1, 1, 9);
        private int t;
        private boolean charged;

        public AnchorMacro() {
            super("Anchor Macro", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) {
                charged = false;
                return;
            }
            if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) {
                charged = false;
                return;
            }
            BlockPos p = br.getBlockPos();
            BlockState s = mc.level.getBlockState(p);
            if (!s.is(Blocks.RESPAWN_ANCHOR) || !mc.options.keyUse.isDown()) {
                charged = false;
                return;
            }
            if (++t < delay.i()) return;
            t = 0;
            int prev = U.selected();
            int charge = s.getValue(RespawnAnchorBlock.CHARGE);
            if (charge == 0 && !charged) {
                int g = U.hotbar(Items.GLOWSTONE);
                if (g < 0) return;
                U.select(g);
                U.useOn(p, br.getDirection(), InteractionHand.MAIN_HAND);
                U.select(prev);
                charged = true;
            } else if (charge > 0) {
                U.select(explodeSlot.i() - 1);
                U.useOn(p, br.getDirection(), InteractionHand.MAIN_HAND);
                U.select(prev);
                charged = false;
            }
        }
    }

    // ------------------------------------------------------------------ Crystal Aura
    /**
     * Chon muc tieu hop le (giu nguyen den khi mat hieu luc), danh gia sat thuong len muc tieu va len chinh minh
     * (Dmg.explosion, power 6), chi dat/pha crystal khi dat nguong. Nho vi tri vua dat va crystal vua danh
     * de khong gui lap thao tac trong luc cho server phan hoi.
     */
    public static final class CrystalAura extends Module {
        private final Setting targetRange = num("TargetRange", 7, 3, 10);
        private final Setting placeRange = num("PlaceRange", 4.5, 2, 5);
        private final Setting breakRange = num("BreakRange", 4.5, 2, 5);
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting minTarget = num("MinTargetDamage", 4, 1, 20);
        private final Setting maxSelf = num("MaxSelfDamage", 8, 0, 20);
        private final Setting antiSuicide = bool("AntiSuicide", true);
        private final Setting place = bool("Place", true);
        private final Setting brk = bool("Break", true);
        private final Setting rotate = bool("Rotate", false);
        private final Setting switchBack = bool("SwitchBack", true);
        private final Setting debug = bool("Debug", false);

        private final Dbg dbg = new Dbg("CrystalAura");
        private final Map<Integer, Long> attacked = new HashMap<>();
        private final Map<BlockPos, Long> pending = new HashMap<>();
        private Player target;
        private int t;
        private long now;
        private long statNanos;
        private int statCycles;
        private int statEvals;
        private int statPlaced;
        private int statBroken;
        private int statSkipped;
        private long statSince = System.currentTimeMillis();

        public CrystalAura() {
            super("Crystal Aura", Category.COMBAT);
        }

        private void reset() {
            target = null;
            attacked.clear();
            pending.clear();
            t = 0;
            dbg.clear();
        }

        @Override
        public void onEnable() {
            reset();
        }

        @Override
        public void onDisable() {
            reset();
        }

        @Override
        public void onWorldChange() {
            reset();
        }

        private void why(String key, String msg) {
            if (debug.on()) dbg.say(key, msg, 1500);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            now++;
            if (mc.screen != null || mc.player.isDeadOrDying()) return;
            if (++t < delay.i()) return;
            t = 0;
            long t0 = debug.on() ? System.nanoTime() : 0L;
            try {
                cycle();
            } finally {
                if (debug.on()) report(System.nanoTime() - t0);
            }
        }

        private void report(long nanos) {
            statNanos += nanos;
            statCycles++;
            if (System.currentTimeMillis() - statSince >= 3000) {
                dbg.say("stats", String.format(Locale.ROOT,
                        "%d chu ky, %.2fms/chu ky, danh gia %d, dat %d, pha %d, bo qua %d",
                        statCycles, statCycles == 0 ? 0 : statNanos / 1e6 / statCycles, statEvals, statPlaced,
                        statBroken, statSkipped), 0);
                statNanos = 0;
                statCycles = 0;
                statEvals = 0;
                statPlaced = 0;
                statBroken = 0;
                statSkipped = 0;
                statSince = System.currentTimeMillis();
            }
        }

        private boolean validTarget(Player p) {
            return p != null && !p.isRemoved() && mc.level.getEntity(p.getId()) == p && !p.isDeadOrDying()
                    && !p.isSpectator() && !p.isCreative() && mc.player.distanceTo(p) <= targetRange.d() + 1;
        }

        private Player pickTarget() {
            if (validTarget(target)) return target;
            target = null;
            List<Player> es = U.enemies(targetRange.d());
            if (!es.isEmpty()) target = es.get(0);
            return target;
        }

        private boolean accept(float self, float dt) {
            return dt >= minTarget.f() && Dmg.selfSafe(self, maxSelf.f(), antiSuicide.on());
        }

        private void cycle() {
            attacked.values().removeIf(v -> now - v > 20);
            pending.values().removeIf(v -> now - v > 20);
            Player tg = pickTarget();
            if (tg == null) {
                statSkipped++;
                why("target", "Khong co muc tieu hop le");
                return;
            }
            if (brk.on() && breakStep(tg)) return;
            if (place.on()) placeStep(tg);
        }

        private boolean breakStep(Player tg) {
            EndCrystal best = null;
            float bestScore = -1e9f;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof EndCrystal c) || c.isRemoved()) continue;
                if (mc.player.distanceTo(c) > breakRange.d()) continue;
                if (c.distanceTo(tg) > 12.5f) continue;
                Long at = attacked.get(c.getId());
                if (at != null && now - at < 5) continue;
                Vec3 p = c.position();
                float self = Dmg.explosion(p, mc.player, 6f);
                float dt = Dmg.explosion(p, tg, 6f);
                statEvals++;
                if (!accept(self, dt)) continue;
                float score = dt - self * 0.5f;
                if (score > bestScore) {
                    bestScore = score;
                    best = c;
                }
            }
            if (best == null) return false;
            if (rotate.on()) U.face(best.getBoundingBox().getCenter());
            U.attack(best);
            attacked.put(best.getId(), now);
            statBroken++;
            return true;
        }

        private void placeStep(Player tg) {
            boolean mainC = mc.player.getMainHandItem().is(Items.END_CRYSTAL);
            boolean offC = mc.player.getOffhandItem().is(Items.END_CRYSTAL);
            int slot = (mainC || offC) ? -1 : U.hotbar(Items.END_CRYSTAL);
            if (!mainC && !offC && slot < 0) {
                why("nocrystal", "Het crystal");
                return;
            }
            Vec3 eye = mc.player.getEyePosition();
            BlockPos tp = tg.blockPosition();
            List<BlockPos> cands = new ArrayList<>();
            for (int x = -4; x <= 4; x++)
                for (int y = -3; y <= 1; y++)
                    for (int z = -4; z <= 4; z++) {
                        BlockPos b = tp.offset(x, y, z);
                        Long pt = pending.get(b);
                        if (pt != null && now - pt < 6) continue;
                        BlockState s = mc.level.getBlockState(b);
                        if (!(s.is(Blocks.OBSIDIAN) || s.is(Blocks.BEDROCK))) continue;
                        if (!mc.level.getBlockState(b.above()).isAir()) continue;
                        Vec3 top = new Vec3(b.getX() + 0.5, b.getY() + 1.0, b.getZ() + 0.5);
                        if (eye.distanceTo(top) > placeRange.d()) continue;
                        if (top.distanceTo(tg.position()) > 11.5) continue;
                        cands.add(b);
                    }
            if (cands.isEmpty()) {
                why("nobase", "Khong co o obsidian/bedrock hop le trong tam");
                return;
            }
            cands.sort(Comparator.comparingDouble(b -> Vec3.atCenterOf(b).distanceToSqr(tg.position())));
            BlockPos best = null;
            float bestScore = -1e9f;
            int evals = 0;
            for (BlockPos b : cands) {
                if (evals >= 6) break;
                BlockPos up = b.above();
                AABB box = new AABB(up.getX(), up.getY(), up.getZ(), up.getX() + 1, up.getY() + 2, up.getZ() + 1);
                if (!mc.level.getEntities((Entity) null, box, e -> !e.isSpectator()).isEmpty()) continue;
                Vec3 cp = new Vec3(b.getX() + 0.5, b.getY() + 1.0, b.getZ() + 0.5);
                float self = Dmg.explosion(cp, mc.player, 6f);
                float dt = Dmg.explosion(cp, tg, 6f);
                evals++;
                statEvals++;
                if (!accept(self, dt)) continue;
                float score = dt - self * 0.5f;
                if (score > bestScore) {
                    bestScore = score;
                    best = b;
                }
            }
            if (best == null) {
                why("nodmg", "Khong co vi tri du sat thuong va an toan");
                return;
            }
            InteractionHand hand = mainC ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            int prev = -1;
            if (!mainC && !offC) {
                hand = InteractionHand.MAIN_HAND;
                prev = U.selected();
                U.select(slot);
            }
            if (rotate.on()) U.face(Vec3.atCenterOf(best).add(0, 0.5, 0));
            boolean ok = U.useOn(best, Direction.UP, hand);
            if (prev >= 0 && switchBack.on()) U.select(prev);
            pending.put(best, now);
            if (ok) statPlaced++;
            else why("placefail", "Dat crystal that bai");
        }
    }

    // ------------------------------------------------------------------ Crystal Macro (2 trong 1: dat obsidian + crystal)
    public static final class CrystalMacro extends Module {
        private final Setting delay = num("BreakDelay", 2, 1, 10);
        private final Setting obsidian = bool("PlaceObsidian", true);
        private int t;
        private BlockPos pending;

        public CrystalMacro() {
            super("Crystal Macro", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            pending = null;
            t = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) {
                pending = null;
                return;
            }
            boolean mainC = mc.player.getMainHandItem().is(Items.END_CRYSTAL);
            boolean offC = mc.player.getOffhandItem().is(Items.END_CRYSTAL);
            if (!(mainC || offC) || !mc.options.keyUse.isDown()) {
                t = 0;
                pending = null;
                return;
            }
            InteractionHand h = mainC ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (pending != null) {
                if (mc.level.getBlockState(pending).is(Blocks.OBSIDIAN)) U.useOn(pending, Direction.UP, h);
                pending = null;
                return;
            }
            if (++t < delay.i()) return;
            t = 0;
            if (mc.crosshairPickEntity instanceof EndCrystal c) {
                U.attack(c);
                return;
            }
            if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) return;
            BlockPos p = br.getBlockPos();
            BlockState s = mc.level.getBlockState(p);
            boolean base = s.is(Blocks.OBSIDIAN) || s.is(Blocks.BEDROCK);
            if (base) {
                if (br.getDirection() == Direction.UP && mc.level.getBlockState(p.above()).isAir()) {
                    AABB box = new AABB(p.above()).expandTowards(0, 1, 0);
                    if (mc.level.getEntities((Entity) null, box, e -> !e.isSpectator()).isEmpty()) {
                        U.useOn(p, Direction.UP, h);
                    }
                }
                return;
            }
            if (!obsidian.on()) return;
            int ob = U.hotbar(Items.OBSIDIAN);
            if (ob < 0) return;
            BlockPos target = p.relative(br.getDirection());
            if (!mc.level.getBlockState(target).isAir() || !mc.level.getBlockState(target.above()).isAir()) return;
            AABB box = new AABB(target).expandTowards(0, 1, 0);
            if (!mc.level.getEntities((Entity) null, box, e -> !e.isSpectator()).isEmpty()) return;
            int prev = U.selected();
            U.select(ob);
            boolean ok = U.useOn(p, br.getDirection(), InteractionHand.MAIN_HAND);
            U.select(prev);
            if (ok) pending = target;
        }
    }

    // ------------------------------------------------------------------ Hitbox
    public static final class Hitbox extends Module {
        private final Setting expand = num("Expand", 0.3, 0, 1);

        public Hitbox() {
            super("Hitbox", Category.COMBAT);
        }

        @Override
        public void onEnable() {
            Hooks.hitbox = expand.d();
        }

        @Override
        public void onTick() {
            Hooks.hitbox = expand.d();
        }

        @Override
        public void onDisable() {
            Hooks.hitbox = 0;
        }
    }

    // ------------------------------------------------------------------ WTap
    public static final class WTap extends Module {
        private final Setting hold = num("ReleaseTicks", 1, 1, 4);
        private int t;
        private boolean was;

        public WTap() {
            super("WTap", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (t > 0) {
                if (--t == 0) mc.options.keyUp.setDown(was);
                return;
            }
            if (mc.player.swinging && mc.player.swingTime == 0) {
                was = mc.options.keyUp.isDown();
                if (!was) return;
                mc.options.keyUp.setDown(false);
                mc.player.setSprinting(false);
                t = hold.i();
            }
        }

        @Override
        public void onDisable() {
            if (t > 0) mc.options.keyUp.setDown(was);
            t = 0;
        }
    }

    // ------------------------------------------------------------------ STap
    public static final class STap extends Module {
        private final Setting hold = num("BackTicks", 1, 1, 4);
        private int t;
        private boolean wasUp;
        private boolean wasDown;

        public STap() {
            super("STap", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (t > 0) {
                if (--t == 0) {
                    mc.options.keyDown.setDown(wasDown);
                    mc.options.keyUp.setDown(wasUp);
                }
                return;
            }
            if (mc.player.swinging && mc.player.swingTime == 0) {
                wasUp = mc.options.keyUp.isDown();
                wasDown = mc.options.keyDown.isDown();
                if (!wasUp) return;
                mc.options.keyUp.setDown(false);
                mc.options.keyDown.setDown(true);
                mc.player.setSprinting(false);
                t = hold.i();
            }
        }

        @Override
        public void onDisable() {
            if (t > 0) {
                mc.options.keyDown.setDown(wasDown);
                mc.options.keyUp.setDown(wasUp);
            }
            t = 0;
        }
    }

    // ------------------------------------------------------------------ TriggerBot
    public static final class TriggerBot extends Module {
        private final Setting cd = num("Cooldown", 0.92, 0.3, 1);
        private final Setting mobs = bool("Mobs", false);

        public TriggerBot() {
            super("TriggerBot", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            Entity e = mc.crosshairPickEntity;
            if (e == null || !(e instanceof LivingEntity le) || le.isDeadOrDying()) return;
            boolean ok = e instanceof Player p ? !p.isSpectator() : (mobs.on() && e instanceof Monster);
            if (!ok || !U.cooldown(cd.f())) return;
            U.attack(e);
        }
    }

    // ------------------------------------------------------------------ Jump Reset
    public static final class JumpReset extends Module {
        private final Setting chance = num("Chance", 100, 0, 100);
        private boolean jumping;

        public JumpReset() {
            super("Jump Reset", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (jumping) {
                mc.options.keyJump.setDown(false);
                jumping = false;
                return;
            }
            if (mc.screen == null && mc.player.hurtTime == 9 && mc.player.onGround() && Math.random() * 100 < chance.d()) {
                mc.options.keyJump.setDown(true);
                jumping = true;
            }
        }

        @Override
        public void onDisable() {
            if (jumping) mc.options.keyJump.setDown(false);
            jumping = false;
        }
    }

    // ------------------------------------------------------------------ Totems
    private static boolean isTotem(net.minecraft.world.item.ItemStack s) {
        return s.is(Items.TOTEM_OF_UNDYING);
    }

    public static final class HoverTotem extends Module {
        private final Setting delay = num("Delay", 1, 1, 10);
        private final Setting hotbarSlot = num("HotbarSlot", 9, 1, 9);
        private int t;

        public HoverTotem() {
            super("Hover Totem", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || !(mc.screen instanceof AbstractContainerScreen<?> s)) return;
            if (++t < Math.max(delay.i(), 3)) return;
            t = 0;
            Slot hs = ((AbstractContainerScreenAccessor) (Object) s).plus$getHoveredSlot();
            if (hs == null || !isTotem(hs.getItem())) return;
            int id = mc.player.containerMenu.containerId;
            if (!isTotem(mc.player.getOffhandItem())) {
                mc.gameMode.handleInventoryMouseClick(id, hs.index, 40, ClickType.SWAP, mc.player);
            } else {
                int hb = hotbarSlot.i() - 1;
                if (!isTotem(mc.player.getInventory().getItem(hb)) && hs.index >= 9 && hs.index <= 35) {
                    mc.gameMode.handleInventoryMouseClick(id, hs.index, hb, ClickType.SWAP, mc.player);
                }
            }
        }
    }

    public static final class DoubleTotem extends Module {
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting hotbarSlot = num("HotbarSlot", 9, 1, 9);
        private int t;

        public DoubleTotem() {
            super("Double Totem", Category.COMBAT);
        }

        private int findMain() {
            for (int i = 9; i < 36; i++) if (isTotem(mc.player.getInventory().getItem(i))) return i;
            return -1;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.player.isDeadOrDying()) return;
            if (++t < Math.max(delay.i(), 3)) return;
            t = 0;
            if (!isTotem(mc.player.getOffhandItem())) {
                int idx = findMain();
                if (idx < 0) {
                    for (int i = 0; i < 9; i++) {
                        if (isTotem(mc.player.getInventory().getItem(i))) {
                            idx = i;
                            break;
                        }
                    }
                }
                if (idx >= 0) U.swapWith(U.menuSlot(idx), 40);
                return;
            }
            int hb = hotbarSlot.i() - 1;
            if (!isTotem(mc.player.getInventory().getItem(hb))) {
                int idx = findMain();
                if (idx >= 0) U.swapWith(U.menuSlot(idx), hb);
            }
        }
    }

    public static final class InvTotem extends Module {
        private final Setting delay = num("Delay", 1, 1, 10);
        private final Setting hotbarSlot = num("HotbarSlot", 9, 1, 9);
        private int t;

        public InvTotem() {
            super("Inv Totem", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || !(mc.screen instanceof InventoryScreen)) return;
            if (++t < Math.max(delay.i(), 3)) return;
            t = 0;
            if (!isTotem(mc.player.getOffhandItem())) {
                int idx = U.inv(Items.TOTEM_OF_UNDYING);
                if (idx >= 0) U.swapWith(U.menuSlot(idx), 40);
                return;
            }
            int hb = hotbarSlot.i() - 1;
            if (!isTotem(mc.player.getInventory().getItem(hb))) {
                for (int i = 9; i < 36; i++) {
                    if (isTotem(mc.player.getInventory().getItem(i))) {
                        U.swapWith(U.menuSlot(i), hb);
                        return;
                    }
                }
            }
        }
    }
}
