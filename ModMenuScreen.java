package dev.pvp.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** Меню мода: тёмная панель, категории слева, карточки-переключатели и ползунки справа. */
public class ModMenuScreen extends Screen {
    private enum Tab {
        RENDER("Рендер"), HUD("HUD"), COMBAT("Бой"), CROSSHAIR("Прицел"), ACCOUNTS("Аккаунты");
        final String label;
        Tab(String l) { label = l; }
    }

    private static final int ACCENT = 0xFF8B6CFF, PANEL = 0xF2101018, SIDE = 0xF20B0B12,
            CARD = 0xFF1B1B27, CARD_HOT = 0xFF252536, OFF = 0xFF3A3A4A, TEXT = 0xFFE6E6F0, DIM = 0xFF8A8A9C;
    private static final float[] ASPECTS = {1.25f, 1.33f, 1.6f, 1.78f, 2.33f};
    private static final String[] ASPECT_NAMES = {"5:4", "4:3", "16:10", "16:9", "21:9"};

    private static Tab tab = Tab.RENDER;
    private static int aspectIdx = 1;

    private final Screen parent;
    private final List<Item> items = new ArrayList<>();
    private TextFieldWidget field;
    private String status = "";
    private Item dragging;
    private float scroll, contentH;
    private final long openedAt = System.nanoTime();
    private long lastFrame = System.nanoTime();
    private float oa = 0f, dt = 0f;
    private int px, py, pw, ph, cx0, cy0, cw, cy1, flowTop;
    private static final int SIDE_W = 100;

    public ModMenuScreen(Screen parent) {
        super(Text.literal("25663Visualss"));
        this.parent = parent;
    }

    // ------------------------------------------------------------ построение
    @Override
    protected void init() {
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 250);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx0 = px + SIDE_W + 10;
        cw = pw - SIDE_W - 20;
        cy0 = py + 24;
        cy1 = py + ph - 18;
        flowTop = cy0 + (tab == Tab.ACCOUNTS ? 26 : 0);
        items.clear();
        field = null;
        scroll = 0;
        dragging = null;

        switch (tab) {
            case RENDER -> {
                toggle("Хитбоксы", () -> Config.I.hitboxes, v -> Config.I.hitboxes = v);
                toggle("Убрать огонь", () -> Config.I.removeFire, v -> Config.I.removeFire = v);
                toggle("Растяг экрана", () -> Config.I.aspectEnabled, v -> Config.I.aspectEnabled = v);
                cycle("Пресет", () -> ASPECT_NAMES[aspectIdx], () -> {
                    aspectIdx = (aspectIdx + 1) % ASPECTS.length;
                    Config.I.aspectRatio = ASPECTS[aspectIdx];
                    Config.I.aspectEnabled = true;
                });
                Item s = slider("Соотношение сторон", 0.5, 3.0, () -> Config.I.aspectRatio,
                        v -> Config.I.aspectRatio = (float) (Math.round(v * 100) / 100.0),
                        v -> String.format(Locale.ROOT, "%.2f", v));
                s.span = 2;
            }
            case HUD -> {
                toggle("Инфо (FPS/Ping)", () -> Config.I.infoHud, v -> Config.I.infoHud = v);
                toggle("Keystrokes", () -> Config.I.keystrokes, v -> Config.I.keystrokes = v);
                toggle("Броня", () -> Config.I.armorHud, v -> Config.I.armorHud = v);
                toggle("Target HUD", () -> Config.I.targetHud, v -> Config.I.targetHud = v);
                toggle("Эффекты зелий", () -> Config.I.effectsHud, v -> Config.I.effectsHud = v);
                toggle("Счётчик тотемов", () -> Config.I.totemCounter, v -> Config.I.totemCounter = v);
                toggle("Попы врагов", () -> Config.I.showPops, v -> Config.I.showPops = v);
                toggle("Статистика боя", () -> Config.I.combatStats, v -> Config.I.combatStats = v);
                toggle("Анимации HUD", () -> Config.I.hudAnim, v -> Config.I.hudAnim = v);
                slider("Скорость анимации", 0.5, 3.0, () -> Config.I.animSpeed,
                        v -> Config.I.animSpeed = (float) v, v -> String.format(Locale.ROOT, "%.1fx", v));
                cycle("Цвет HUD", () -> Config.COLOR_NAMES[Math.floorMod(Config.I.hudColor, Config.COLORS.length)],
                        () -> Config.I.hudColor = (Config.I.hudColor + 1) % Config.COLORS.length);
                slider("Прозрачность фона", 0, 1, () -> Config.I.hudOpacity,
                        v -> Config.I.hudOpacity = (float) v, v -> Math.round(v * 100) + "%");
                button("Редактор HUD (перетаскивание)", () -> client.setScreen(new HudEditorScreen(this))).span = 2;
            }
            case COMBAT -> {
                toggle("Статистика боя", () -> Config.I.combatStats, v -> Config.I.combatStats = v);
                toggle("Хит-маркер", () -> Config.I.hitMarker, v -> Config.I.hitMarker = v);
                toggle("Стрелка к игроку", () -> Config.I.targetArrow, v -> Config.I.targetArrow = v);
                items.add(new StatsItem());
                items.get(items.size() - 1).span = 2;
                button("Сбросить статистику", CombatStats::reset).span = 2;
            }
            case CROSSHAIR -> {
                String[] styles = {"Крест", "Точка", "Квадрат"};
                toggle("Свой прицел", () -> Config.I.customCrosshair, v -> Config.I.customCrosshair = v);
                cycle("Форма", () -> styles[Math.floorMod(Config.I.crosshairStyle, 3)],
                        () -> Config.I.crosshairStyle = (Config.I.crosshairStyle + 1) % 3);
                cycle("Цвет", () -> Config.COLOR_NAMES[Math.floorMod(Config.I.crosshairColor, Config.COLORS.length)],
                        () -> Config.I.crosshairColor = (Config.I.crosshairColor + 1) % Config.COLORS.length);
                slider("Размер", 2, 12, () -> Config.I.crosshairSize,
                        v -> Config.I.crosshairSize = (int) Math.round(v), v -> String.valueOf((int) Math.round(v)));
            }
            case ACCOUNTS -> initAccounts();
        }
    }

    private void initAccounts() {
        field = new TextFieldWidget(textRenderer, cx0, cy0, cw - 112, 20, Text.literal("Ник"));
        field.setMaxLength(16);
        field.setPlaceholder(Text.literal("Ник"));
        addSelectableChild(field);

        Item login = button("Войти", () -> {
            String name = field.getText().trim();
            if (!AccountManager.valid(name)) { status = "Ник: 3-16 символов a-z 0-9 _"; return; }
            AccountManager.addOffline(name);
            AccountManager.switchOffline(name);
            MicrosoftAuth.status = "";
            status = "Теперь вы: " + name;
            clearAndInit();
        });
        login.fixed = true;
        login.x = cx0 + cw - 108; login.y = cy0; login.w = 52; login.h = 20;

        Item rnd = button("Случ.", () -> field.setText(AccountManager.randomName()));
        rnd.fixed = true;
        rnd.x = cx0 + cw - 52; rnd.y = cy0; rnd.w = 52; rnd.h = 20;

        button("Войти через Microsoft", () -> {
            status = "";
            MicrosoftAuth.loginNew();
        }).span = 2;

        for (String n : new ArrayList<>(Config.I.accounts)) {
            Item r = new AccountRow(n, "", () -> {
                AccountManager.switchOffline(n);
                MicrosoftAuth.status = "";
                status = "Теперь вы: " + n;
            }, () -> {
                Config.I.accounts.remove(n);
                Config.I.save();
                clearAndInit();
            });
            r.span = 2;
            items.add(r);
        }
        for (Config.MsAccount a : new ArrayList<>(Config.I.msAccounts)) {
            Item r = new AccountRow(a.name, "[MS] ", () -> {
                status = "";
                MicrosoftAuth.loginSaved(a);
            }, () -> {
                Config.I.msAccounts.remove(a);
                Config.I.save();
                clearAndInit();
            });
            r.span = 2;
            items.add(r);
        }
    }

    private Item toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { Item i = new Toggle(n, g, s); items.add(i); return i; }
    private Item slider(String n, double a, double b, DoubleSupplier g, DoubleConsumer s, DoubleFunction<String> f) {
        Item i = new Slider(n, a, b, g, s, f); items.add(i); return i;
    }
    private Item cycle(String n, Supplier<String> v, Runnable r) { Item i = new Cycle(n, v, r); items.add(i); return i; }
    private Item button(String n, Runnable r) { Item i = new Button(n, r); items.add(i); return i; }

    // ------------------------------------------------------------ рисование
    private int fa(int argb) {
        int a = Math.round((argb >>> 24) * oa);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** Скруглённый прямоугольник. */
    private void rr(DrawContext c, int x, int y, int w, int h, int r, int argb) {
        int col = fa(argb);
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        c.fill(x, y + r, x + w, y + h - r, col);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int in = (int) Math.ceil(r - Math.sqrt(r * r - dy * dy));
            c.fill(x + in, y + i, x + w - in, y + i + 1, col);
            c.fill(x + in, y + h - i - 1, x + w - in, y + h - i, col);
        }
    }

    private void txt(DrawContext c, String s, int x, int y, int argb) {
        int k = fa(argb);
        if ((k >>> 24) < 8) return; // слишком прозрачный текст игра рисует непрозрачным
        c.drawText(textRenderer, s, x, y, k, false);
    }

    private void layout() {
        int colW = (cw - 6) / 2, col = 0, rowY = flowTop;
        for (Item it : items) {
            if (it.fixed) continue;
            if (it.span == 2 && col == 1) { col = 0; rowY += 30; }
            it.w = it.span == 2 ? cw : colW;
            it.x = cx0 + (it.span == 2 ? 0 : col * (colW + 6));
            it.y = rowY - (int) scroll;
            if (it.span == 2) { rowY += 30; col = 0; }
            else if (++col == 2) { col = 0; rowY += 30; }
        }
        if (col == 1) rowY += 30;
        contentH = rowY - flowTop;
    }

    private float maxScroll() { return Math.max(0, contentH - (cy1 - flowTop)); }

    private int[] tabRect(int i) { return new int[]{px + 6, py + 32 + i * 20, SIDE_W - 12, 18}; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float t = Math.min(1f, (now - openedAt) / 1.8e8f);
        oa = t * t * (3f - 2f * t);

        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        layout();

        ctx.fill(0, 0, width, height, fa(0x88000000));
        rr(ctx, px - 1, py - 1, pw + 2, ph + 2, 7, 0x33FFFFFF);
        rr(ctx, px, py, pw, ph, 6, PANEL);
        rr(ctx, px, py, SIDE_W, ph, 6, SIDE);
        ctx.fill(px + SIDE_W - 6, py, px + SIDE_W, py + ph, fa(SIDE));

        txt(ctx, "Visuals", px + 12, py + 12, ACCENT);
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int[] r = tabRect(i);
            boolean sel = tabs[i] == tab, hot = inside(mx, my, r[0], r[1], r[2], r[3]);
            if (sel) rr(ctx, r[0], r[1], r[2], r[3], 4, 0x558B6CFF);
            else if (hot) rr(ctx, r[0], r[1], r[2], r[3], 4, 0x22FFFFFF);
            txt(ctx, tabs[i].label, r[0] + 8, r[1] + 5, sel ? TEXT : DIM);
        }
        String key = PvpVisualsClient.OPEN_KEY.getBoundKeyLocalizedText().getString();
        txt(ctx, "Меню: " + key, px + 12, py + ph - 14, DIM);

        txt(ctx, tab.label, cx0, py + 10, TEXT);

        ctx.enableScissor(cx0 - 2, flowTop, cx0 + cw + 2, cy1);
        for (Item it : items) if (!it.fixed) it.draw(ctx, mx, my);
        ctx.disableScissor();
        for (Item it : items) if (it.fixed) it.draw(ctx, mx, my);

        if (maxScroll() > 0) { // полоса прокрутки
            int trackH = cy1 - flowTop;
            int barH = Math.max(12, (int) (trackH * trackH / contentH));
            int barY = flowTop + (int) ((trackH - barH) * (scroll / maxScroll()));
            rr(ctx, cx0 + cw + 4, barY, 2, barH, 1, 0x668B6CFF);
        }

        if (tab == Tab.ACCOUNTS) {
            field.render(ctx, mx, my, delta);
            String ms = MicrosoftAuth.status;
            String line = !ms.isEmpty() ? ms : status;
            txt(ctx, line, cx0, py + ph - 14, DIM);
            String cur = "Текущий: " + client.getSession().getUsername();
            txt(ctx, cur, cx0 + cw - textRenderer.getWidth(cur), py + ph - 14, ACCENT);
        }
    }

    // Фон рисуем сами в render(), стандартный блюр не нужен
    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {}

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------ ввод
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (field != null) {
            if (field.mouseClicked(mx, my, button)) { setFocused(field); return true; }
            field.setFocused(false);
        }
        if (button != 0) return false;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int[] r = tabRect(i);
            if (inside(mx, my, r[0], r[1], r[2], r[3])) {
                if (tabs[i] != tab) { tab = tabs[i]; clearAndInit(); }
                return true;
            }
        }
        for (Item it : items) {
            boolean clip = it.fixed || (my >= flowTop && my < cy1);
            if (clip && it.contains(mx, my)) {
                it.click(mx, my);
                if (it instanceof Slider) dragging = it;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) { dragging.drag(mx); return true; }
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

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(scroll - (float) v * 14f, maxScroll()));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = field != null && field.isFocused();
        if (!typing && PvpVisualsClient.OPEN_KEY.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        Config.I.save();
        client.setScreen(parent);
    }

    // ------------------------------------------------------------ элементы
    private abstract class Item {
        int x, y, w, h = 26, span = 1;
        boolean fixed;
        abstract void draw(DrawContext c, int mx, int my);
        void click(double mx, double my) {}
        void drag(double mx) {}
        boolean contains(double mx, double my) { return inside(mx, my, x, y, w, h); }

        void card(DrawContext c, int mx, int my) {
            boolean clip = fixed || (my >= flowTop && my < cy1);
            rr(c, x, y, w, h, 4, clip && contains(mx, my) ? CARD_HOT : CARD);
        }
    }

    private class Toggle extends Item {
        final String name; final BooleanSupplier get; final Consumer<Boolean> set; float p;
        Toggle(String n, BooleanSupplier g, Consumer<Boolean> s) { name = n; get = g; set = s; p = g.getAsBoolean() ? 1f : 0f; }

        @Override void draw(DrawContext c, int mx, int my) {
            p += ((get.getAsBoolean() ? 1f : 0f) - p) * Math.min(1f, dt * 18f);
            card(c, mx, my);
            txt(c, name, x + 8, y + (h - 8) / 2, TEXT);
            int tw = 22, th = 10, tx = x + w - tw - 8, ty = y + (h - th) / 2;
            rr(c, tx, ty, tw, th, 5, mix(OFF, ACCENT, p));
            rr(c, tx + 1 + Math.round((tw - th) * p), ty + 1, th - 2, th - 2, 4, 0xFFFFFFFF);
        }

        @Override void click(double mx, double my) {
            set.accept(!get.getAsBoolean());
            Config.I.save();
        }
    }

    private class Slider extends Item {
        final String name; final double min, max; final DoubleSupplier get; final DoubleConsumer set;
        final DoubleFunction<String> fmt;
        Slider(String n, double a, double b, DoubleSupplier g, DoubleConsumer s, DoubleFunction<String> f) {
            name = n; min = a; max = b; get = g; set = s; fmt = f;
        }

        @Override void draw(DrawContext c, int mx, int my) {
            card(c, mx, my);
            double v = get.getAsDouble();
            float t = (float) Math.max(0, Math.min(1, (v - min) / (max - min)));
            txt(c, name, x + 8, y + 4, TEXT);
            String val = fmt.apply(v);
            txt(c, val, x + w - 8 - textRenderer.getWidth(val), y + 4, ACCENT);
            int tx = x + 8, tw = w - 16, ty = y + h - 8;
            rr(c, tx, ty, tw, 3, 1, OFF);
            rr(c, tx, ty, Math.max(2, (int) (tw * t)), 3, 1, ACCENT);
            rr(c, tx + (int) (tw * t) - 3, ty - 2, 6, 7, 3, 0xFFFFFFFF);
        }

        @Override void click(double mx, double my) { drag(mx); }

        @Override void drag(double mx) {
            double t = Math.max(0, Math.min(1, (mx - (x + 8)) / (w - 16)));
            set.accept(min + t * (max - min));
        }
    }

    private class Cycle extends Item {
        final String name; final Supplier<String> value; final Runnable action;
        Cycle(String n, Supplier<String> v, Runnable a) { name = n; value = v; action = a; }

        @Override void draw(DrawContext c, int mx, int my) {
            card(c, mx, my);
            txt(c, name, x + 8, y + (h - 8) / 2, TEXT);
            String v = value.get();
            txt(c, v, x + w - 8 - textRenderer.getWidth(v), y + (h - 8) / 2, ACCENT);
        }

        @Override void click(double mx, double my) { action.run(); Config.I.save(); }
    }

    private class Button extends Item {
        final String name; final Runnable action;
        Button(String n, Runnable a) { name = n; action = a; }

        @Override void draw(DrawContext c, int mx, int my) {
            card(c, mx, my);
            txt(c, name, x + (w - textRenderer.getWidth(name)) / 2, y + (h - 8) / 2, TEXT);
        }

        @Override void click(double mx, double my) { action.run(); }
    }

    private class AccountRow extends Item {
        final String name, tag; final Runnable select, remove;
        AccountRow(String n, String t, Runnable s, Runnable r) { name = n; tag = t; select = s; remove = r; }

        @Override void draw(DrawContext c, int mx, int my) {
            card(c, mx, my);
            if (!tag.isEmpty()) txt(c, tag, x + 8, y + (h - 8) / 2, ACCENT);
            txt(c, name, x + 8 + textRenderer.getWidth(tag), y + (h - 8) / 2, TEXT);
            txt(c, "x", x + w - 14, y + (h - 8) / 2, 0xFFFF6B6B);
        }

        @Override void click(double mx, double my) {
            if (mx >= x + w - 22) remove.run(); else select.run();
        }
    }

    private class StatsItem extends Item {
        @Override void draw(DrawContext c, int mx, int my) {
            rr(c, x, y, w, h, 4, CARD);
            int ty = y + (h - 8) / 2, step = w / 3;
            txt(c, "Убийства: " + CombatStats.kills, x + 8, ty, 0xFF6BFF8B);
            txt(c, "Смерти: " + CombatStats.deaths, x + step + 4, ty, 0xFFFF6B6B);
            txt(c, String.format(Locale.ROOT, "K/D: %.2f", CombatStats.kd()), x + step * 2 + 4, ty, ACCENT);
        }
    }
}
