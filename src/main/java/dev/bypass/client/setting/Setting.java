package dev.bypass.client.setting;

public abstract class Setting {
    public final String id;
    public final String label;

    protected Setting(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public abstract String serialize();

    public abstract void deserialize(String s);
}
