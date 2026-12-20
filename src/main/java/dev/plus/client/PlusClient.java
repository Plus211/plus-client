package dev.plus.client;

import dev.plus.client.core.Module;
import dev.plus.client.core.ModuleManager;
import dev.plus.client.gui.ClickGui;
import dev.plus.client.util.Draw;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class PlusClient implements ClientModInitializer {
    public static ModuleManager modules;
    private static boolean prevKey;

    @Override
    public void onInitializeClient() {
        modules = new ModuleManager();

        ClientTickEvents.END_CLIENT_TICK.register(PlusClient::tick);
        HudRenderCallback.EVENT.register((g, delta) -> hud(g, delta.getGameTimeDeltaPartialTick(true)));

        // Nut "Plus Client" trong menu tam dung (de mo GUI tren dien thoai khong co ban phim)
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof PauseScreen) {
                Screens.getButtons(screen).add(
                        Button.builder(Component.literal("Plus Client"), b -> client.setScreen(new ClickGui()))
                                .bounds(6, 6, 90, 20).build());
            }
        });
    }

    private static void tick(Minecraft mc) {
        long win = GLFW.glfwGetCurrentContext();
        boolean key = win != 0 && GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        if (key && !prevKey) {
            if (mc.screen instanceof ClickGui) mc.setScreen(null);
            else if (mc.screen == null && mc.player != null) mc.setScreen(new ClickGui());
        }
        prevKey = key;

        if (mc.player == null || mc.level == null) return;
        for (Module m : modules.all) {
            if (!m.enabled) continue;
            try {
                m.onTick();
            } catch (Throwable t) {
                t.printStackTrace();
                m.enabled = false;
            }
        }
    }

    private static void hud(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        List<Module> on = new ArrayList<>();
        for (Module m : modules.all) {
            if (!m.enabled) continue;
            on.add(m);
            try {
                m.onHud(g, pt);
            } catch (Throwable t) {
                t.printStackTrace();
                m.enabled = false;
            }
        }
        on.sort((a, b) -> Draw.width(b.name) - Draw.width(a.name));
        int sw = mc.getWindow().getGuiScaledWidth();
        int y = 4;
        for (Module m : on) {
            int w = Draw.width(m.name) + 10;
            Draw.rr(g, sw - w - 4, y, w, 13, 5, 0x88221844);
            g.fill(sw - 6, y + 2, sw - 4, y + 11, 0xFFB48CFF);
            Draw.text(g, m.name, sw - w - 4 + 5, y + 3, 0xFFFFFFFF);
            y += 15;
        }
    }
}
