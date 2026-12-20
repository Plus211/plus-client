package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.util.U;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AdvancedModules {
    private AdvancedModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new KnockbackDisplacement());
        l.add(new MaceChange());
        l.add(new AutoTrap());
        l.add(new BlockSafe());
        l.add(new AutoCart());
        l.add(new SafeAnchor());
        return l;
    }

    // ------------------------------------------------------------------ Knockback Displacement
    /**
     * Khi ban danh nguoi khac: gui goi xoay huong (trai/phai 90 do) ngay truoc don danh,
     * nen server tinh knockback theo huong do -> doi thu bi bay sang ben da chon.
     * Tick sau do tra lai huong that.
     */
    public static final class KnockbackDisplacement extends Module {
        private final Setting side = mode("Side", 1, "Left", "Right");
        private boolean restore;

        public KnockbackDisplacement() {
            super("Knockback Displacement", Category.COMBAT);
        }

        private void sendRot(float yaw) {
            mc.player.connection.send(new ServerboundMovePlayerPacket.Rot(yaw, mc.player.getXRot(),
                    mc.player.onGround(), mc.player.horizontalCollision));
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
            if (restore && U.ready()) {
                sendRot(mc.player.getYRot());
            }
            restore = false;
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
            if (prev < 0) prev = U.selected();
            U.select(pick);
            ticks = 3;
        }

        @Override
        public void onTick() {
            if (prev >= 0 && --ticks <= 0) {
                if (swapBack.on() && U.ready()) U.select(prev);
                prev = -1;
            }
        }
    }

    // ------------------------------------------------------------------ Auto Trap
    /** To nhen quanh muc tieu (cac cell ke ben con trong), roi bao ngoai bang block. */
    public static final class AutoTrap extends Module {
        private final Setting range = num("Range", 4.5, 3, 5);
        private final Setting delay = num("Delay", 1, 1, 6);
        private int t;

        private static final int[][] RING = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

        public AutoTrap() {
            super("Auto Trap", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (++t < delay.i()) return;
            t = 0;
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
                    U.select(web);
                    boolean ok = U.placeAt(c);
                    U.select(prev);
                    if (ok) return;
                }
            }
            if (blk >= 0) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int[] r : RING) {
                        BlockPos c = f.offset(r[0], dy, r[1]);
                        if (!mc.level.getBlockState(c).isAir() || !U.inReach(c, 4.8)) continue;
                        U.select(blk);
                        boolean ok = U.placeAt(c);
                        U.select(prev);
                        if (ok) return;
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
        private int t;

        public BlockSafe() {
            super("Block Safe", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (++t < delay.i()) return;
            t = 0;
            BlockPos f = mc.player.blockPosition();
            Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
            int levels = head.on() ? 2 : 1;
            for (int dy = 0; dy < levels; dy++) {
                for (Direction d : sides) {
                    BlockPos c = f.relative(d).above(dy);
                    if (!mc.level.getBlockState(c).isAir()) continue;
                    int slot = U.pullBlockSlot();
                    if (slot < 0) return;
                    int prev = U.selected();
                    U.select(slot);
                    boolean ok = U.placeAt(c);
                    U.select(prev);
                    if (ok) return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Auto Cart
    /** Khi ban cung/crossbow xuong dat gan ban: tu dat ray roi dat xe mo TNT len tren. */
    public static final class AutoCart extends Module {
        private final Set<Integer> done = new HashSet<>();
        private int bowTicks;
        private BlockPos railPos;
        private int wait;

        public AutoCart() {
            super("Auto Cart", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            done.clear();
            railPos = null;
            bowTicks = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (railPos != null) {
                if (--wait > 0) return;
                int cart = U.hotbar(Items.TNT_MINECART);
                if (cart >= 0 && mc.level.getBlockState(railPos).is(net.minecraft.tags.BlockTags.RAILS)) {
                    int prev = U.selected();
                    U.select(cart);
                    U.useOn(railPos, Direction.UP, InteractionHand.MAIN_HAND);
                    U.select(prev);
                }
                railPos = null;
                return;
            }
            if (mc.player.getMainHandItem().is(Items.BOW) || mc.player.getMainHandItem().is(Items.CROSSBOW)) bowTicks = 60;
            else if (bowTicks > 0) bowTicks--;
            if (bowTicks <= 0) return;
            if (done.size() > 200) done.clear();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e.getType() != EntityType.ARROW || done.contains(e.getId())) continue;
                if (e.tickCount < 3 || e.getDeltaMovement().lengthSqr() > 0.0025) continue;
                if (mc.player.distanceTo(e) > 6) continue;
                done.add(e.getId());
                BlockPos p = BlockPos.containing(e.position());
                BlockPos rp = mc.level.getBlockState(p).isAir() ? p : p.above();
                if (!mc.level.getBlockState(rp).isAir()) continue;
                BlockPos below = rp.below();
                if (!mc.level.getBlockState(below).isFaceSturdy(mc.level, below, Direction.UP)) continue;
                if (!U.inReach(rp, 4.8)) continue;
                int rail = U.hotbar(Items.RAIL);
                if (rail < 0) continue;
                int prev = U.selected();
                U.select(rail);
                boolean ok = U.useOn(below, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                if (ok) {
                    railPos = rp;
                    wait = 2;
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------ Safe Anchor
    /** Nhu Anchor Macro nhung dat them 1 khoi phat sang truoc mat anchor de do sat thuong. */
    public static final class SafeAnchor extends Module {
        private final Setting delay = num("Delay", 2, 1, 10);
        private final Setting explodeSlot = num("ExplodeSlot", 1, 1, 9);
        private int t;
        private boolean shield;
        private boolean charged;

        public SafeAnchor() {
            super("Safe Anchor", Category.COMBAT);
        }

        private void reset() {
            shield = false;
            charged = false;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) {
                reset();
                return;
            }
            if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) {
                reset();
                return;
            }
            BlockPos p = br.getBlockPos();
            BlockState s = mc.level.getBlockState(p);
            if (!s.is(Blocks.RESPAWN_ANCHOR) || !mc.options.keyUse.isDown()) {
                reset();
                return;
            }
            if (++t < delay.i()) return;
            t = 0;
            int prev = U.selected();
            int glow = U.hotbar(Items.GLOWSTONE);
            Direction face = br.getDirection();
            if (!shield) {
                shield = true;
                BlockPos front = p.relative(face);
                if (glow >= 0 && mc.level.getBlockState(front).isAir() && face != Direction.UP && face != Direction.DOWN) {
                    U.select(glow);
                    U.placeAt(front);
                    U.select(prev);
                    return;
                }
            }
            int charge = s.getValue(RespawnAnchorBlock.CHARGE);
            if (charge == 0 && !charged) {
                if (glow < 0) return;
                U.select(glow);
                U.useOn(p, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                charged = true;
            } else if (charge > 0) {
                U.select(explodeSlot.i() - 1);
                U.useOn(p, Direction.UP, InteractionHand.MAIN_HAND);
                U.select(prev);
                reset();
            }
        }
    }
}
