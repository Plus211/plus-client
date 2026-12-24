package dev.plus.client.core;

import dev.plus.client.PlusClient;
import dev.plus.client.gui.ClickGui;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Xu ly phim khi dang choi (khong mo man hinh nao): RShift mo GUI, phim tat bat/tat module.
 * Duoc goi tu KeyboardHandlerMixin cho moi su kien phim that cua Minecraft,
 * nen khong can doc trang thai phim bang GLFW (cach do bi loi tren Zalith/Android).
 */
public final class InputManager {
    private InputManager() {}

    public static void onKey(long window, int action, int key) {
        Hooks.keyCalls++;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (window != mc.getWindow().handle()) return;
            // chi nhan luc bam xuong: bo qua nha phim (0) va giu phim lap lai (2)
            if (action != GLFW.GLFW_PRESS) return;
            if (mc.screen != null || mc.player == null || mc.level == null) return;
            ModuleManager mm = PlusClient.modules;
            if (mm == null) return;

            if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
                mc.setScreen(new ClickGui());
                return;
            }
            for (Module m : mm.all) {
                if (m.bind != 0 && m.bind == key) {
                    m.toggle();
                    PlusClient.toast(m.name + (m.enabled ? " ON" : " OFF"));
                }
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}
