package dev.plus.client.core;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Luu/doc cai dat module, phim tat va trang thai GUI (khong luu trang thai bat/tat de an toan). */
public final class Config {
    private Config() {}

    public static int guiCat = 0;
    public static String guiModule = "";

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("plusclient.properties");
    }

    private static String key(Module m, Setting s) {
        return (m.name + "." + s.name).replace(' ', '_');
    }

    private static String bindKey(Module m) {
        return ("bind." + m.name).replace(' ', '_');
    }

    public static void load(ModuleManager mm) {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(f)) {
                p.load(in);
            }
            for (Module m : mm.all) {
                for (Setting s : m.settings) {
                    String v = p.getProperty(key(m, s));
                    if (v == null) continue;
                    try {
                        s.value = Math.max(s.min, Math.min(s.max, Double.parseDouble(v)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                String b = p.getProperty(bindKey(m));
                if (b != null) {
                    try {
                        m.bind = Integer.parseInt(b);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            String gm = p.getProperty("gui.module");
            if (gm != null) guiModule = gm;
            String c = p.getProperty("gui.cat");
            if (c != null) {
                try {
                    guiCat = Math.max(0, Math.min(Category.values().length - 1, Integer.parseInt(c)));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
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
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "Plus Client settings");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
