package dev.bypass.client.gui;

import dev.bypass.client.Config;
import dev.bypass.client.module.Module;
import dev.bypass.client.module.ModuleManager;
import dev.bypass.client.module.impl.AimAssist;
import dev.bypass.client.setting.BooleanSetting;
import dev.bypass.client.setting.NumberSetting;
import dev.bypass.client.setting.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class ClickGui extends Screen {
    private static final int LIST_W = 130, TITLE_H = 22, ROW = 20, CELL_H = 26, CELL_HIT_H = 20, PAD = 8, PILL_W = 34;
    private static Module selected;

    private NumberSetting dragging;
    private int dragCellX, dragCellW;

    public ClickGui() {
        super(Text.literal("Bypass"));
        if (selected == null) selected = ModuleManager.get(AimAssist.class);
    }

    @Override
    public boolean shouldPause() { return false; }

    // ---- layout ---------------------------------------------------------------------------------

    private int panelW() { return Math.min(520, width - 16); }
    private int panelH() { return Math.min(250, height - 16); }
    private int left() { return (width - panelW()) / 2; }
    private int top() { return (height - panelH()) / 2; }
    private int areaX() { return left() + LIST_W + PAD; }
    private int areaW() { return left() + panelW() - PAD - areaX(); }
    private int cellW() { return (areaW() - PAD) / 2; }
    private int cellX(int i) { return areaX() + (i % 2) * (cellW() + PAD); }
    private int cellY(int i) { return top() + TITLE_H + PAD + 34 + (i / 2) * CELL_H; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- rendering ------------------------------------------------------------------------------

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0x80000000);
        int x = left(), y = top(), w = panelW(), h = panelH();

        c.fill(x, y, x + w, y + h, 0xF0161820);
        c.fill(x, y, x + w, y + TITLE_H, 0xFF23262F);
        c.drawText(textRenderer, "Bypass", x + PAD, y + 7, 0xFFFFFFFF, true);

        int ry = y + TITLE_H + PAD;
        for (Module m : ModuleManager.all()) {
            boolean sel = m == selected;
            c.fill(x + PAD, ry, x + LIST_W, ry + ROW - 2, sel ? 0xFF2F3340 : 0xFF1D2028);
            c.drawText(textRenderer, m.name, x + PAD + 4, ry + 6, 0xFFFFFFFF, true);

            String pill;
            int pillColor;
            if (!m.isImplemented()) { pill = "N/A"; pillColor = 0xFF6B6F7A; }
            else if (m.isEnabled()) { pill = "ON"; pillColor = 0xFF4CD27A; }
            else { pill = "OFF"; pillColor = 0xFFB0B4BF; }
            c.drawText(textRenderer, pill, x + LIST_W - textRenderer.getWidth(pill) - 4, ry + 6, pillColor, true);
            ry += ROW;
        }

        if (selected != null) renderSettings(c);
    }

    private void renderSettings(DrawContext c) {
        int ax = areaX();
        int hy = top() + TITLE_H + PAD;
        c.drawText(textRenderer, selected.name, ax, hy, 0xFFFFFFFF, true);
        String desc = selected.isImplemented() ? selected.description : "Not implemented yet.";
        c.drawText(textRenderer, textRenderer.trimToWidth(desc, areaW()), ax, hy + 12, 0xFF9AA0AE, false);

        List<Setting> list = selected.settings;
        for (int i = 0; i < list.size(); i++) {
            Setting s = list.get(i);
            int cx = cellX(i), cy = cellY(i), cw = cellW();
            if (s instanceof BooleanSetting b) {
                c.fill(cx, cy, cx + cw, cy + CELL_HIT_H, b.get() ? 0xFF2E7D4F : 0xFF2A2D36);
                String state = b.get() ? "ON" : "OFF";
                c.drawText(textRenderer, textRenderer.trimToWidth(b.label, cw - 30), cx + 4, cy + 6, 0xFFFFFFFF, true);
                c.drawText(textRenderer, state, cx + cw - textRenderer.getWidth(state) - 4, cy + 6, 0xFFFFFFFF, true);
            } else if (s instanceof NumberSetting n) {
                String text = n.label + ": " + n.display();
                c.drawText(textRenderer, textRenderer.trimToWidth(text, cw), cx, cy, 0xFFFFFFFF, true);
                c.fill(cx, cy + 12, cx + cw, cy + 18, 0xFF2A2D36);
                c.fill(cx, cy + 12, cx + (int) (cw * n.fraction()), cy + 18, 0xFF4F8EF7);
            }
        }
    }

    // ---- input ----------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);

        int ry = top() + TITLE_H + PAD;
        for (Module m : ModuleManager.all()) {
            if (inside(mx, my, left() + PAD, ry, LIST_W - PAD, ROW - 2)) {
                if (m.isImplemented() && mx >= left() + LIST_W - PILL_W) m.toggle();
                selected = m;
                return true;
            }
            ry += ROW;
        }

        if (selected != null) {
            List<Setting> list = selected.settings;
            for (int i = 0; i < list.size(); i++) {
                int cx = cellX(i), cy = cellY(i), cw = cellW();
                if (!inside(mx, my, cx, cy, cw, CELL_HIT_H)) continue;
                Setting s = list.get(i);
                if (s instanceof BooleanSetting b) {
                    b.toggle();
                } else if (s instanceof NumberSetting n) {
                    dragging = n;
                    dragCellX = cx;
                    dragCellW = cw;
                    applySlider(mx);
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null && button == 0) {
            applySlider(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) dragging = null;
        return super.mouseReleased(mx, my, button);
    }

    private void applySlider(double mx) {
        if (dragging == null || dragCellW <= 0) return;
        double frac = Math.max(0.0, Math.min(1.0, (mx - dragCellX) / dragCellW));
        dragging.set(dragging.min + frac * (dragging.max - dragging.min));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        dragging = null;
        Config.save();
    }
}
