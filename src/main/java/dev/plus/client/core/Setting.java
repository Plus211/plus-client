package dev.plus.client.core;

public class Setting {
    public final String name;
    public final double min;
    public final double max;
    public final boolean bool;
    public double value;

    public Setting(String name, double def, double min, double max, boolean bool) {
        this.name = name;
        this.value = def;
        this.min = min;
        this.max = max;
        this.bool = bool;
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
