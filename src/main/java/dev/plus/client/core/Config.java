package dev.plus.client.core;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Luu/doc gia tri cai dat cua module (khong luu trang thai bat/tat de an toan). */
public final class Config {
    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("plusclient.properties");
    }

    private static String key(Module m, Setting s) {
        return (m.name + "." + s.name).replace(' ', '_');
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
            }
            try (OutputStream out = Files.newOutputStream(file())) {
                p.store(out, "Plus Client settings");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
