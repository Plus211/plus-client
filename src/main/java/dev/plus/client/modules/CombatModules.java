package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Hooks;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.mixin.AbstractContainerScreenAccessor;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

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
        private final Setting range = num("Range", 4.2, 2, 6);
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
    public static final class AnchorAura extends Module {
        private final Setting range = num("Range", 5, 3, 6);
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting minSelf = num("MinSelfDist", 3, 1, 5);
        private BlockPos anchor;
        private int step;
        private int t;

        public AnchorAura() {
            super("Anchor Aura", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            anchor = null;
            step = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (++t < delay.i()) return;
            t = 0;
            if (anchor != null && !mc.level.getBlockState(anchor).is(Blocks.RESPAWN_ANCHOR) && step != 0) {
                anchor = null;
                step = 0;
            }
            int prev = U.selected();
            if (anchor == null) {
                List<Player> es = U.enemies(range.d() + 2);
                if (es.isEmpty()) return;
                Player tg = es.get(0);
                int a = U.hotbar(Items.RESPAWN_ANCHOR);
                if (a < 0 || U.hotbar(Items.GLOWSTONE) < 0) return;
                BlockPos tp = tg.blockPosition();
                BlockPos found = null, base = null;
                Direction face = null;
                double bd = 1e9;
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        for (int dy = 0; dy <= 2; dy++) {
                            if (dx == 0 && dz == 0 && dy == 0) continue;
                            BlockPos c = tp.offset(dx, dy, dz);
                            if (!mc.level.getBlockState(c).isAir() || !U.inReach(c, 4.5)) continue;
                            if (Vec3.atCenterOf(c).distanceTo(mc.player.position()) < minSelf.d()) continue;
                            for (Direction d : Direction.values()) {
                                BlockPos n = c.relative(d);
                                if (mc.level.getBlockState(n).isAir() || !mc.level.getFluidState(n).isEmpty()) continue;
                                double dist = Vec3.atCenterOf(c).distanceTo(tg.position());
                                if (dist < bd) {
                                    bd = dist;
                                    found = c;
                                    base = n;
                                    face = d.getOpposite();
                                }
                                break;
                            }
                        }
                if (found == null) return;
                U.select(a);
                if (U.useOn(base, face, InteractionHand.MAIN_HAND)) {
                    anchor = found;
                    step = 1;
                }
                U.select(prev);
                return;
            }
            if (step == 1) {
                int g = U.hotbar(Items.GLOWSTONE);
                if (g < 0) {
                    anchor = null;
                    step = 0;
                    return;
                }
                U.select(g);
                U.useOn(anchor, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                step = 2;
            } else if (step == 2) {
                int slot = prev;
                if (mc.player.getInventory().getItem(slot).is(Items.GLOWSTONE)) {
                    for (int i = 0; i < 9; i++) {
                        if (!mc.player.getInventory().getItem(i).is(Items.GLOWSTONE)) {
                            slot = i;
                            break;
                        }
                    }
                }
                U.select(slot);
                U.useOn(anchor, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                anchor = null;
                step = 0;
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
    public static final class CrystalAura extends Module {
        private final Setting range = num("TargetRange", 7, 3, 10);
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting minSelf = num("MinSelfDist", 2.5, 1, 5);
        private final Setting place = bool("Place", true);
        private final Setting brk = bool("Break", true);
        private int t;

        public CrystalAura() {
            super("Crystal Aura", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (++t < delay.i()) return;
            t = 0;
            List<Player> es = U.enemies(range.d());
            if (es.isEmpty()) return;
            Player tg = es.get(0);

            if (brk.on()) {
                EndCrystal best = null;
                double bd = 1e9;
                for (Entity e : mc.level.entitiesForRendering()) {
                    if (!(e instanceof EndCrystal c)) continue;
                    double d = mc.player.distanceTo(c);
                    if (d > 4.5 || d < minSelf.d()) continue;
                    double dt = c.distanceTo(tg);
                    if (dt > 6 || dt >= bd) continue;
                    bd = dt;
                    best = c;
                }
                if (best != null) {
                    U.attack(best);
                    return;
                }
            }

            if (!place.on()) return;
            int slot = U.hotbar(Items.END_CRYSTAL);
            boolean off = mc.player.getOffhandItem().is(Items.END_CRYSTAL);
            if (slot < 0 && !off) return;

            BlockPos tp = tg.blockPosition();
            BlockPos bestPos = null;
            double bd = 1e9;
            for (int x = -3; x <= 3; x++)
                for (int y = -2; y <= 1; y++)
                    for (int z = -3; z <= 3; z++) {
                        BlockPos b = tp.offset(x, y, z);
                        BlockState s = mc.level.getBlockState(b);
                        if (!(s.is(Blocks.OBSIDIAN) || s.is(Blocks.BEDROCK))) continue;
                        if (!mc.level.getBlockState(b.above()).isAir() || !mc.level.getBlockState(b.above(2)).isAir()) continue;
                        if (!U.inReach(b, 4.5)) continue;
                        double dist = Vec3.atCenterOf(b).distanceTo(tg.position());
                        if (dist >= bd) continue;
                        AABB box = new AABB(b.above()).expandTowards(0, 1, 0);
                        if (!mc.level.getEntities((Entity) null, box, e -> !e.isSpectator()).isEmpty()) continue;
                        if (Vec3.atCenterOf(b).distanceTo(mc.player.position()) < minSelf.d()) continue;
                        bd = dist;
                        bestPos = b;
                    }
            if (bestPos == null) return;
            if (off && slot < 0) {
                U.useOn(bestPos, Direction.UP, InteractionHand.OFF_HAND);
            } else {
                int prev = U.selected();
                U.select(slot);
                U.useOn(bestPos, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
            }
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
            if (++t < delay.i()) return;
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
            if (++t < delay.i()) return;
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
            if (++t < delay.i()) return;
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
