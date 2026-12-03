package dev.pvp.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Экран смены аккаунта (открывается из главного меню). */
public class AccountScreen extends Screen {
    private record Row(String name, String tag, Runnable select, Runnable remove) {}

    private final Screen parent;
    private final List<Row> rows = new ArrayList<>();
    private TextFieldWidget field;
    private String status = "";
    private float scroll;
    private int px, py, pw, ph, listTop, listBot;
    private final long openedAt = System.nanoTime();

    public AccountScreen(Screen parent) {
        super(Text.literal("Смена аккаунта"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 320);
        ph = Math.min(height - 16, 240);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        listTop = py + 84;
        listBot = py + ph - 48;
        scroll = 0;

        field = new TextFieldWidget(textRenderer, px + 12, py + 30, pw - 24 - 112, 20, Text.literal("Ник"));
        field.setMaxLength(16);
        field.setPlaceholder(Text.literal("Новый ник"));
        addSelectableChild(field);

        rows.clear();
        for (String n : new ArrayList<>(Config.I.accounts)) {
            rows.add(new Row(n, "", () -> {
                AccountManager.switchOffline(n);
                MicrosoftAuth.status = "";
                status = "Теперь вы: " + n;
            }, () -> {
                Config.I.accounts.remove(n);
                Config.I.save();
                clearAndInit();
            }));
        }
        for (Config.MsAccount a : new ArrayList<>(Config.I.msAccounts)) {
            rows.add(new Row(a.name, "[MS] ", () -> {
                status = "";
                MicrosoftAuth.loginSaved(a);
            }, () -> {
                Config.I.msAccounts.remove(a);
                Config.I.save();
                clearAndInit();
            }));
        }
    }

    // прямоугольники {x, y, w, h}
    private int[] loginR() { return new int[]{px + pw - 12 - 108, py + 30, 52, 20}; }
    private int[] randR() { return new int[]{px + pw - 12 - 52, py + 30, 52, 20}; }
    private int[] msR() { return new int[]{px + 12, py + 56, pw - 24, 20}; }
    private int[] backR() { return new int[]{px + 12, py + ph - 28, pw - 24, 18}; }
    private int[] rowR(int i) { return new int[]{px + 12, listTop + i * 24 - (int) scroll, pw - 24, 22}; }

    private float maxScroll() { return Math.max(0, rows.size() * 24 - (listBot - listTop)); }

    private static boolean in(double mx, double my, int[] r) {
        return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    private boolean inList(double my) { return my >= listTop && my < listBot; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {}

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        float t = Math.min(1f, (System.nanoTime() - openedAt) / 1.8e8f);
        float oa = t * t * (3f - 2f * t);
        scroll = Math.max(0, Math.min(scroll, maxScroll()));

        ctx.fill(0, 0, width, height, ((int) (0x88 * oa) << 24));
        if (oa < 0.3f) return; // пока панель почти прозрачна, текст не рисуем (иначе он станет непрозрачным)

        UI.rr(ctx, px - 1, py - 1, pw + 2, ph + 2, 7, 0x33FFFFFF);
        UI.rr(ctx, px, py, pw, ph, 6, UI.PANEL);
        ctx.drawText(textRenderer, "Смена аккаунта", px + 12, py + 12, UI.ACCENT, false);

        int[] l = loginR(), r = randR(), ms = msR(), b = backR();
        UI.button(ctx, textRenderer, l[0], l[1], l[2], l[3], "Войти", in(mx, my, l), true);
        UI.button(ctx, textRenderer, r[0], r[1], r[2], r[3], "Случ.", in(mx, my, r), true);
        UI.button(ctx, textRenderer, ms[0], ms[1], ms[2], ms[3], "Войти через Microsoft", in(mx, my, ms), true);
        field.render(ctx, mx, my, delta);

        String cur = client.getSession().getUsername();
        ctx.enableScissor(px, listTop, px + pw, listBot);
        if (rows.isEmpty()) {
            ctx.drawText(textRenderer, "Аккаунтов пока нет — введите ник и нажмите «Войти»", px + 12, listTop + 6, UI.DIM, false);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int[] rr = rowR(i);
            boolean hot = inList(my) && in(mx, my, rr);
            UI.rr(ctx, rr[0], rr[1], rr[2], rr[3], 4, hot ? UI.CARD_HOT : UI.CARD);
            boolean active = row.name().equals(cur);
            if (active) UI.rr(ctx, rr[0], rr[1] + 4, 2, rr[3] - 8, 0, UI.ACCENT);
            int ty = rr[1] + 7, x = rr[0] + 8;
            if (!row.tag().isEmpty()) {
                ctx.drawText(textRenderer, row.tag(), x, ty, UI.ACCENT, false);
                x += textRenderer.getWidth(row.tag());
            }
            ctx.drawText(textRenderer, row.name(), x, ty, active ? UI.ACCENT : UI.TEXT, false);
            ctx.drawText(textRenderer, "x", rr[0] + rr[2] - 12, ty, 0xFFFF6B6B, false);
        }
        ctx.disableScissor();

        String ms2 = MicrosoftAuth.status;
        String line = !ms2.isEmpty() ? ms2 : status;
        ctx.drawText(textRenderer, line, px + 12, py + ph - 42, UI.DIM, false);
        String curTxt = "Сейчас: " + cur;
        ctx.drawText(textRenderer, curTxt, px + pw - 12 - textRenderer.getWidth(curTxt), py + ph - 42, UI.ACCENT, false);
        UI.button(ctx, textRenderer, b[0], b[1], b[2], b[3], "Назад", in(mx, my, b), true);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (field.mouseClicked(mx, my, button)) { setFocused(field); return true; }
        field.setFocused(false);
        if (button != 0) return false;

        if (in(mx, my, loginR())) {
            String name = field.getText().trim();
            if (!AccountManager.valid(name)) { status = "Ник: 3-16 символов a-z 0-9 _"; return true; }
            AccountManager.addOffline(name);
            AccountManager.switchOffline(name);
            MicrosoftAuth.status = "";
            status = "Теперь вы: " + name;
            clearAndInit();
            return true;
        }
        if (in(mx, my, randR())) { field.setText(AccountManager.randomName()); return true; }
        if (in(mx, my, msR())) { status = ""; MicrosoftAuth.loginNew(); return true; }
        if (in(mx, my, backR())) { close(); return true; }
        if (inList(my)) {
            for (int i = 0; i < rows.size(); i++) {
                int[] rr = rowR(i);
                if (in(mx, my, rr)) {
                    if (mx >= rr[0] + rr[2] - 22) rows.get(i).remove().run();
                    else rows.get(i).select().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(scroll - (float) v * 14f, maxScroll()));
        return true;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
