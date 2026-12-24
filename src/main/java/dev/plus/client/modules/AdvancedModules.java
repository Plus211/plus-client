package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.core.Slots;
import dev.plus.client.util.Dbg;
import dev.plus.client.util.Dmg;
import dev.plus.client.util.Draw;
import dev.plus.client.util.U;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AdvancedModules {
    private AdvancedModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new KnockbackDisplacement());
        l.add(new MaceChange());
        l.add(new AutoTrap());
        l.add(new BlockSafe());
        l.add(new BowCartMacro());
        l.add(new SafeAnchor());
        return l;
    }

    // ------------------------------------------------------------------ Knockback Displacement
    /**
     * (1) Khi ban danh nguoi khac: gui goi xoay huong +-90 do ngay truoc don danh, server tinh knockback theo
     * huong do -> doi thu bi bay sang ben da chon (Side). Tick sau tra lai huong that.
     * (2) Phan tich knockback ban NHAN: bat velocity khi bi trung don (hurtTime), do bien do ngang/doc,
     * dich chuyen 10 tick sau do, chuoi KB lien tiep. Day la UOC LUONG phia client.
     */
    public static final class KnockbackDisplacement extends Module {
        private final Setting side = mode("Side", 1, "Left", "Right");
        private final Setting hAnalysis = bool("HorizontalAnalysis", true);
        private final Setting vAnalysis = bool("VerticalAnalysis", true);
        private final Setting velTracking = bool("VelocityTracking", true);
        private final Setting dispTracking = bool("DisplacementTracking", true);
        private final Setting motionDebug = bool("MotionDebug", false);
        private final Setting adaptive = bool("AdaptiveDetection", true);

        private final Dbg dbg = new Dbg("KB");
        private boolean restore;
        private long tick;
        private Vec3 prevV = Vec3.ZERO;
        private int prevHurt;
        private Vec3 startPos;
        private long trackUntil;
        private Vec3 lastDisp = Vec3.ZERO;
        private int events;
        private int chain;
        private long lastEventTick = -1000;
        private double sumH;
        private double sumV;
        private double lastH;
        private double lastV;
        private double thrH = 0.08;
        private double thrV = 0.08;
        private boolean lastGround;

        public KnockbackDisplacement() {
            super("Knockback Displacement", Category.COMBAT);
        }

        private void sendRot(float yaw) {
            mc.player.connection.send(new ServerboundMovePlayerPacket.Rot(yaw, mc.player.getXRot(),
                    mc.player.onGround(), mc.player.horizontalCollision));
        }

        private void resetAnalysis() {
            restore = false;
            prevV = Vec3.ZERO;
            prevHurt = 0;
            startPos = null;
            trackUntil = 0;
            lastDisp = Vec3.ZERO;
            events = 0;
            chain = 0;
            lastEventTick = -1000;
            sumH = 0;
            sumV = 0;
            lastH = 0;
            lastV = 0;
            thrH = 0.08;
            thrV = 0.08;
            dbg.clear();
        }

        @Override
        public void onEnable() {
            resetAnalysis();
        }

        @Override
        public void onDisable() {
            resetAnalysis();
        }

        @Override
        public void onWorldChange() {
            resetAnalysis();
        }

        @Override
        public void onAttack(Entity target) {
            if (!U.ready() || !(target instanceof LivingEntity)) return;
            float off = side.i() == 0 ? -90f : 90f;
            sendRot(mc.player.getYRot() + off);
            restore = true;
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            tick++;
            if (restore) {
                sendRot(mc.player.getYRot());
                restore = false;
            }
            if (mc.player.isDeadOrDying()) {
                resetAnalysis();
                return;
            }
            Vec3 v = mc.player.getDeltaMovement();
            int hurt = mc.player.hurtTime;
            if (velTracking.on()) {
                if (hurt > prevHurt && hurt >= 8) onHit(v);
                if (dispTracking.on() && trackUntil > 0 && tick >= trackUntil && startPos != null) {
                    lastDisp = mc.player.position().subtract(startPos);
                    trackUntil = 0;
                    if (motionDebug.on()) {
                        dbg.say("disp", String.format(Locale.ROOT, "Dich chuyen sau KB: x=%.2f y=%.2f z=%.2f",
                                lastDisp.x, lastDisp.y, lastDisp.z), 300);
                    }
                }
            }
            prevV = v;
            prevHurt = hurt;
        }

        private void onHit(Vec3 v) {
            Vec3 dv = v.subtract(prevV);
            double h = Math.hypot(dv.x, dv.z);
            double y = dv.y;
            boolean kb = (hAnalysis.on() && h >= thrH) || (vAnalysis.on() && Math.abs(y) >= thrV);
            if (!kb) {
                if (motionDebug.on()) {
                    dbg.say("nokb", String.format(Locale.ROOT, "Trung don nhung khong co KB (dH=%.3f dV=%.3f)", h, y), 500);
                }
                return;
            }
            events++;
            chain = (tick - lastEventTick <= 30) ? chain + 1 : 1;
            lastEventTick = tick;
            lastH = h;
            lastV = y;
            sumH += h;
            sumV += Math.abs(y);
            lastGround = mc.player.onGround();
            if (adaptive.on() && events >= 3) {
                thrH = Math.max(0.05, 0.5 * sumH / events);
                thrV = Math.max(0.05, 0.5 * sumV / events);
            }
            if (dispTracking.on()) {
                startPos = mc.player.position();
                trackUntil = tick + 10;
            }
            if (motionDebug.on()) {
                dbg.say("kb", String.format(Locale.ROOT, "KB #%d chuoi %d: dH=%.3f dV=%.3f %s", events, chain, h, y,
                        lastGround ? "duoi dat" : "tren khong"), 300);
            }
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (!motionDebug.on()) return;
            String[] lines = {
                    "KB: " + events + " lan, chuoi " + chain,
                    String.format(Locale.ROOT, "Lan cuoi: dH=%.3f dV=%.3f %s", lastH, lastV, lastGround ? "dat" : "khong"),
                    String.format(Locale.ROOT, "Dich chuyen: %.2f %.2f %.2f", lastDisp.x, lastDisp.y, lastDisp.z),
                    String.format(Locale.ROOT, "Nguong: ngang %.3f doc %.3f%s", thrH, thrV, adaptive.on() ? " (tu chinh)" : "")
            };
            int w = 0;
            for (String s : lines) w = Math.max(w, Draw.width(s));
            Draw.rr(g, 6, 44, w + 10, lines.length * 11 + 4, 5, 0x99221844);
            int y = 47;
            for (String s : lines) {
                Draw.text(g, s, 11, y, 0xFFFFFFFF);
                y += 11;
            }
        }
    }

    // ------------------------------------------------------------------ Mace Change
    public static final class MaceChange extends Module {
        private final Setting mode = mode("Mode", 0, "Auto", "Density", "Breach");
        private final Setting minFall = num("MinFall", 1.5, 0, 10);
        private final Setting swapBack = bool("SwapBack", true);
        private int prev = -1;
        private int ticks;

        public MaceChange() {
            super("Mace Change", Category.COMBAT);
        }

        private void clear() {
            prev = -1;
            ticks = 0;
        }

        @Override
        public void onDisable() {
            clear();
        }

        @Override
        public void onWorldChange() {
            clear();
        }

        @Override
        public void onAttack(Entity target) {
            if (!U.ready() || !(target instanceof LivingEntity le)) return;
            int dens = -1, breach = -1, any = -1;
            for (int i = 0; i < 9; i++) {
                ItemStack s = mc.player.getInventory().getItem(i);
                if (!s.is(Items.MACE)) continue;
                any = i;
                for (Holder<Enchantment> h : s.getEnchantments().keySet()) {
                    String n = h.getRegisteredName();
                    if (n.endsWith("density")) dens = i;
                    if (n.endsWith("breach")) breach = i;
                }
            }
            if (any < 0) return;
            int pick;
            if (mode.i() == 1) pick = dens;
            else if (mode.i() == 2) pick = breach;
            else if (mc.player.fallDistance >= minFall.d() && dens >= 0) pick = dens;
            else if (le.getArmorValue() > 0 && breach >= 0) pick = breach;
            else pick = dens >= 0 ? dens : (breach >= 0 ? breach : any);
            if (pick < 0) pick = any;
            if (pick == U.selected()) return;
            if (prev < 0) {
                if (!Slots.lock(name)) return;
                prev = U.selected();
            }
            U.select(pick);
            ticks = 3;
        }

        @Override
        public void onTick() {
            if (prev >= 0 && --ticks <= 0) {
                if (swapBack.on() && U.ready()) U.select(prev);
                prev = -1;
                Slots.unlock(name);
            }
        }
    }

    // ------------------------------------------------------------------ Auto Trap
    /** To nhen quanh muc tieu (cac cell ke ben con trong), roi bao ngoai bang block. Nho cho dat that bai de khong lap. */
    public static final class AutoTrap extends Module {
        private final Setting range = num("Range", 4.5, 3, 5);
        private final Setting delay = num("Delay", 1, 1, 6);
        private final Map<BlockPos, Long> failed = new HashMap<>();
        private int t;
        private long now;

        private static final int[][] RING = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

        public AutoTrap() {
            super("Auto Trap", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            failed.clear();
            t = 0;
        }

        @Override
        public void onWorldChange() {
            failed.clear();
            t = 0;
        }

        private boolean tryPlace(BlockPos c, int slot, int prev) {
            Long f = failed.get(c);
            if (f != null && now - f < 30) return false;
            U.select(slot);
            boolean ok = U.placeAt(c);
            U.select(prev);
            if (!ok) failed.put(c, now);
            return ok;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            now++;
            if (++t < delay.i()) return;
            t = 0;
            failed.values().removeIf(v -> now - v > 60);
            List<Player> es = U.enemies(range.d() + 1);
            if (es.isEmpty()) return;
            BlockPos f = es.get(0).blockPosition();
            int web = U.hotbar(Items.COBWEB);
            int blk = U.pullBlockSlot();
            if (web < 0 && blk < 0) return;
            int prev = U.selected();

            if (web >= 0) {
                Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
                for (Direction d : sides) {
                    BlockPos c = f.relative(d);
                    if (!mc.level.getBlockState(c).isAir() || !U.inReach(c, 4.8)) continue;
                    if (tryPlace(c, web, prev)) return;
                }
            }
            if (blk >= 0) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int[] r : RING) {
                        BlockPos c = f.offset(r[0], dy, r[1]);
                        if (!mc.level.getBlockState(c).isAir() || !U.inReach(c, 4.8)) continue;
                        if (tryPlace(c, blk, prev)) return;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Block Safe
    /** Dat block bao quanh nguoi choi (bat ky block nao trong kho do). */
    public static final class BlockSafe extends Module {
        private final Setting delay = num("Delay", 1, 1, 6);
        private final Setting head = bool("HeadLevel", true);
        private final Map<BlockPos, Long> failed = new HashMap<>();
        private int t;
        private long now;

        public BlockSafe() {
            super("Block Safe", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            failed.clear();
            t = 0;
        }

        @Override
        public void onWorldChange() {
            failed.clear();
            t = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            now++;
            if (++t < delay.i()) return;
            t = 0;
            failed.values().removeIf(v -> now - v > 60);
            BlockPos f = mc.player.blockPosition();
            Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
            int levels = head.on() ? 2 : 1;
            for (int dy = 0; dy < levels; dy++) {
                for (Direction d : sides) {
                    BlockPos c = f.relative(d).above(dy);
                    if (!mc.level.getBlockState(c).isAir()) continue;
                    Long fl = failed.get(c);
                    if (fl != null && now - fl < 30) continue;
                    int slot = U.pullBlockSlot();
                    if (slot < 0) return;
                    int prev = U.selected();
                    U.select(slot);
                    boolean ok = U.placeAt(c);
                    U.select(prev);
                    if (!ok) failed.put(c, now);
                    else return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Bow Cart Macro
    /**
     * May trang thai: IDLE -> BOW_DETECTED -> PROJECTILE_CREATED -> PROJECTILE_TRACKING -> GROUND_COLLISION
     * -> COMPLETED / FAILED. Nhan dien mui ten CUA MINH qua owner, chi luu id + vi tri cuoi (khong giu entity),
     * khi cham dat thi dat ray roi xe mo TNT. Moi buoc that bai deu co ly do va tu ve IDLE.
     */
    public static final class BowCartMacro extends Module {
        private enum State { IDLE, BOW_DETECTED, PROJECTILE_CREATED, PROJECTILE_TRACKING, GROUND_COLLISION, COMPLETED, FAILED }

        private enum Collision { NONE, BLOCK, ENTITY, UNKNOWN }

        private final Setting bowDetection = bool("BowDetection", true);
        private final Setting projectileTracking = bool("ProjectileTracking", true);
        private final Setting groundDetection = bool("GroundDetection", true);
        private final Setting blockCollision = bool("BlockCollisionDetection", true);
        private final Setting entityFilter = bool("EntityCollisionFilter", true);
        private final Setting inventoryCheck = bool("InventoryCheck", true);
        private final Setting cooldown = num("Cooldown", 20, 0, 200);
        private final Setting debug = bool("DebugMode", false);

        private final Dbg dbg = new Dbg("BowCart");
        private final Set<Integer> claimed = new HashSet<>();
        private State state = State.IDLE;
        private Collision collision = Collision.NONE;
        private long tick;
        private long cooldownUntil;
        private long stateSince;
        private long releaseTick = -1;
        private long phaseTick;
        private long lastEventMs;
        private boolean usingBow;
        private int arrowId = -1;
        private Vec3 lastPos = Vec3.ZERO;
        private int phase;
        private BlockPos railPos;
        private String failure = "-";

        public BowCartMacro() {
            super("Bow Cart Macro", Category.COMBAT);
        }

        private void resetAll(String why) {
            state = State.IDLE;
            collision = Collision.NONE;
            arrowId = -1;
            claimed.clear();
            phase = 0;
            railPos = null;
            usingBow = false;
            cooldownUntil = 0;
            releaseTick = -1;
            failure = why;
            dbg.clear();
        }

        @Override
        public void onEnable() {
            resetAll("-");
        }

        @Override
        public void onDisable() {
            resetAll("module da tat");
        }

        @Override
        public void onWorldChange() {
            resetAll("doi the gioi / dimension / respawn");
        }

        private void go(State s) {
            state = s;
            stateSince = tick;
            lastEventMs = System.currentTimeMillis();
            if (debug.on()) dbg.say("st" + s.name(), "-> " + s.name() + (s == State.FAILED ? ": " + failure : ""), 0);
        }

        private void fail(String reason) {
            failure = reason;
            go(State.FAILED);
        }

        private AbstractArrow findLocalArrow() {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (!(e instanceof AbstractArrow a) || a.isRemoved()) continue;
                if (claimed.contains(a.getId()) || a.getOwner() != mc.player || a.tickCount > 10) continue;
                return a;
            }
            return null;
        }

        private void capture(AbstractArrow a) {
            arrowId = a.getId();
            claimed.add(arrowId);
            if (claimed.size() > 100) claimed.clear();
            lastPos = a.position();
            collision = Collision.NONE;
            failure = "-";
        }

        private boolean nearLiving(Vec3 pos, double r) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player || e.isRemoved() || !(e instanceof LivingEntity)) continue;
                if (e.getBoundingBox().inflate(r).contains(pos)) return true;
            }
            return false;
        }

        private boolean touchesSolid(Vec3 pos) {
            BlockPos bp = BlockPos.containing(pos);
            if (solid(bp)) return true;
            for (Direction d : Direction.values()) if (solid(bp.relative(d))) return true;
            return false;
        }

        private boolean solid(BlockPos p) {
            return !mc.level.getBlockState(p).getCollisionShape(mc.level, p).isEmpty();
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            tick++;
            boolean holdingBow = mc.player.getMainHandItem().is(Items.BOW);
            boolean nowUsing = holdingBow && mc.player.isUsingItem();

            if (state == State.IDLE) {
                if (tick >= cooldownUntil && (!bowDetection.on() || holdingBow)) {
                    releaseTick = -1;
                    go(State.BOW_DETECTED);
                }
            } else if (state == State.BOW_DETECTED) {
                boolean look;
                if (bowDetection.on()) {
                    if (releaseTick < 0) {
                        if (!holdingBow) {
                            go(State.IDLE);
                            usingBow = nowUsing;
                            return;
                        }
                        if (usingBow && !nowUsing) releaseTick = tick;
                    }
                    look = releaseTick >= 0;
                } else {
                    look = true;
                }
                if (look) {
                    AbstractArrow a = findLocalArrow();
                    if (a != null) {
                        capture(a);
                        go(State.PROJECTILE_CREATED);
                    } else if (releaseTick >= 0 && tick - releaseTick > 10) {
                        fail("khong thay mui ten sau khi ban");
                    }
                }
            } else if (state == State.PROJECTILE_CREATED) {
                if (projectileTracking.on()) go(State.PROJECTILE_TRACKING);
                else fail("Projectile Tracking dang tat (chi ghi nhan)");
            } else if (state == State.PROJECTILE_TRACKING) {
                track();
            } else if (state == State.GROUND_COLLISION) {
                groundStep();
            } else if (state == State.COMPLETED) {
                cooldownUntil = tick + cooldown.i();
                arrowId = -1;
                railPos = null;
                phase = 0;
                go(State.IDLE);
            } else if (state == State.FAILED) {
                cooldownUntil = tick + 10;
                arrowId = -1;
                railPos = null;
                phase = 0;
                go(State.IDLE);
            }
            usingBow = nowUsing;
        }

        private void track() {
            Entity e = mc.level.getEntity(arrowId);
            if (!(e instanceof AbstractArrow) || e.isRemoved()) {
                if (entityFilter.on() && nearLiving(lastPos, 2.0)) {
                    collision = Collision.ENTITY;
                    fail("mui ten trung entity roi bien mat");
                } else {
                    collision = Collision.NONE;
                    fail("mui ten bien mat truoc khi xac nhan cham dat");
                }
                return;
            }
            lastPos = e.position();
            if (tick - stateSince > 120) {
                fail("het thoi gian theo doi (120 tick)");
                return;
            }
            if (!groundDetection.on()) return;
            if (e.getDeltaMovement().lengthSqr() >= 0.0025 || e.tickCount < 3) return;
            if (entityFilter.on() && nearLiving(lastPos, 1.6)) {
                collision = Collision.ENTITY;
                fail("mui ten trung entity (da loc)");
                return;
            }
            if (blockCollision.on()) {
                if (!touchesSolid(lastPos)) return;
                collision = Collision.BLOCK;
            } else {
                collision = Collision.UNKNOWN;
            }
            phase = 0;
            go(State.GROUND_COLLISION);
        }

        private void groundStep() {
            if (phase == 0) {
                BlockPos p = BlockPos.containing(lastPos);
                BlockPos rp = mc.level.getBlockState(p).isAir() ? p : p.above();
                if (!mc.level.getBlockState(rp).isAir()) {
                    fail("khong co cho dat ray");
                    return;
                }
                BlockPos below = rp.below();
                if (!mc.level.getBlockState(below).isFaceSturdy(mc.level, below, Direction.UP)) {
                    fail("khong co nen vung cho ray");
                    return;
                }
                if (!U.inReach(rp, 4.8)) {
                    fail("diem cham ngoai tam voi");
                    return;
                }
                int rail = U.hotbar(Items.RAIL);
                int cart = U.hotbar(Items.TNT_MINECART);
                if (inventoryCheck.on() && (rail < 0 || cart < 0)) {
                    fail("thieu " + (rail < 0 ? "ray" : "xe mo TNT") + " trong hotbar");
                    return;
                }
                if (rail < 0) {
                    fail("khong co ray");
                    return;
                }
                int prev = U.selected();
                U.select(rail);
                boolean ok = U.useOn(below, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                if (!ok) {
                    fail("dat ray that bai");
                    return;
                }
                railPos = rp;
                phase = 1;
                phaseTick = tick;
                return;
            }
            if (tick - phaseTick > 20) {
                fail("het thoi gian cho dat xe mo");
                return;
            }
            if (tick - phaseTick < 2) return;
            int cart = U.hotbar(Items.TNT_MINECART);
            if (cart < 0) {
                fail("thieu xe mo TNT trong hotbar");
                return;
            }
            if (!mc.level.getBlockState(railPos).is(BlockTags.RAILS)) {
                fail("ray khong ton tai (server tu choi?)");
                return;
            }
            int prev = U.selected();
            U.select(cart);
            boolean ok = U.useOn(railPos, Direction.UP, InteractionHand.MAIN_HAND);
            U.select(prev);
            if (!ok) {
                fail("dat xe mo that bai");
                return;
            }
            go(State.COMPLETED);
        }

        @Override
        public void onHud(GuiGraphics g, float pt) {
            if (!debug.on() || mc.player == null) return;
            long ago = lastEventMs == 0 ? -1 : (System.currentTimeMillis() - lastEventMs) / 1000;
            String[] lines = {
                    "State: " + state,
                    "Bow: " + mc.player.getMainHandItem().is(Items.BOW),
                    "Tracking: " + (arrowId >= 0 ? "id " + arrowId : "-"),
                    String.format(Locale.ROOT, "Pos: %.1f %.1f %.1f", lastPos.x, lastPos.y, lastPos.z),
                    "Collision: " + collision,
                    "Su kien cuoi: " + (ago < 0 ? "-" : ago + "s truoc"),
                    "That bai: " + failure
            };
            int w = 0;
            for (String s : lines) w = Math.max(w, Draw.width(s));
            Draw.rr(g, 6, 44, w + 10, lines.length * 11 + 4, 5, 0x99221844);
            int y = 47;
            for (String s : lines) {
                Draw.text(g, s, 11, y, 0xFFFFFFFF);
                y += 11;
            }
        }
    }

    // ------------------------------------------------------------------ Safe Anchor
    /**
     * Anchor macro (nhin vao anchor + giu chuot phai) co lop KIEM TRA AN TOAN truoc moi thao tac:
     * dimension, trang thai anchor, vat pham, sat thuong len chinh minh. Khong du dieu kien thi TU CHOI va noi ly do.
     * Dat 1 khoi glowstone chan truoc mat anchor (mat ngang) truoc khi no.
     */
    public static final class SafeAnchor extends Module {
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting explodeSlot = num("ExplodeSlot", 1, 1, 9);
        private final Setting maxSelf = num("MaxSelfDamage", 10, 0, 20);
        private final Setting safety = bool("SafetyCheck", true);
        private final Setting dimension = bool("DimensionCheck", true);
        private final Setting anchorState = bool("AnchorStateCheck", true);
        private final Setting inventory = bool("InventoryCheck", true);
        private final Setting warn = bool("WarningNotification", true);
        private final Setting debug = bool("Debug", false);

        private final Dbg dbg = new Dbg("SafeAnchor");
        private BlockPos shieldFor;
        private int t;

        public SafeAnchor() {
            super("Safe Anchor", Category.COMBAT);
        }

        private void reset() {
            shieldFor = null;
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

        private void refuse(String key, String msg) {
            if (debug.on()) dbg.say(key, "Tu choi: " + msg, 1000);
            else if (warn.on()) dbg.say(key, msg, 3000);
        }

        private int glowstoneCount() {
            int n = 0;
            for (int i = 0; i < 9; i++) {
                ItemStack s = mc.player.getInventory().getItem(i);
                if (s.is(Items.GLOWSTONE)) n += s.getCount();
            }
            return n;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) return;
            BlockPos p = br.getBlockPos();
            BlockState s = mc.level.getBlockState(p);
            if (!s.is(Blocks.RESPAWN_ANCHOR) || !mc.options.keyUse.isDown()) return;
            if (++t < delay.i()) return;
            t = 0;

            if (dimension.on() && mc.level.dimension() == Level.NETHER) {
                refuse("dim", "Nether: anchor khong no, chi dat diem hoi sinh");
                return;
            }
            int charge = 0;
            try {
                charge = s.getValue(RespawnAnchorBlock.CHARGE);
                if (charge < 0 || charge > 4) throw new IllegalArgumentException("charge " + charge);
            } catch (IllegalArgumentException e) {
                if (anchorState.on()) {
                    refuse("state", "khong xac dinh duoc trang thai anchor");
                    return;
                }
                charge = 0;
            }

            Direction face = br.getDirection();
            boolean needShield = face.getAxis().isHorizontal() && mc.level.getBlockState(p.relative(face)).isAir()
                    && !p.equals(shieldFor);
            if (inventory.on()) {
                int need = (needShield ? 1 : 0) + (charge == 0 ? 1 : 0);
                int have = glowstoneCount();
                if (have < need) {
                    refuse("inv", "thieu glowstone (can " + need + ", co " + have + ")");
                    return;
                }
                if (charge > 0 && mc.player.getInventory().getItem(explodeSlot.i() - 1).is(Items.GLOWSTONE)) {
                    refuse("slot", "o ExplodeSlot dang chua glowstone (se nap them thay vi no)");
                    return;
                }
            }

            int prev = U.selected();
            int glow = U.hotbar(Items.GLOWSTONE);
            if (needShield && glow >= 0) {
                U.select(glow);
                U.placeAt(p.relative(face));
                U.select(prev);
                shieldFor = p.immutable();
                return;
            }
            if (charge == 0) {
                if (glow < 0) {
                    refuse("noglow", "khong co glowstone de nap");
                    return;
                }
                U.select(glow);
                U.useOn(p, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                return;
            }
            if (safety.on()) {
                float self = Dmg.explosion(Vec3.atCenterOf(p), mc.player, 5f);
                if (!Dmg.selfSafe(self, maxSelf.f(), true)) {
                    refuse("safety", String.format(Locale.ROOT, "sat thuong len ban uoc tinh %.1f vuot gioi han", self));
                    return;
                }
            }
            U.select(explodeSlot.i() - 1);
            U.useOn(p, Direction.UP, InteractionHand.MAIN_HAND);
            U.select(prev);
            shieldFor = null;
        }
    }
}
