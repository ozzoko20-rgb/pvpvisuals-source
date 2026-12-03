package dev.pvp.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.ActionResult;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class PvpVisualsClient implements ClientModInitializer {
    public static KeyBinding OPEN_KEY;

    @Override
    public void onInitializeClient() {
        // Клавиша меняется в Настройки -> Управление -> PvP Visuals
        OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pvpvisuals.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.pvpvisuals"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN_KEY.wasPressed()) {
                if (mc.currentScreen == null) mc.setScreen(new ModMenuScreen(null));
            }
            if (mc.getEntityRenderDispatcher() != null) {
                mc.getEntityRenderDispatcher().setRenderHitboxes(Config.I.hitboxes);
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen || screen instanceof MultiplayerScreen) {
                ScreenKeyboardEvents.afterKeyPress(screen).register((s, key, scancode, modifiers) -> {
                    if (OPEN_KEY.matchesKey(key, scancode)) client.setScreen(new ModMenuScreen(s));
                });
            }
            if (screen instanceof TitleScreen) setupTitle(client, screen, w);
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            Hud.pops.clear();
            Hud.resetAnim();
        });

        // Запоминаем, кого мы ударили: нужно для подсчёта убийств
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && player == MinecraftClient.getInstance().player) CombatStats.attacked(entity);
            return ActionResult.PASS;
        });
        HudRenderCallback.EVENT.register(Hud::render);
    }

    // ---------- стилизованное главное меню ----------
    private static void setupTitle(MinecraftClient client, Screen screen, int w) {
        Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Сменить аккаунт"),
                b -> client.setScreen(new AccountScreen(screen))).dimensions(w - 112, 6, 106, 20).build());

        // фон: лёгкое затемнение с градиентом (рисуется под логотипом и кнопками)
        ScreenEvents.beforeRender(screen).register((s, ctx, mx, my, delta) ->
                ctx.fillGradient(0, 0, s.width, s.height, 0x66101020, 0xBB05050C));

        // кнопки: поверх ванильных рисуем кнопки в стиле меню мода (клики обрабатывает сама игра)
        ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
            var tr = client.textRenderer;
            for (ClickableWidget cw : Screens.getButtons(s)) {
                if (!(cw instanceof ButtonWidget) || !cw.visible) continue;
                String label = cw.getMessage().getString();
                if (label.isEmpty() || cw.getWidth() < 50) continue; // иконочные кнопки не трогаем
                UI.button(ctx, tr, cw.getX(), cw.getY(), cw.getWidth(), cw.getHeight(), label, cw.isHovered(), cw.active);
            }
            ctx.drawText(tr, "Аккаунт: " + client.getSession().getUsername(), 6, 6, UI.ACCENT, true);
            ctx.drawText(tr, "Visuals  |  меню: " + OPEN_KEY.getBoundKeyLocalizedText().getString(),
                    6, s.height - 12, UI.DIM, true);
        });
    }
}
