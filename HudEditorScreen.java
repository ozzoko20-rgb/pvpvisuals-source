package dev.pvp.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.EnumMap;
import java.util.Map;

public class HudEditorScreen extends Screen {
    private final Screen parent;
    private final Map<HudElement, int[]> rects = new EnumMap<>(HudElement.class);
    private HudElement dragging;
    private int offX, offY;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("Редактор HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal("Сбросить позиции"), b -> {
            Config.I.pos.clear();
            Config.I.save();
        }).dimensions(width / 2 - 105, height - 26, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 + 5, height - 26, 100, 20).build());
    }

    @Override
    public void close() {
        Config.I.save();
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x66000000);
        rects.clear();
        for (HudElement e : HudElement.values()) {
            if (!e.enabled()) continue;
            int x = e.x(width, height), y = e.y(width, height);
            int[] s = Hud.draw(ctx, client, e, x, y, true);
            if (s == null) continue;
            rects.put(e, new int[]{x, y, s[0], s[1]});
            boolean hot = e == dragging || (dragging == null && mx >= x && mx < x + s[0] && my >= y && my < y + s[1]);
            if (hot) ctx.drawBorder(x - 1, y - 1, s[0] + 2, s[1] + 2, 0xFFFFFF55);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "Перетаскивайте элементы мышью", width / 2, 8, 0xFFFFFF);
        super.render(ctx, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;
        for (Map.Entry<HudElement, int[]> en : rects.entrySet()) {
            int[] r = en.getValue();
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                dragging = en.getKey();
                offX = (int) mx - r[0];
                offY = (int) my - r[1];
            }
        }
        return dragging != null;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) {
            int nx = Math.max(0, Math.min(width - 20, (int) mx - offX));
            int ny = Math.max(0, Math.min(height - 20, (int) my - offY));
            dragging.set(nx, ny);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) {
            dragging = null;
            Config.I.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }
}
