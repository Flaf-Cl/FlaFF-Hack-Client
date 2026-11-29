package dev.bypass.client;

import dev.bypass.client.gui.ClickGui;
import dev.bypass.client.module.Module;
import dev.bypass.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class BypassClient implements ClientModInitializer {
    private static KeyBinding openGui;
    private long lastFrameNanos = 0;

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Config.load();

        openGui = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bypass.open_gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.bypass"));

        ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
        WorldRenderEvents.START.register(ctx -> onFrame(MinecraftClient.getInstance()));
    }

    private void onTick(MinecraftClient mc) {
        while (openGui.wasPressed()) {
            if (mc.currentScreen == null) mc.setScreen(new ClickGui());
        }
        for (Module m : ModuleManager.all()) {
            if (m.isEnabled()) m.onTick(mc);
        }
    }

    private void onFrame(MinecraftClient mc) {
        long now = System.nanoTime();
        double dt = lastFrameNanos == 0 ? 0.0 : (now - lastFrameNanos) / 1.0e9;
        lastFrameNanos = now;
        if (dt <= 0.0) return;
        if (dt > 0.1) dt = 0.1;
        for (Module m : ModuleManager.all()) {
            if (m.isEnabled()) m.onFrame(mc, dt);
        }
    }
}
