package dev.plus.client.core;

public enum Category {
    COMBAT("Combat"),
    DONUT("Donut"),
    VISUAL("Visual");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}
