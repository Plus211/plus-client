package dev.plus.client.core;

/** Gia tri chia se giua module va mixin (nhe, khong can tham chieu module). */
public final class Hooks {
    private Hooks() {}

    public static volatile double hitbox = 0;
    public static volatile int swingDuration = -1;
    public static volatile boolean kbOn = false;
    public static volatile double kbH = 1.0;
    public static volatile double kbV = 1.0;
}
