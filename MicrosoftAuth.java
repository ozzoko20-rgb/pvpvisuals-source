package dev.pvp.visuals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Вход через Microsoft (device code flow). Нужен свой Azure Client ID в config/pvpvisuals.json. */
public class MicrosoftAuth {
    public static volatile String status = "";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final String DEVICE = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode";
    private static final String TOKEN = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token";

    private interface Task { void run() throws Exception; }

    private static void run(Task t) {
        if (Config.I.msClientId == null || Config.I.msClientId.isBlank()) {
            status = "§cУкажите msClientId в config/pvpvisuals.json (см. README)";
            return;
        }
        new Thread(() -> {
            try { t.run(); } catch (Exception e) { status = "§cОшибка: " + e.getMessage(); }
        }, "pvpvisuals-ms-login").start();
    }

    public static void loginNew() {
        run(() -> {
            status = "Запрос кода...";
            JsonObject dc = form(DEVICE, "client_id", Config.I.msClientId, "scope", SCOPE);
            if (!dc.has("user_code")) throw new RuntimeException(dc.toString());
            String code = dc.get("user_code").getAsString();
            String device = dc.get("device_code").getAsString();
            String uri = dc.get("verification_uri").getAsString();
            int interval = dc.has("interval") ? dc.get("interval").getAsInt() : 5;
            long end = System.currentTimeMillis() + dc.get("expires_in").getAsInt() * 1000L;

            MinecraftClient mc = MinecraftClient.getInstance();
            mc.execute(() -> {
                mc.keyboard.setClipboard(code);
                try { Util.getOperatingSystem().open(URI.create(uri)); } catch (Exception ignored) {}
            });
            status = "Код: §e" + code + "§r (скопирован). Введите на " + uri;

            while (System.currentTimeMillis() < end) {
                Thread.sleep(interval * 1000L);
                JsonObject t = form(TOKEN, "grant_type", "urn:ietf:params:oauth:grant-type:device_code",
                        "client_id", Config.I.msClientId, "device_code", device);
                if (t.has("access_token")) {
                    finish(t.get("access_token").getAsString(), t.get("refresh_token").getAsString(), null);
                    return;
                }
                String err = t.has("error") ? t.get("error").getAsString() : "unknown";
                if (!err.equals("authorization_pending") && !err.equals("slow_down"))
                    throw new RuntimeException(err);
            }
            throw new RuntimeException("время ожидания истекло");
        });
    }

    public static void loginSaved(Config.MsAccount acc) {
        run(() -> {
            status = "Обновление токена...";
            JsonObject t = form(TOKEN, "grant_type", "refresh_token", "client_id", Config.I.msClientId,
                    "refresh_token", acc.refreshToken, "scope", SCOPE);
            if (!t.has("access_token")) throw new RuntimeException("нужно войти заново (" + t.toString() + ")");
            finish(t.get("access_token").getAsString(),
                    t.has("refresh_token") ? t.get("refresh_token").getAsString() : acc.refreshToken, acc);
        });
    }

    private static void finish(String msToken, String refresh, Config.MsAccount existing) throws Exception {
        status = "Вход в Xbox / Minecraft...";
        JsonObject xbl = json("https://user.auth.xboxlive.com/user/authenticate",
                """
                {"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":"d=%s"},
                "RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}""".formatted(msToken), null);
        String xblToken = xbl.get("Token").getAsString();
        String uhs = xbl.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0)
                .getAsJsonObject().get("uhs").getAsString();

        JsonObject xsts = json("https://xsts.auth.xboxlive.com/xsts/authorize",
                """
                {"Properties":{"SandboxId":"RETAIL","UserTokens":["%s"]},
                "RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}""".formatted(xblToken), null);
        if (!xsts.has("Token")) throw new RuntimeException("Xbox: " + xsts);

        JsonObject mcLogin = json("https://api.minecraftservices.com/authentication/login_with_xbox",
                "{\"identityToken\":\"XBL3.0 x=" + uhs + ";" + xsts.get("Token").getAsString() + "\"}", null);
        if (!mcLogin.has("access_token"))
            throw new RuntimeException("Minecraft отклонил вход (нужен одобренный Azure Client ID): " + mcLogin);
        String mcToken = mcLogin.get("access_token").getAsString();

        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
                .header("Authorization", "Bearer " + mcToken).GET().build();
        JsonObject prof = send(req);
        if (!prof.has("id")) throw new RuntimeException("на аккаунте нет Minecraft Java");
        String name = prof.get("name").getAsString();
        UUID uuid = UUID.fromString(prof.get("id").getAsString()
                .replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));

        MinecraftClient.getInstance().execute(() -> {
            Config.MsAccount acc = existing;
            if (acc == null) {
                for (Config.MsAccount a : Config.I.msAccounts) if (uuid.toString().equals(a.uuid)) acc = a;
            }
            if (acc == null) { acc = new Config.MsAccount(); Config.I.msAccounts.add(acc); }
            acc.name = name;
            acc.uuid = uuid.toString();
            acc.refreshToken = refresh;
            Config.I.save();
            AccountManager.switchMicrosoft(name, uuid, mcToken);
            status = "§aВы вошли как " + name;
        });
    }

    private static JsonObject form(String url, String... kv) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) sb.append('&');
            sb.append(URLEncoder.encode(kv[i], StandardCharsets.UTF_8)).append('=')
              .append(URLEncoder.encode(kv[i + 1], StandardCharsets.UTF_8));
        }
        return send(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(sb.toString())).build());
    }

    private static JsonObject json(String url, String body, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json").header("Accept", "application/json");
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        return send(b.POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private static JsonObject send(HttpRequest req) throws Exception {
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        JsonElement el = JsonParser.parseString(r.body());
        return el.getAsJsonObject();
    }
}
