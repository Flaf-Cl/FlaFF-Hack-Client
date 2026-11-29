package dev.bypass.client.module;

/** Listed in the GUI, cannot be enabled until it is implemented. */
public final class PlannedModule extends Module {
    public PlannedModule(String id, String name, String description) {
        super(id, name, description);
    }

    @Override
    public boolean isImplemented() { return false; }
}
