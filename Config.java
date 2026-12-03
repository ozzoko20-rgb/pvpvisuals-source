package dev.pvp.visuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Config {
    // визуалы
    public boolean hitboxes = false;
    public boolean removeFire = false;
    public boolean hitMarker = true;
    public boolean targetArrow = false;
    public boolean totemCounter = true;
    public boolean showPops = true;
    // растяг изображения (соотношение сторон)
    public boolean aspectEnabled = false;
    public float aspectRatio = 1.33f;
    // анимации HUD и статистика боя
    public boolean hudAnim = true;
    public float animSpeed = 1.0f;
    public boolean combatStats = true;
    // HUD
    public boolean infoHud = true;
    public boolean armorHud = true;
    public boolean targetHud = true;
    public boolean keystrokes = true;
    public boolean effectsHud = true;
    public int hudColor = 0;
    public float hudOpacity = 0.5f;
    public Map<String, int[]> pos = new HashMap<>();
    // прицел
    public boolean customCrosshair = false;
    public int crosshairStyle = 0;
    public int crosshairColor = 1;
    public int crosshairSize = 5;
    // аккаунты
    public List<String> accounts = new ArrayList<>();
    public List<MsAccount> msAccounts = new ArrayList<>();
    /** Client ID вашего Azure-приложения (нужен для входа через Microsoft). */
    public String msClientId = "";

    public static class MsAccount {
        public String name, uuid, refreshToken;
    }

    public static final int[] COLORS = {0xFFFFFF, 0xFF5555, 0x55FF55, 0x5555FF, 0xFFFF55, 0x55FFFF, 0xFF55FF};
    public static final String[] COLOR_NAMES = {"Белый", "Красный", "Зелёный", "Синий", "Жёлтый", "Бирюзовый", "Розовый"};

    public int textColor() { return 0xFF000000 | COLORS[Math.floorMod(hudColor, COLORS.length)]; }
    public int crossColor() { return 0xFF000000 | COLORS[Math.floorMod(crosshairColor, COLORS.length)]; }
    public int bgColor() { return ((int) (Math.max(0f, Math.min(1f, hudOpacity)) * 255) & 0xFF) << 24; }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pvpvisuals.json");
    public static final Config I = load();

    private static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) {
                    if (c.accounts == null) c.accounts = new ArrayList<>();
                    if (c.msAccounts == null) c.msAccounts = new ArrayList<>();
                    if (c.pos == null) c.pos = new HashMap<>();
                    if (c.msClientId == null) c.msClientId = "";
                    return c;
                }
            }
        } catch (Exception ignored) {}
        Config c = new Config();
        c.save();
        return c;
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException ignored) {}
    }
}
