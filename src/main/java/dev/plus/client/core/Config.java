package dev.plus.client.core;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;

/**
 * Luu/doc cai dat module, phim tat va trang thai GUI (khong luu trang thai bat/tat de an toan).
 * - Ghi nguyen tu (file tam + move) va giu 1 ban sao .bak; doc loi thi thu doc .bak.
 * - Gia tri sai khong bi nuot im lang: in canh bao ra log.
 * - ALIASES: ten khoa cu -> ten khoa moi khi doi ten module/setting.
 */
public final class Config {
    private Config() {}

    public static int guiCat = 0;
    public static String guiModule = "";

    /** khoa moi -> khoa cu (de giu phim tat/cai dat khi doi ten). */
    private static final Map<String, String> ALIASES = Map.of(
            "bind.Bow_Cart_Macro", "bind.Auto_Cart");

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("plusclient.properties");
    }

    private static String key(Module m, Setting s) {
        return (m.name + "." + s.name).replace(' ', '_');
    }

    private static String bindKey(Module m) {
        return ("bind." + m.name).replace(' ', '_');
    }

    private static Properties read(Path f) throws Exception {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        }
        return p;
    }

    private static String get(Properties p, String key) {
        String v = p.getProperty(key);
        if (v == null && ALIASES.containsKey(key)) v = p.getProperty(ALIASES.get(key));
        return v;
    }

    public static void load(ModuleManager mm) {
        Path f = file();
        Path bak = f.resolveSibling("plusclient.properties.bak");
        Properties p = null;
        try {
            if (Files.exists(f)) p = read(f);
        } catch (Exception e) {
            System.err.println("[PlusClient] Config loi, thu doc ban .bak: " + e);
        }
        if (p == null) {
            try {
                if (Files.exists(bak)) p = read(bak);
            } catch (Exception e) {
                System.err.println("[PlusClient] Ban .bak cung loi: " + e);
            }
        }
        if (p == null) return;

        for (Module m : mm.all) {
            for (Setting s : m.settings) {
                String k = key(m, s);
                String v = get(p, k);
                if (v == null) continue;
                try {
                    s.value = Math.max(s.min, Math.min(s.max, Double.parseDouble(v)));
                } catch (NumberFormatException e) {
                    System.err.println("[PlusClient] Gia tri khong hop le, dung mac dinh: " + k + "=" + v);
                }
            }
            String bk = bindKey(m);
            String b = get(p, bk);
            if (b != null) {
                try {
                    m.bind = Integer.parseInt(b);
                } catch (NumberFormatException e) {
                    System.err.println("[PlusClient] Phim tat khong hop le: " + bk + "=" + b);
                }
            }
        }
        String gm = p.getProperty("gui.module");
        if (gm != null) guiModule = gm;
        String c = p.getProperty("gui.cat");
        if (c != null) {
            try {
                guiCat = Math.max(0, Math.min(Category.values().length - 1, Integer.parseInt(c)));
            } catch (NumberFormatException e) {
                System.err.println("[PlusClient] gui.cat khong hop le: " + c);
            }
        }
    }

    public static void save(ModuleManager mm) {
        try {
            Properties p = new Properties();
            for (Module m : mm.all) {
                for (Setting s : m.settings) p.setProperty(key(m, s), String.valueOf(s.value));
                p.setProperty(bindKey(m), String.valueOf(m.bind));
            }
            p.setProperty("gui.cat", String.valueOf(guiCat));
            p.setProperty("gui.module", guiModule == null ? "" : guiModule);

            Path f = file();
            Path tmp = f.resolveSibling("plusclient.properties.tmp");
            Path bak = f.resolveSibling("plusclient.properties.bak");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                p.store(out, "Plus Client settings");
            }
            if (Files.exists(f)) Files.copy(f, bak, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception e) {
            System.err.println("[PlusClient] Khong luu duoc config: " + e);
            e.printStackTrace();
        }
    }
}
