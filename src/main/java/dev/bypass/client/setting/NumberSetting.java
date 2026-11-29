package dev.bypass.client.setting;

public final class NumberSetting extends Setting {
    public final double min, max, step;
    private double value;

    public NumberSetting(String id, String label, double min, double max, double step, double def) {
        super(id, label);
        this.min = min;
        this.max = max;
        this.step = step;
        set(def);
    }

    public double get() { return value; }

    public void set(double v) {
        if (!Double.isFinite(v)) return;
        double clamped = Math.max(min, Math.min(max, v));
        double snapped = Math.round((clamped - min) / step) * step + min;
        value = Math.max(min, Math.min(max, snapped));
    }

    public double fraction() { return (value - min) / (max - min); }

    public String display() {
        int decimals = step >= 1.0 ? 0 : (step >= 0.1 ? 1 : 2);
        return String.format(java.util.Locale.ROOT, "%." + decimals + "f", value);
    }

    @Override public String serialize() { return Double.toString(value); }

    @Override public void deserialize(String s) {
        try { set(Double.parseDouble(s)); } catch (NumberFormatException ignored) { }
    }
}
