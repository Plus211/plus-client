package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.core.Slots;
import dev.plus.client.util.U;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class UtilityModules {
    private UtilityModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new Scaffold());
        l.add(new AutoTool());
        l.add(new AutoEat());
        l.add(new StorageStealer());
        l.add(new PlayerDetection());
        l.add(new HideScoreboard());
        l.add(new CoordSnapper());
        l.add(new AhSell());
        return l;
    }

    // ------------------------------------------------------------------ Scaffold
    public static final class Scaffold extends Module {
        public Scaffold() {
            super("Scaffold", Category.UTILITY);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            BlockPos below = mc.player.blockPosition().below();
            if (!mc.level.getBlockState(below).canBeReplaced()) return;
            int slot = -1;
            for (int i = 0; i < 9; i++) {
                ItemStack s = mc.player.getInventory().getItem(i);
                if (!s.isEmpty() && s.getItem() instanceof BlockItem) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) return;
            for (Direction d : Direction.values()) {
                if (d == Direction.UP) continue;
                BlockPos n = below.relative(d);
                if (mc.level.getBlockState(n).isAir() || !mc.level.getFluidState(n).isEmpty()) continue;
                int prev = U.selected();
                U.select(slot);
                U.useOn(n, d.getOpposite(), InteractionHand.MAIN_HAND);
                U.select(prev);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ Auto Tool
    public static final class AutoTool extends Module {
        public AutoTool() {
            super("Auto Tool", Category.UTILITY);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (!mc.options.keyAttack.isDown()) return;
            if (!(mc.hitResult instanceof BlockHitResult br) || br.getType() != HitResult.Type.BLOCK) return;
            BlockState s = mc.level.getBlockState(br.getBlockPos());
            int best = -1;
            float bs = 1.0f;
            for (int i = 0; i < 9; i++) {
                float sp = mc.player.getInventory().getItem(i).getDestroySpeed(s);
                if (sp > bs) {
                    bs = sp;
                    best = i;
                }
            }
            if (best >= 0 && best != U.selected()) U.select(best);
        }
    }

    // ------------------------------------------------------------------ Auto Eat
    public static final class AutoEat extends Module {
        private final Setting hunger = num("Hunger", 14, 1, 19);
        private boolean eating;
        private int prev = -1;
        private int ticks;

        public AutoEat() {
            super("Auto Eat", Category.UTILITY);
        }

        private void stop() {
            if (eating) mc.options.keyUse.setDown(false);
            if (prev >= 0) U.select(prev);
            prev = -1;
            eating = false;
            ticks = 0;
            Slots.unlock(name);
        }

        @Override
        public void onDisable() {
            if (mc.player != null) stop();
        }

        @Override
        public void onWorldChange() {
            prev = -1;
            eating = false;
            ticks = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (mc.screen != null) {
                if (eating) stop();
                return;
            }
            int food = mc.player.getFoodData().getFoodLevel();
            if (eating) {
                if (++ticks > 45 || food >= 20) stop();
                return;
            }
            if (food > hunger.i() || mc.player.isUsingItem()) return;
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getItem(i).has(DataComponents.FOOD)) {
                    if (!Slots.lock(name)) return;
                    prev = U.selected();
                    U.select(i);
                    mc.options.keyUse.setDown(true);
                    eating = true;
                    ticks = 0;
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Storage Stealer (quick loot)
    public static final class StorageStealer extends Module {
        private final Setting delay = num("Delay", 1, 1, 10);
        private int t;

        public StorageStealer() {
            super("Storage Stealer", Category.UTILITY);
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (!(mc.screen instanceof AbstractContainerScreen<?>) || mc.screen instanceof InventoryScreen) return;
            AbstractContainerMenu menu = mc.player.containerMenu;
            if (menu == mc.player.inventoryMenu) return;
            int containerSlots = menu.slots.size() - 36;
            if (containerSlots <= 0) return;
            if (++t < delay.i()) return;
            t = 0;
            for (int i = 0; i < containerSlots; i++) {
                if (!menu.getSlot(i).getItem().isEmpty()) {
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, mc.player);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ Player Detection
    public static final class PlayerDetection extends Module {
        private final Setting range = num("Range", 64, 8, 200);
        private Set<Integer> known = new HashSet<>();
        private int t;

        public PlayerDetection() {
            super("Player Detection", Category.UTILITY);
        }

        @Override
        public void onDisable() {
            known.clear();
        }

        @Override
        public void onWorldChange() {
            known.clear();
        }

        @Override
        public void onTick() {
            if (!U.ready()) return;
            if (++t < 10) return;
            t = 0;
            Set<Integer> now = new HashSet<>();
            for (Player p : mc.level.players()) {
                if (p == mc.player) continue;
                double d = mc.player.distanceTo(p);
                if (d > range.d()) continue;
                now.add(p.getId());
                if (!known.contains(p.getId())) {
                    toast(p.getName().getString() + " (" + String.format(Locale.ROOT, "%.0f", d) + "m)");
                }
            }
            known = now;
        }
    }

    // ------------------------------------------------------------------ Hide Scoreboard
    public static final class HideScoreboard extends Module {
        private Objective saved;

        public HideScoreboard() {
            super("Hide Scoreboard", Category.UTILITY);
        }

        @Override
        public void onWorldChange() {
            saved = null; // Objective cu thuoc world cu, khong duoc dung lai
        }

        @Override
        public void onTick() {
            if (mc.level == null) return;
            Scoreboard sb = mc.level.getScoreboard();
            Objective o = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (o != null) {
                saved = o;
                sb.setDisplayObjective(DisplaySlot.SIDEBAR, null);
            }
        }

        @Override
        public void onDisable() {
            if (saved != null && mc.level != null) {
                mc.level.getScoreboard().setDisplayObjective(DisplaySlot.SIDEBAR, saved);
            }
            saved = null;
        }
    }

    // ------------------------------------------------------------------ Coord Snapper
    public static final class CoordSnapper extends Module {
        public CoordSnapper() {
            super("Coord Snapper", Category.UTILITY);
        }

        @Override
        public void onTick() {
            if (mc.player != null) {
                String s = String.format(Locale.ROOT, "%d %d %d", (int) Math.floor(mc.player.getX()),
                        (int) Math.floor(mc.player.getY()), (int) Math.floor(mc.player.getZ()));
                mc.keyboardHandler.setClipboard(s);
                toast("Da copy toa do: " + s);
            }
            setEnabled(false);
        }
    }

    // ------------------------------------------------------------------ AH Sell (Donut)
    public static final class AhSell extends Module {
        private final Setting price = num("Price", 1000, 1, 1000000);
        private final Setting delay = num("Delay", 10, 2, 40);
        private int slot;
        private int t;
        private int orig = -1;

        public AhSell() {
            super("AH Sell", Category.DONUT);
        }

        @Override
        public void onEnable() {
            slot = 0;
            t = 0;
            orig = mc.player != null ? U.selected() : -1;
        }

        @Override
        public void onDisable() {
            if (orig >= 0 && mc.player != null) U.select(orig);
            orig = -1;
        }

        @Override
        public void onWorldChange() {
            slot = 0;
            t = 0;
            orig = -1;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (!Slots.lock(name)) {
                toast("AH Sell: dang co module khac giu o hotbar");
                setEnabled(false);
                return;
            }
            if (++t < delay.i()) return;
            t = 0;
            while (slot < 9 && mc.player.getInventory().getItem(slot).isEmpty()) slot++;
            if (slot >= 9) {
                toast("AH Sell xong");
                setEnabled(false);
                return;
            }
            U.select(slot);
            mc.player.connection.sendCommand("ah sell " + price.i());
            slot++;
        }
    }
}
