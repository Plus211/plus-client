package dev.plus.client.modules;

import java.util.HashMap;
import java.util.Map;

public final class Descriptions {
    private Descriptions() {}

    private static final Map<String, String> M = new HashMap<>();

    static {
        // Combat
        M.put("KillAura", "Tu dong danh muc tieu gan nhat");
        M.put("Anchor Aura", "Tu dat, nap va no anchor quanh doi thu");
        M.put("Anchor Macro", "Nhin anchor + giu chuot phai: nap roi no");
        M.put("Crystal Aura", "Tu dat va danh crystal quanh doi thu");
        M.put("Crystal Macro", "Cam crystal bam xuong dat: dat obsidian + crystal");
        M.put("Hitbox", "Mo rong hitbox cua nguoi choi khac");
        M.put("WTap", "Nha W ngan sau moi don danh");
        M.put("STap", "Bam S ngan sau moi don danh");
        M.put("TriggerBot", "Tu danh khi tam ngam tro vao muc tieu");
        M.put("Jump Reset", "Tu nhay khi bi danh de giam knockback");
        M.put("Knockback Displacement", "Doi thu bay trai/phai khi ban danh + phan tich KB nhan duoc");
        M.put("Hover Totem", "Re chuot vao totem trong tui: dua len tay phu");
        M.put("Double Totem", "Luon giu totem o tay phu va o hotbar");
        M.put("Inv Totem", "Mo tui: tu dua totem vao tay phu");
        M.put("Auto Double Hand", "No totem thi tu doi totem hotbar sang tay phu");
        M.put("Key Pearl", "Bam la nem 1 ender pearl roi tu tat");
        M.put("Shield Breaker", "Doi sang riu va pha khien khi doi thu chan");
        M.put("Anti Trap", "Khi bi ket: dap armor stand / xe mo chan ban");
        M.put("Mace Change", "Tu doi sang mace density/breach khi danh");
        M.put("Auto Trap", "To nhen quanh doi thu roi bao ngoai bang block");
        M.put("Block Safe", "Dat block bao quanh ban de bao ve");
        M.put("Bow Cart Macro", "Ban cung xuong dat: theo doi mui ten, dat ray + xe mo TNT");
        M.put("Safe Anchor", "Anchor macro co kiem tra an toan + khoi phat sang chan");
        // Utility
        M.put("Scaffold", "Tu dat block duoi chan khi di chuyen");
        M.put("Auto Tool", "Tu chon cong cu dao nhanh nhat");
        M.put("Auto Eat", "Tu an khi doi xuong thap");
        M.put("Storage Stealer", "Mo ruong: tu lay het do");
        M.put("Player Detection", "Bao khi co nguoi choi lai gan");
        M.put("Hide Scoreboard", "An bang diem ben phai");
        M.put("Coord Snapper", "Copy toa do hien tai vao clipboard");
        // ESP
        M.put("Skeleton ESP", "Ve bo xuong cua nguoi choi");
        M.put("Invis ESP", "Hien khung nguoi/mob dang tang hinh");
        M.put("Villager ESP", "Danh dau dan lang va zombie villager");
        M.put("Wandering ESP", "Danh dau thuong nhan lang thang");
        M.put("Llama ESP", "Danh dau llama");
        M.put("Pillager ESP", "Danh dau pillager");
        M.put("Piston ESP", "Danh dau piston");
        M.put("Beehive ESP", "Danh dau to ong");
        M.put("Dripstone ESP", "Danh dau dripstone nhon");
        M.put("Amethyst ESP", "Danh dau amethyst geode");
        // Visual
        M.put("Chams", "Vien phat sang nguoi choi xuyen tuong");
        M.put("Swing Hand", "Chinh toc do vung tay");
        M.put("Hand View", "Ha thap vi tri tay/vat pham dang cam");
        M.put("Fog", "Lop phu mau nhu suong");
        M.put("Jump Circle", "Vong tron khi nhay");
        M.put("Hat Circle", "Vong sang tren dau nguoi choi");
        M.put("Fullbright", "Sang nhu gamma cao (khong phai night vision)");
        // Donut
        M.put("Strong ESP", "Tam giac hoa Eye of Ender tim stronghold");
        M.put("Block ESP", "Danh dau quang va spawner gan day");
        M.put("Cave Analyzer", "Phan tich hang dong va quang lo thien");
        M.put("AH Sell", "Rao ban tung o hotbar bang /ah sell");
        // HUD
        M.put("FPS", "Hien so khung hinh moi giay");
        M.put("Ping", "Hien do tre ket noi");
        M.put("CPS", "Dem click trai/phai moi giay");
        M.put("Coordinates", "Hien toa do X Y Z");
        M.put("Direction HUD", "Hien huong dang nhin");
        M.put("Armor HUD", "Hien do ben giap");
        M.put("Potion HUD", "Hien hieu ung thuoc va thoi gian");
        M.put("Keystrokes", "Hien phim WASD / Space dang bam");
        M.put("Session Info", "Thoi gian choi va so lan chet");
        M.put("Combo Counter", "Dem chuoi don danh lien tiep");
        M.put("Target HUD", "Hien mau, giap, khoang cach muc tieu");
        M.put("Biome Display", "Hien ten biome dang dung");
        M.put("World Time", "Hien gio trong the gioi");
        M.put("Weather HUD", "Hien thoi tiet");
        M.put("Block Info", "Hien thong tin block dang nhin");
    }

    public static String get(String name) {
        return M.getOrDefault(name, "");
    }
}
