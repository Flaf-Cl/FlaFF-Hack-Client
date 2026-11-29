package dev.bypass.client;

import dev.bypass.client.module.Module;
import dev.bypass.client.module.ModuleManager;
import dev.bypass.client.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Config {
    private Config() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("bypass.properties");
    }

    public static void load() {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file())) {
            p.load(in);
        } catch (IOException e) {
            return; // first run: defaults stay
        }
        for (Module m : ModuleManager.all()) {
            for (Setting s : m.settings) {
                String v = p.getProperty(m.id + "." + s.id);
                if (v != null) s.deserialize(v);
            }
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Module m : ModuleManager.all()) {
            for (Setting s : m.settings) {
                p.setProperty(m.id + "." + s.id, s.serialize());
            }
        }
        try (OutputStream out = Files.newOutputStream(file())) {
            p.store(out, "Bypass settings");
        } catch (IOException ignored) {
            // settings simply won't persist this time
        }
    }
}
