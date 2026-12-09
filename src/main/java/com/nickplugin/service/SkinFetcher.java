package com.nickplugin.service;

import com.nickplugin.NickPlugin;
import org.bukkit.Bukkit;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight, zero-dependency async Minecraft skin texture fetcher and cache.
 * Uses Ashcon API with Mojang SessionServer fallback. Never blocks the main server thread.
 */
public final class SkinFetcher {
    public static final class SkinTexture {
        public final String value;
        public final String signature;

        public SkinTexture(String value, String signature) {
            this.value = value;
            this.signature = signature;
        }
    }

    private static final int TIMEOUT_MS = 3500;
    private static final Pattern VALUE_PATTERN = Pattern.compile("\"value\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SIGNATURE_PATTERN = Pattern.compile("\"signature\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern ID_PATTERN = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]{32})\"");

    private final NickPlugin plugin;
    private final Map<String, SkinTexture> cache = new ConcurrentHashMap<String, SkinTexture>();
    private final Map<String, Long> failedUntil = new ConcurrentHashMap<String, Long>();

    public SkinFetcher(NickPlugin plugin) {
        this.plugin = plugin;
    }

    public void prewarm() {
        if (!plugin.getConfig().getBoolean("fetch-random-skins-online", true)) {
            return;
        }
        List<String> players = plugin.getConfig().getStringList("random-skin-players");
        if (players == null || players.isEmpty()) {
            return;
        }
        List<String> pool = new ArrayList<String>(players);
        int toFetch = Math.min(3, pool.size());
        for (int i = 0; i < toFetch; i++) {
            String picked = pool.remove(ThreadLocalRandom.current().nextInt(pool.size()));
            if (picked != null && !picked.trim().isEmpty()) {
                fetchByUsernameAsync(picked.trim(), null);
            }
        }
    }

    public void clearCache() {
        cache.clear();
        failedUntil.clear();
    }

    public SkinTexture getRandomCached() {
        if (cache.isEmpty()) {
            return null;
        }
        List<SkinTexture> values = new ArrayList<SkinTexture>(cache.values());
        if (values.isEmpty()) {
            return null;
        }
        return values.get(ThreadLocalRandom.current().nextInt(values.size()));
    }

    public void prefetchRandom() {
        fetchRandomAsync(null);
    }

    public void fetchRandomAsync(Consumer<SkinTexture> onMainThread) {
        if (!plugin.getConfig().getBoolean("fetch-random-skins-online", true)) {
            if (onMainThread != null) {
                runSync(() -> onMainThread.accept(null));
            }
            return;
        }
        List<String> players = plugin.getConfig().getStringList("random-skin-players");
        if (players == null || players.isEmpty()) {
            if (onMainThread != null) {
                runSync(() -> onMainThread.accept(null));
            }
            return;
        }
        String picked = players.get(ThreadLocalRandom.current().nextInt(players.size()));
        if (picked == null || picked.trim().isEmpty()) {
            if (onMainThread != null) {
                runSync(() -> onMainThread.accept(null));
            }
            return;
        }
        fetchByUsernameAsync(picked.trim(), onMainThread);
    }

    public void fetchByUsernameAsync(String username, Consumer<SkinTexture> onMainThread) {
        final String key = username.toLowerCase(Locale.ROOT);
        SkinTexture cached = cache.get(key);
        if (cached != null) {
            if (onMainThread != null) {
                runSync(() -> onMainThread.accept(cached));
            }
            return;
        }

        Long retryAt = failedUntil.get(key);
        if (retryAt != null && System.currentTimeMillis() < retryAt.longValue()) {
            if (onMainThread != null) {
                runSync(() -> onMainThread.accept(getRandomCached()));
            }
            return;
        }

        if (!plugin.isEnabled()) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            SkinTexture fetched = fetchBlocking(username);
            if (fetched != null) {
                cache.put(key, fetched);
                failedUntil.remove(key);
            } else {
                // Avoid spamming remote endpoints for 5 minutes if unreachable.
                failedUntil.put(key, Long.valueOf(System.currentTimeMillis() + 300000L));
            }
            if (onMainThread != null && plugin.isEnabled()) {
                final SkinTexture result = fetched != null ? fetched : getRandomCached();
                runSync(() -> onMainThread.accept(result));
            }
        });
    }

    private void runSync(Runnable action) {
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, action);
        }
    }

    private SkinTexture fetchBlocking(String username) {
        // 1. Try Ashcon API (single HTTP call returning signed value + signature).
        String ashconJson = httpGet("https://api.ashcon.app/mojang/v2/user/" + username);
        SkinTexture tex = parseTexture(ashconJson);
        if (tex != null) {
            return tex;
        }

        // 2. Fallback: Mojang UUID lookup -> SessionServer signed profile.
        String profileJson = httpGet("https://api.mojang.com/users/profiles/minecraft/" + username);
        if (profileJson == null) {
            return null;
        }
        Matcher idMatcher = ID_PATTERN.matcher(profileJson);
        if (!idMatcher.find()) {
            return null;
        }
        String uuidNoDashes = idMatcher.group(1);
        String sessionJson = httpGet("https://sessionserver.mojang.com/session/minecraft/profile/" + uuidNoDashes + "?unsigned=false");
        return parseTexture(sessionJson);
    }

    private static SkinTexture parseTexture(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        Matcher valM = VALUE_PATTERN.matcher(json);
        Matcher sigM = SIGNATURE_PATTERN.matcher(json);
        if (valM.find() && sigM.find()) {
            String val = valM.group(1);
            String sig = sigM.group(1);
            if (val != null && !val.isEmpty() && sig != null && !sig.isEmpty()) {
                return new SkinTexture(val, sig);
            }
        }
        return null;
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "NickPlugin/" + plugin.getDescription().getVersion());
            if (conn.getResponseCode() != 200) {
                return null;
            }
            InputStream stream = conn.getInputStream();
            if (stream == null) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
