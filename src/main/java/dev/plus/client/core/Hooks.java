package dev.plus.client.core;

/** Gia tri chia se giua module va mixin, kem bo dem de biet mixin co thuc su duoc ap dung hay khong. */
public final class Hooks {
    private Hooks() {}

    public static volatile double hitbox = 0;
    public static volatile int swingDuration = -1;

    /** So lan handler mixin duoc goi (tang trong handler). 0 sau mot luc su dung = mixin chua duoc ap dung. */
    public static volatile long keyCalls;
    public static volatile long pickCalls;
    public static volatile long swingCalls;
}
