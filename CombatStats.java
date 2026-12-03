package dev.pvp.visuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.Map;

/** Статистика боя за текущую сессию игры (не сохраняется в файл). */
public class CombatStats {
    public static int kills, deaths;
    private static final Map<Integer, Long> lastHit = new HashMap<>();
    /** Убийством считается смерть игрока, которого вы ударили не позже чем 8 секунд назад. */
    private static final long WINDOW_MS = 8000;

    public static void attacked(Entity e) {
        if (!(e instanceof PlayerEntity)) return;
        long now = System.currentTimeMillis();
        lastHit.put(e.getId(), now);
        if (lastHit.size() > 64) lastHit.values().removeIf(t -> now - t > WINDOW_MS);
    }

    /** Вызывается при статусе сущности 3 (смерть). */
    public static void died(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e == mc.player) {
            deaths++;
            lastHit.clear();
        } else if (e instanceof PlayerEntity) {
            Long t = lastHit.remove(e.getId());
            if (t != null && System.currentTimeMillis() - t <= WINDOW_MS) kills++;
        }
    }

    public static double kd() {
        return deaths == 0 ? kills : (double) kills / deaths;
    }

    public static void reset() {
        kills = 0;
        deaths = 0;
        lastHit.clear();
    }
}
