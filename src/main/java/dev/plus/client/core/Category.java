package dev.plus.client.core;

public enum Category {
    COMBAT("Combat"),
    UTILITY("Utility"),
    ESP("ESP"),
    VISUAL("Visual"),
    DONUT("Donut"),
    HUD("HUD");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}
