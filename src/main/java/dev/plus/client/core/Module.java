package dev.plus.client.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    protected static final Minecraft mc = Minecraft.getInstance();

    public final String name;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    /** ma phim GLFW de bat/tat module (0 = khong gan) */
    public int bind;
    public String desc = "";
    /** gia tri 0..1 de lam hieu ung bat/tat trong GUI */
    public float anim;

    protected Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    protected Setting num(String n, double def, double min, double max) {
        Setting s = new Setting(n, def, min, max, false);
        settings.add(s);
        return s;
    }

    protected Setting bool(String n, boolean def) {
        Setting s = new Setting(n, def ? 1 : 0, 0, 1, true);
        settings.add(s);
        return s;
    }

    protected Setting mode(String n, int def, String... modes) {
        Setting s = new Setting(n, def, 0, modes.length - 1, false, modes);
        settings.add(s);
        return s;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean e) {
        if (e == enabled) return;
        enabled = e;
        try {
            if (e) onEnable();
            else onDisable();
        } catch (Throwable t) {
            enabled = false;
            t.printStackTrace();
        }
    }

    protected void toast(String msg) {
        dev.plus.client.PlusClient.toast(msg);
    }

    public void onEnable() {}

    public void onDisable() {}

    public void onTick() {}

    public void onHud(GuiGraphics g, float partial) {}

    /** goi truoc khi nguoi choi danh mot thuc the (chi khi module dang bat) */
    public void onAttack(Entity target) {}
}
