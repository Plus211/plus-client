package dev.plus.client.modules;

import dev.plus.client.core.Category;
import dev.plus.client.core.Module;
import dev.plus.client.core.Setting;
import dev.plus.client.core.Slots;
import dev.plus.client.util.U;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

public final class PvpModules {
    private PvpModules() {}

    public static List<Module> create() {
        List<Module> l = new ArrayList<>();
        l.add(new AutoDoubleHand());
        l.add(new KeyPearl());
        l.add(new ShieldBreaker());
        l.add(new AntiTrap());
        return l;
    }

    // ------------------------------------------------------------------ Auto Double Hand
    /** Khi totem o tay phu vua no: chon totem trong hotbar va doi sang tay phu. */
    public static final class AutoDoubleHand extends Module {
        private final Setting delay = num("Delay", 1, 1, 10);
        private int t;
        private int prev = -1;

        public AutoDoubleHand() {
            super("Auto Double Hand", Category.COMBAT);
        }

        @Override
        public void onDisable() {
            prev = -1;
            t = 0;
        }

        @Override
        public void onWorldChange() {
            prev = -1;
            t = 0;
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
                t = 0;
                if (prev >= 0) {
                    U.select(prev);
                    prev = -1;
                    Slots.unlock(name);
                }
                return;
            }
            if (++t < delay.i()) return;
            t = 0;
            if (mc.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
                mc.player.connection.send(new ServerboundPlayerActionPacket(
                        ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
                return;
            }
            int slot = U.hotbar(Items.TOTEM_OF_UNDYING);
            if (slot >= 0) {
                if (prev < 0) {
                    if (!Slots.lock(name)) return;
                    prev = U.selected();
                }
                U.select(slot);
            }
        }
    }

    // ------------------------------------------------------------------ Key Pearl
    /** Bam bat module = nem 1 vien ender pearl roi tu tat (tien cho man hinh cam ung). */
    public static final class KeyPearl extends Module {
        public KeyPearl() {
            super("Key Pearl", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready()) {
                setEnabled(false);
                return;
            }
            int slot = U.hotbar(Items.ENDER_PEARL);
            if (slot < 0) {
                toast("Khong co ender pearl trong hotbar");
                setEnabled(false);
                return;
            }
            int prev = U.selected();
            U.select(slot);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            mc.player.swing(InteractionHand.MAIN_HAND);
            U.select(prev);
            setEnabled(false);
        }
    }

    // ------------------------------------------------------------------ Shield Breaker
    public static final class ShieldBreaker extends Module {
        public ShieldBreaker() {
            super("Shield Breaker", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.screen != null) return;
            if (!(mc.crosshairPickEntity instanceof Player p) || !p.isBlocking()) return;
            if (!U.cooldown(0.9f)) return;
            int axe = -1;
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getItem(i).is(ItemTags.AXES)) {
                    axe = i;
                    break;
                }
            }
            if (axe < 0) return;
            int prev = U.selected();
            U.select(axe);
            U.attack(p);
            U.select(prev);
        }
    }

    // ------------------------------------------------------------------ Anti Trap
    /** Chi hoat dong khi ban dang tong vao vat can (horizontalCollision) va khong ngoi tren xe/thu cuoi. */
    public static final class AntiTrap extends Module {
        private int t;

        public AntiTrap() {
            super("Anti Trap", Category.COMBAT);
        }

        @Override
        public void onTick() {
            if (!U.ready() || mc.player.isPassenger() || !mc.player.horizontalCollision) return;
            if (++t < 4) return;
            t = 0;
            AABB zone = mc.player.getBoundingBox().inflate(0.6);
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e.getType() != EntityType.ARMOR_STAND && e.getType() != EntityType.MINECART) continue;
                if (e == mc.player.getVehicle() || !e.getBoundingBox().intersects(zone)) continue;
                U.attack(e);
                return;
            }
        }
    }
}
