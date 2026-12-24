package dev.plus.client.core;

import java.util.Set;

/**
 * Quy tac uu tien o hotbar. Nhieu module doi o dang cam; phan lon doi roi tra lai ngay trong cung 1 tick (an toan),
 * nhung mot so module giu o khac qua nhieu tick (Auto Eat, Auto Double Hand, Mace Change, AH Sell).
 * Module giu o phai lock(); trong luc do cac module khac thuoc USERS bi bo qua (khong tick/khong xu ly don danh).
 */
public final class Slots {
    private Slots() {}

    /** Cac module co doi o hotbar (kiem ke tu source: goi U.select). */
    public static final Set<String> USERS = Set.of(
            "Scaffold", "Auto Tool", "Auto Eat", "AH Sell", "Anchor Aura", "Anchor Macro", "Crystal Aura",
            "Crystal Macro", "Auto Double Hand", "Key Pearl", "Shield Breaker", "Mace Change", "Auto Trap",
            "Block Safe", "Bow Cart Macro", "Safe Anchor");

    private static String owner;

    /** Xin quyen giu o hotbar qua nhieu tick. true neu duoc (hoac da la chu so huu). */
    public static boolean lock(String module) {
        if (owner == null || owner.equals(module)) {
            owner = module;
            return true;
        }
        return false;
    }

    public static void unlock(String module) {
        if (module.equals(owner)) owner = null;
    }

    public static void reset() {
        owner = null;
    }

    public static String owner() {
        return owner;
    }

    /** true neu module nay phai nhuong vi mot module khac dang giu o hotbar. */
    public static boolean mustYield(String module) {
        return owner != null && !owner.equals(module) && USERS.contains(module);
    }
}
