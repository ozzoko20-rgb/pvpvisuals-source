package dev.pvp.visuals;

public enum HudElement {
    INFO, KEYS, ARMOR, TARGET, EFFECTS, TOTEMS, STATS;

    public boolean enabled() {
        Config c = Config.I;
        return switch (this) {
            case INFO -> c.infoHud;
            case KEYS -> c.keystrokes;
            case ARMOR -> c.armorHud;
            case TARGET -> c.targetHud;
            case EFFECTS -> c.effectsHud;
            case TOTEMS -> c.totemCounter;
            case STATS -> c.combatStats;
        };
    }

    private int[] def(int sw, int sh) {
        return switch (this) {
            case INFO -> new int[]{4, 4};
            case KEYS -> new int[]{4, 40};
            case ARMOR -> new int[]{4, 130};
            case TARGET -> new int[]{sw / 2 - 52, sh / 2 + 24};
            case EFFECTS -> new int[]{sw - 100, 4};
            case TOTEMS -> new int[]{sw - 90, sh - 70};
            case STATS -> new int[]{4, 210};
        };
    }

    public int x(int sw, int sh) {
        int[] p = Config.I.pos.get(name());
        int v = p != null ? p[0] : def(sw, sh)[0];
        return Math.max(0, Math.min(sw - 20, v));
    }

    public int y(int sw, int sh) {
        int[] p = Config.I.pos.get(name());
        int v = p != null ? p[1] : def(sw, sh)[1];
        return Math.max(0, Math.min(sh - 20, v));
    }

    public void set(int x, int y) {
        Config.I.pos.put(name(), new int[]{x, y});
    }
}
