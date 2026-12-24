package dev.plus.client.util;

import dev.plus.client.PlusClient;

import java.util.HashMap;
import java.util.Map;

/** Thong bao debug / canh bao co gioi han tan suat (khong spam moi tick). */
public final class Dbg {
    private final String tag;
    private final Map<String, Long> last = new HashMap<>();

    public Dbg(String tag) {
        this.tag = tag;
    }

    /** Hien thong bao toi da 1 lan moi cooldownMs cho cung 1 key. */
    public void say(String key, String msg, long cooldownMs) {
        long now = System.currentTimeMillis();
        Long l = last.get(key);
        if (l != null && now - l < cooldownMs) return;
        if (last.size() > 64) last.clear();
        last.put(key, now);
        PlusClient.toast("[" + tag + "] " + msg);
        System.out.println("[PlusClient][" + tag + "] " + msg);
    }

    public void clear() {
        last.clear();
    }
}
