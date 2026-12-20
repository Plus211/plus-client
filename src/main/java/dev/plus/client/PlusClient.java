package dev.plus.client;

import dev.plus.client.core.Config;
import dev.plus.client.core.Module;
import dev.plus.client.core.ModuleManager;
import dev.plus.client.gui.ClickGui;
import dev.plus.client.util.Draw;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PlusClient implements ClientModInitializer {
    public static ModuleManager modules;
    private static boolean prevKey;
    private static final boolean[] prevBind = new boolean[GLFW.GLFW_KEY_LAST + 1];
    private static final boolean[] curBind = new boolean[GLFW.GLFW_KEY_LAST + 1];
    private static int frames;
    private static int fpsValue;
    private static long fpsStart = System.currentTimeMillis();

    public static int fps() {
        return fpsValue;
    }
    private static final List<Object[]> toasts = new ArrayList<>();

    public static void toast(String msg) {
        synchronized (toasts) {
            toasts.add(new Object[]{msg, System.currentTimeMillis() + 3500L});
            if (toasts.size() > 4) toasts.remove(0);
        }
    }

    @Override
    public void onInitializeClient() {
        modules = new ModuleManager();
        Config.load(modules);

        ClientTickEvents.END_CLIENT_TICK.register(PlusClient::tick);
        HudRenderCallback.EVENT.register((g, delta) -> hud(g, delta.getGameTimeDeltaPartialTick(true)));
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> Config.save(modules));

        // Truoc moi don danh cua nguoi choi: cho cac module dang bat xu ly
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft mc = Minecraft.getInstance();
            if (player == mc.player) {
                for (Module m : modules.all) {
                    if (!m.enabled) continue;
                    try {
                        m.onAttack(entity);
                    } catch (Throwable t) {
                        t.printStackTrace();
                        m.enabled = false;
                        toast(m.name + " loi: " + t.getClass().getSimpleName() + " (xem latest.log)");
                    }
                }
            }
            return InteractionResult.PASS;
        });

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

        // Phim tat cho tung module (bam 1 lan = bat/tat)
        Arrays.fill(curBind, false);
        for (Module m : modules.all) {
            if (m.bind > 0 && m.bind <= GLFW.GLFW_KEY_LAST && win != 0) {
                curBind[m.bind] = GLFW.glfwGetKey(win, m.bind) == GLFW.GLFW_PRESS;
            }
        }
        if (mc.screen == null && mc.player != null) {
            for (Module m : modules.all) {
                if (m.bind > 0 && m.bind <= GLFW.GLFW_KEY_LAST && curBind[m.bind] && !prevBind[m.bind]) {
                    m.toggle();
                    toast(m.name + (m.enabled ? " ON" : " OFF"));
                }
            }
        }
        System.arraycopy(curBind, 0, prevBind, 0, curBind.length);

        if (mc.player == null || mc.level == null) return;
        for (Module m : modules.all) {
            if (!m.enabled) continue;
            try {
                m.onTick();
            } catch (Throwable t) {
                t.printStackTrace();
                m.enabled = false;
                toast(m.name + " loi: " + t.getClass().getSimpleName() + " (xem latest.log)");
            }
        }
    }

    private static void hud(GuiGraphics g, float pt) {
        Minecraft mc = Minecraft.getInstance();
        frames++;
        long nowMs = System.currentTimeMillis();
        if (nowMs - fpsStart >= 1000) {
            fpsValue = frames;
            frames = 0;
            fpsStart = nowMs;
        }
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        List<Module> on = new ArrayList<>();
        for (Module m : modules.all) {
            if (!m.enabled) continue;
            if (m.category != dev.plus.client.core.Category.HUD) on.add(m);
            try {
                m.onHud(g, pt);
            } catch (Throwable t) {
                t.printStackTrace();
                m.enabled = false;
                toast(m.name + " loi: " + t.getClass().getSimpleName() + " (xem latest.log)");
            }
        }
        on.sort((a, b) -> Draw.width(b.name) - Draw.width(a.name));
        int sw = mc.getWindow().getGuiScaledWidth();

        // watermark
        Draw.rr(g, 4, 4, Draw.width("Plus Client") + 10, 14, 5, 0x88221844);
        Draw.text(g, "Plus Client", 9, 7, 0xFFFFFFFF);

        int y = 4;
        for (Module m : on) {
            int w = Draw.width(m.name) + 10;
            Draw.rr(g, sw - w - 4, y, w, 13, 5, 0x88221844);
            g.fill(sw - 6, y + 2, sw - 4, y + 11, 0xFFB48CFF);
            Draw.text(g, m.name, sw - w - 4 + 5, y + 3, 0xFFFFFFFF);
            y += 15;
        }

        // thong bao
        long now = System.currentTimeMillis();
        synchronized (toasts) {
            toasts.removeIf(o -> (long) o[1] < now);
            int ty = 24;
            for (Object[] o : toasts) {
                String s = (String) o[0];
                int w = Draw.width(s) + 12;
                int x = (sw - w) / 2;
                Draw.rr(g, x, ty, w, 14, 6, 0xAA221844);
                Draw.text(g, s, x + 6, ty + 3, 0xFFFFFFFF);
                ty += 17;
            }
        }
    }
}
