package dev.pvp.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.lwjgl.glfw.GLFW;

import java.util.*;

public class Hud {
    public static final Map<String, Integer> pops = new LinkedHashMap<>();
    private static final Deque<Long> lmb = new ArrayDeque<>(), rmb = new ArrayDeque<>();
    private static boolean lDown, rDown;
    private static int prevHurt, prevId = -1;
    private static long hitUntil;

    // --- анимации HUD ---
    private static final Map<HudElement, Float> anim = new EnumMap<>(HudElement.class);
    private static float alpha = 1f;
    private static long lastNs = System.nanoTime();
    // последние данные, чтобы элемент мог плавно погаснуть, когда данных уже нет
    private static String tName = "Target";
    private static float tHp = 20f, tMax = 20f;
    private static boolean tHas;
    private static List<String> lastEffects = new ArrayList<>();

    public static void resetAnim() { anim.clear(); }

    private static boolean has(MinecraftClient mc, HudElement e) {
        return switch (e) {
            case TARGET -> mc.targetedEntity instanceof LivingEntity;
            case EFFECTS -> !mc.player.getStatusEffects().isEmpty();
            default -> true;
        };
    }

    private static int fa(int argb) {
        int a = Math.round((argb >>> 24) * alpha);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
        poll(mc);
        trackHit(mc);
        if (mc.currentScreen instanceof HudEditorScreen) return;

        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        long nowNs = System.nanoTime();
        float dt = Math.min(0.1f, (nowNs - lastNs) / 1e9f);
        lastNs = nowNs;
        float speed = Math.max(0.2f, Config.I.animSpeed) * 4f;
        for (HudElement e : HudElement.values()) {
            boolean want = e.enabled() && has(mc, e);
            float cur = anim.getOrDefault(e, 0f);
            if (Config.I.hudAnim) cur = MathHelper.clamp(cur + (want ? dt : -dt) * speed, 0f, 1f);
            else cur = want ? 1f : 0f;
            anim.put(e, cur);
            alpha = Config.I.hudAnim ? cur * cur * (3f - 2f * cur) : cur;
            if (alpha < 0.04f) continue;
            MatrixStack m = ctx.getMatrices();
            m.push();
            if (Config.I.hudAnim) m.translate(0f, (1f - alpha) * 6f, 0f);
            draw(ctx, mc, e, e.x(sw, sh), e.y(sw, sh), false);
            m.pop();
        }
        alpha = 1f;
        if (Config.I.customCrosshair) drawCrosshair(ctx, sw / 2, sh / 2);
        long nowMs = System.currentTimeMillis();
        if (Config.I.hitMarker && nowMs < hitUntil) {
            alpha = MathHelper.clamp((hitUntil - nowMs) / 250f, 0.15f, 1f);
            drawHitMarker(ctx, sw / 2, sh / 2);
            alpha = 1f;
        }
        if (Config.I.targetArrow) drawArrow(ctx, mc, sw, sh);
    }

    // ---------- ввод ----------
    private static void poll(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        long win = mc.getWindow().getHandle();
        boolean l = mc.currentScreen == null && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = mc.currentScreen == null && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (l && !lDown) lmb.addLast(now);
        if (r && !rDown) rmb.addLast(now);
        lDown = l;
        rDown = r;
        while (!lmb.isEmpty() && now - lmb.peekFirst() > 1000) lmb.pollFirst();
        while (!rmb.isEmpty() && now - rmb.peekFirst() > 1000) rmb.pollFirst();
    }

    private static void trackHit(MinecraftClient mc) {
        if (mc.targetedEntity instanceof LivingEntity le) {
            if (le.getId() == prevId && le.hurtTime > prevHurt) hitUntil = System.currentTimeMillis() + 250;
            prevId = le.getId();
            prevHurt = le.hurtTime;
        } else {
            prevId = -1;
            prevHurt = 0;
        }
    }

    // ---------- элементы ----------
    /** Рисует элемент в (x,y). Возвращает {ширина, высота} или null, если нечего рисовать. */
    public static int[] draw(DrawContext ctx, MinecraftClient mc, HudElement e, int x, int y, boolean preview) {
        if (preview) alpha = 1f;
        return switch (e) {
            case INFO -> drawInfo(ctx, mc, x, y, preview);
            case KEYS -> drawKeys(ctx, mc, x, y, preview);
            case ARMOR -> drawArmor(ctx, mc, x, y, preview);
            case TARGET -> drawTarget(ctx, mc, x, y, preview);
            case EFFECTS -> drawEffects(ctx, mc, x, y, preview);
            case TOTEMS -> drawTotems(ctx, mc, x, y, preview);
            case STATS -> drawStats(ctx, mc, x, y, preview);
        };
    }

    private static int[] drawInfo(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        String[] l;
        if (preview) {
            l = new String[]{"FPS: 144", "CPS: 8", "Ping: 25 ms"};
        } else {
            int ping = 0;
            if (mc.getNetworkHandler() != null) {
                PlayerListEntry pe = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (pe != null) ping = pe.getLatency();
            }
            l = new String[]{"FPS: " + mc.getCurrentFps(), "CPS: " + lmb.size(), "Ping: " + ping + " ms"};
        }
        return textBox(ctx, mc, x, y, Arrays.asList(l));
    }

    private static int[] textBox(DrawContext ctx, MinecraftClient mc, int x, int y, List<String> lines) {
        int w = 0;
        for (String s : lines) w = Math.max(w, mc.textRenderer.getWidth(s));
        w += 6;
        int h = lines.size() * 10 + 4;
        ctx.fill(x, y, x + w, y + h, fa(Config.I.bgColor()));
        for (int i = 0; i < lines.size(); i++)
            ctx.drawText(mc.textRenderer, lines.get(i), x + 3, y + 3 + i * 10, fa(Config.I.textColor()), true);
        return new int[]{w, h};
    }

    private static void key(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label, boolean down) {
        ctx.fill(x, y, x + w, y + h, down ? fa(0xAAFFFFFF) : fa(Config.I.bgColor()));
        int c = down ? fa(0xFF000000) : fa(Config.I.textColor());
        ctx.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, c, false);
    }

    private static int[] drawKeys(DrawContext ctx, MinecraftClient mc, int x, int y, boolean p) {
        var o = mc.options;
        TextRenderer tr = mc.textRenderer;
        key(ctx, tr, x + 22, y, 20, 20, "W", !p && o.forwardKey.isPressed());
        key(ctx, tr, x, y + 22, 20, 20, "A", !p && o.leftKey.isPressed());
        key(ctx, tr, x + 22, y + 22, 20, 20, "S", !p && o.backKey.isPressed());
        key(ctx, tr, x + 44, y + 22, 20, 20, "D", !p && o.rightKey.isPressed());
        key(ctx, tr, x, y + 44, 31, 20, "L " + (p ? 8 : lmb.size()), !p && lDown);
        key(ctx, tr, x + 33, y + 44, 31, 20, "R " + (p ? 0 : rmb.size()), !p && rDown);
        key(ctx, tr, x, y + 66, 64, 14, "SPACE", !p && o.jumpKey.isPressed());
        return new int[]{64, 80};
    }

    private static int[] drawArmor(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        ItemStack[] st = new ItemStack[4];
        if (preview) {
            st[0] = new ItemStack(Items.NETHERITE_HELMET);
            st[1] = new ItemStack(Items.NETHERITE_CHESTPLATE);
            st[2] = new ItemStack(Items.NETHERITE_LEGGINGS);
            st[3] = new ItemStack(Items.NETHERITE_BOOTS);
        } else {
            EquipmentSlot[] s = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) st[i] = mc.player.getEquippedStack(s[i]);
        }
        for (int i = 0; i < 4; i++) {
            if (st[i].isEmpty()) continue;
            int yy = y + i * 18;
            ctx.fill(x, yy, x + 54, yy + 18, fa(Config.I.bgColor()));
            if (alpha >= 0.6f) {
                ctx.drawItem(st[i], x + 1, yy + 1);
                ctx.drawStackOverlay(mc.textRenderer, st[i], x + 1, yy + 1);
            }
            if (st[i].isDamageable()) {
                int left = st[i].getMaxDamage() - st[i].getDamage();
                int pct = left * 100 / st[i].getMaxDamage();
                int col = pct > 50 ? fa(0xFF55FF55) : pct > 20 ? fa(0xFFFFFF55) : fa(0xFFFF5555);
                ctx.drawText(mc.textRenderer, String.valueOf(left), x + 20, yy + 5, col, true);
            }
        }
        return new int[]{54, 72};
    }

    private static int[] drawTarget(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        String name;
        float hp, max;
        if (preview) {
            name = "Target";
            hp = 14f;
            max = 20f;
        } else {
            if (mc.targetedEntity instanceof LivingEntity t) {
                tName = t.getName().getString();
                tHp = t.getHealth();
                tMax = Math.max(1f, t.getMaxHealth());
                tHas = true;
            }
            if (!tHas) return null;
            name = tName;
            hp = tHp;
            max = tMax;
        }
        float ratio = Math.min(1f, hp / max);
        ctx.fill(x, y, x + 104, y + 32, fa(Config.I.bgColor()));
        ctx.drawCenteredTextWithShadow(mc.textRenderer, name, x + 52, y + 3, fa(Config.I.textColor()));
        int color = ratio > 0.5f ? fa(0xFF55FF55) : ratio > 0.25f ? fa(0xFFFFFF55) : fa(0xFFFF5555);
        ctx.fill(x + 2, y + 14, x + 102, y + 20, fa(0xFF333333));
        ctx.fill(x + 2, y + 14, x + 2 + (int) (100 * ratio), y + 20, color);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, String.format("%.1f / %.1f", hp, max), x + 52, y + 22, fa(Config.I.textColor()));
        return new int[]{104, 32};
    }

    private static String time(int sec) {
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    private static int[] drawEffects(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        List<String> lines;
        if (preview) {
            lines = List.of("Speed 2  1:20", "Strength 1  0:45");
        } else {
            List<String> cur = new ArrayList<>();
            for (StatusEffectInstance ef : mc.player.getStatusEffects()) {
                String n = ef.getEffectType().value().getName().getString() + " " + (ef.getAmplifier() + 1);
                cur.add(n + "  " + (ef.isInfinite() ? "inf" : time(ef.getDuration() / 20)));
            }
            if (!cur.isEmpty()) lastEffects = cur;
            if (lastEffects.isEmpty()) return null;
            lines = lastEffects;
        }
        return textBox(ctx, mc, x, y, lines);
    }

    private static int[] drawTotems(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        int count = 0;
        if (preview) {
            count = 3;
        } else {
            for (int i = 0; i < 36; i++) {
                ItemStack s = mc.player.getInventory().getStack(i);
                if (s.isOf(Items.TOTEM_OF_UNDYING)) count += s.getCount();
            }
            ItemStack off = mc.player.getOffHandStack();
            if (off.isOf(Items.TOTEM_OF_UNDYING)) count += off.getCount();
        }
        List<String> popLines = new ArrayList<>();
        if (Config.I.showPops) {
            if (preview) popLines.add("Enemy: 2");
            else for (Map.Entry<String, Integer> e : pops.entrySet()) {
                if (popLines.size() >= 5) break;
                popLines.add(e.getKey() + ": " + e.getValue());
            }
        }
        int w = 64;
        for (String s : popLines) w = Math.max(w, mc.textRenderer.getWidth(s) + 8);
        int h = 22 + (popLines.isEmpty() ? 0 : popLines.size() * 10 + 2);
        ctx.fill(x, y, x + w, y + h, fa(Config.I.bgColor()));
        if (alpha >= 0.6f) ctx.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), x + 3, y + 3);
        ctx.drawText(mc.textRenderer, "x" + count, x + 24, y + 7, count == 0 ? fa(0xFFFF5555) : fa(Config.I.textColor()), true);
        for (int i = 0; i < popLines.size(); i++)
            ctx.drawText(mc.textRenderer, popLines.get(i), x + 4, y + 22 + i * 10, fa(0xFFFF9955), true);
        return new int[]{w, h};
    }

    private static int[] drawStats(DrawContext ctx, MinecraftClient mc, int x, int y, boolean preview) {
        int k = preview ? 5 : CombatStats.kills, d = preview ? 2 : CombatStats.deaths;
        double kd = preview ? 2.5 : CombatStats.kd();
        return textBox(ctx, mc, x, y, Arrays.asList("Kills: " + k, "Deaths: " + d,
                String.format(Locale.ROOT, "K/D: %.2f", kd)));
    }

    // ---------- прицел, хит-маркер, стрелка ----------
    private static void drawCrosshair(DrawContext ctx, int cx, int cy) {
        int c = Config.I.crossColor(), s = Config.I.crosshairSize, g = 2;
        switch (Config.I.crosshairStyle) {
            case 1 -> ctx.fill(cx - 1, cy - 1, cx + 2, cy + 2, c);
            case 2 -> {
                ctx.fill(cx - s, cy - s, cx + s + 1, cy - s + 1, c);
                ctx.fill(cx - s, cy + s, cx + s + 1, cy + s + 1, c);
                ctx.fill(cx - s, cy - s, cx - s + 1, cy + s + 1, c);
                ctx.fill(cx + s, cy - s, cx + s + 1, cy + s + 1, c);
            }
            default -> {
                ctx.fill(cx - g - s, cy, cx - g, cy + 1, c);
                ctx.fill(cx + 1 + g, cy, cx + 1 + g + s, cy + 1, c);
                ctx.fill(cx, cy - g - s, cx + 1, cy - g, c);
                ctx.fill(cx, cy + 1 + g, cx + 1, cy + 1 + g + s, c);
            }
        }
    }

    private static void drawHitMarker(DrawContext ctx, int cx, int cy) {
        int c = fa(0xFFFF3030);
        for (int i = 3; i <= 7; i++) {
            ctx.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c);
            ctx.fill(cx - i - 1, cy + i, cx - i, cy + i + 1, c);
            ctx.fill(cx + i, cy - i - 1, cx + i + 1, cy - i, c);
            ctx.fill(cx - i - 1, cy - i - 1, cx - i, cy - i, c);
        }
    }

    private static void drawArrow(DrawContext ctx, MinecraftClient mc, int sw, int sh) {
        AbstractClientPlayerEntity best = null;
        float bd = Float.MAX_VALUE;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isSpectator()) continue;
            float d = mc.player.distanceTo(p);
            if (d < bd) { bd = d; best = p; }
        }
        if (best == null) return;
        double dx = best.getX() - mc.player.getX(), dz = best.getZ() - mc.player.getZ();
        float yawTo = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float rel = MathHelper.wrapDegrees(yawTo - mc.player.getYaw());

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(sw / 2f, sh / 2f - 45f, 0f);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rel));
        for (int yy = -8; yy <= 0; yy++) {
            int hw = (yy + 8) / 2;
            ctx.fill(-hw, yy, hw + 1, yy + 1, 0xFFFF4040);
        }
        ctx.fill(-1, 1, 1, 7, 0xFFFF4040);
        m.pop();
        ctx.drawCenteredTextWithShadow(mc.textRenderer, String.format("%.0fm  %s", bd, best.getName().getString()),
                sw / 2, sh / 2 - 30, Config.I.textColor());
    }
}
