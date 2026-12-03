package dev.pvp.visuals;

import dev.pvp.visuals.mixin.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Pattern;

public class AccountManager {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final String[] A = {"Swift", "Dark", "Ice", "Fire", "Red", "Blue", "Silent", "Lucky", "Mad", "Nova"};
    private static final String[] B = {"Wolf", "Fox", "Bear", "Hawk", "Ninja", "Pvp", "Cat", "Ghost", "Tiger"};

    public static boolean valid(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public static String randomName() {
        Random r = new Random();
        return A[r.nextInt(A.length)] + B[r.nextInt(B.length)] + (10 + r.nextInt(90));
    }

    /** Оффлайн-аккаунт (для серверов с online-mode=false и одиночной игры). */
    public static void switchOffline(String name) {
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        set(new Session(name, uuid, "0", Optional.empty(), Optional.empty(), Session.AccountType.LEGACY));
    }

    /** Лицензионный аккаунт Microsoft. */
    public static void switchMicrosoft(String name, UUID uuid, String mcToken) {
        set(new Session(name, uuid, mcToken, Optional.empty(), Optional.empty(), Session.AccountType.MSA));
    }

    private static void set(Session s) {
        ((MinecraftClientAccessor) MinecraftClient.getInstance()).pvpvisuals$setSession(s);
    }

    public static void addOffline(String name) {
        if (!Config.I.accounts.contains(name)) {
            Config.I.accounts.add(name);
            Config.I.save();
        }
    }
}
