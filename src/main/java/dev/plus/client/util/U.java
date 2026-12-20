package dev.plus.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class U {
    private U() {}

    public static final Minecraft mc = Minecraft.getInstance();

    public static boolean ready() {
        return mc.player != null && mc.level != null && mc.gameMode != null && mc.player.connection != null;
    }

    public static List<Player> enemies(double range) {
        List<Player> out = new ArrayList<>();
        for (Player p : mc.level.players()) {
            if (p == mc.player || p.isDeadOrDying() || p.isSpectator()) continue;
            if (mc.player.distanceTo(p) <= range) out.add(p);
        }
        out.sort(Comparator.comparingDouble(e -> mc.player.distanceToSqr(e)));
        return out;
    }

    public static void face(Vec3 t) {
        Vec3 e = mc.player.getEyePosition();
        double dx = t.x - e.x, dy = t.y - e.y, dz = t.z - e.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, h));
        mc.player.setYRot(yaw);
        mc.player.setXRot(Mth.clamp(pitch, -90f, 90f));
    }

    public static void attack(Entity e) {
        mc.gameMode.attack(mc.player, e);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    public static boolean cooldown(float min) {
        return mc.player.getAttackStrengthScale(0.5f) >= min;
    }

    public static int hotbar(Item it) {
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(it)) return i;
        return -1;
    }

    public static int inv(Item it) {
        for (int i = 0; i < 36; i++) if (mc.player.getInventory().getItem(i).is(it)) return i;
        return -1;
    }

    public static int selected() {
        return mc.player.getInventory().getSelectedSlot();
    }

    public static void select(int slot) {
        if (slot >= 0 && slot < 9) mc.player.getInventory().setSelectedSlot(slot);
    }

    /** chi so slot trong menu inventory cua nguoi choi */
    public static int menuSlot(int invIndex) {
        return invIndex < 9 ? 36 + invIndex : invIndex;
    }

    public static void swapWith(int menuSlot, int button) {
        mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, menuSlot, button, ClickType.SWAP, mc.player);
    }

    public static boolean useOn(BlockPos base, Direction face, InteractionHand hand) {
        Vec3 hit = Vec3.atCenterOf(base).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        BlockHitResult r = new BlockHitResult(hit, face, base, false);
        boolean ok = mc.gameMode.useItemOn(mc.player, hand, r).consumesAction();
        if (ok) mc.player.swing(hand);
        return ok;
    }

    public static boolean inReach(BlockPos p, double reach) {
        return mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(p)) <= reach;
    }

    /** Dat 1 block tai pos bang vat pham dang cam, tu tim mat tua. */
    public static boolean placeAt(BlockPos pos) {
        if (!mc.level.getBlockState(pos).canBeReplaced()) return false;
        Direction[] order = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP};
        for (Direction d : order) {
            BlockPos n = pos.relative(d);
            BlockState s = mc.level.getBlockState(n);
            if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) continue;
            if (useOn(n, d.getOpposite(), InteractionHand.MAIN_HAND)) return true;
        }
        return false;
    }

    private static boolean usableBlock(ItemStack s) {
        if (s.isEmpty() || !(s.getItem() instanceof BlockItem)) return false;
        return !(s.is(Items.COBWEB) || s.is(Items.TNT) || s.is(Items.SAND) || s.is(Items.RED_SAND)
                || s.is(Items.GRAVEL) || s.is(Items.ANVIL));
    }

    /** slot hotbar co block dung duoc (-1 neu khong co) */
    public static int blockSlot() {
        for (int i = 0; i < 9; i++) if (usableBlock(mc.player.getInventory().getItem(i))) return i;
        return -1;
    }

    /** nhu blockSlot nhung neu hotbar het thi keo 1 loai block tu kho do vao o 9 */
    public static int pullBlockSlot() {
        int h = blockSlot();
        if (h >= 0) return h;
        for (int i = 9; i < 36; i++) {
            if (usableBlock(mc.player.getInventory().getItem(i))) {
                swapWith(menuSlot(i), 8);
                return 8;
            }
        }
        return -1;
    }
}
