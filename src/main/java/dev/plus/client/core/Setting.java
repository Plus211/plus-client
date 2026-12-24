package dev.plus.client.core;

public class Setting {
    public final String name;
    public final double min;
    public final double max;
    public final boolean bool;
    public final String[] modes;
    public final double def;
    public double value;

    public Setting(String name, double def, double min, double max, boolean bool) {
        this(name, def, min, max, bool, null);
    }

    public Setting(String name, double def, double min, double max, boolean bool, String[] modes) {
        this.name = name;
        this.def = def;
        this.value = def;
        this.min = min;
        this.max = max;
        this.bool = bool;
        this.modes = modes;
    }

    /** Dua gia tri ve mac dinh. */
    public void reset() {
        value = def;
    }

    public boolean isMode() {
        return modes != null;
    }

    public String modeName() {
        int i = Math.max(0, Math.min(modes.length - 1, i()));
        return modes[i];
    }

    public boolean on() {
        return value != 0;
    }

    public double d() {
        return value;
    }

    public int i() {
        return (int) Math.round(value);
    }

    public float f() {
        return (float) value;
    }
}
