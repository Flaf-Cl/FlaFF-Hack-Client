package dev.bypass.client.module;

import dev.bypass.client.module.impl.AimAssist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();

    private ModuleManager() {}

    public static void init() {
        if (!MODULES.isEmpty()) return;
        MODULES.add(new PlannedModule("trigger", "Trigger", "Attacks when the crosshair is on a target."));
        MODULES.add(new AimAssist());
        MODULES.add(new PlannedModule("elytra_target", "Elytra Target", "Elytra-specific target handling."));
        MODULES.add(new PlannedModule("elytra_booster", "Elytra Booster", "Elytra speed handling."));
        MODULES.add(new PlannedModule("name_hider", "Name Hider", "Replaces displayed names."));
    }

    public static List<Module> all() { return Collections.unmodifiableList(MODULES); }

    public static <T extends Module> T get(Class<T> type) {
        for (Module m : MODULES) {
            if (type.isInstance(m)) return type.cast(m);
        }
        throw new IllegalStateException("Module not registered: " + type.getName());
    }
}
