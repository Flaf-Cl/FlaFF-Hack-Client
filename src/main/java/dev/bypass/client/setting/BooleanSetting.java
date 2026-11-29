package dev.bypass.client.setting;

public final class BooleanSetting extends Setting {
    private boolean value;

    public BooleanSetting(String id, String label, boolean def) {
        super(id, label);
        this.value = def;
    }

    public boolean get() { return value; }

    public void set(boolean v) { value = v; }

    public void toggle() { value = !value; }

    @Override public String serialize() { return Boolean.toString(value); }

    @Override public void deserialize(String s) {
        if ("true".equalsIgnoreCase(s)) value = true;
        else if ("false".equalsIgnoreCase(s)) value = false;
    }
}
