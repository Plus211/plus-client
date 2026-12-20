package dev.plus.client.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    protected static final Minecraft mc = Minecraft.getInstance();

    public final String name;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;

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
}
