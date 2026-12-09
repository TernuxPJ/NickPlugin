package com.nickplugin.service;

import com.nickplugin.NickPlugin;
import com.nickplugin.hook.LuckPermsHook;
import com.nickplugin.hook.TabHook;
import com.nickplugin.model.NickProfile;
import com.nickplugin.util.ActionBar;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NickService {
    private static final Pattern VALID_USERNAME = Pattern.compile("^[A-Za-z0-9_]{3,16}$");
    private static final List<String> DEFAULT_PASSTHROUGH = Arrays.asList(
            "nick", "nickname", "realname", "rn", "nickcheck", "checknick", "nicklist",
            "unnick", "resetnick", "forceresetnick",
            "lp", "luckperms", "perm", "perms",
            "ban", "unban", "pardon", "tempban", "ipban", "ban-ip",
            "whitelist", "op", "deop", "say", "me", "broadcast", "bc"
    );
    private static final List<String> DEFAULT_CHAT_COMMANDS = Arrays.asList(
            "msg", "tell", "w", "whisper", "m", "pm", "t",
            "emsg", "etell", "ewhisper", "kick", "ekick"
    );

    private static final class NickState {
        volatile String realName;
        volatile String rank;
        volatile String skin;
        volatile String previousSkin;
        volatile String name;
        volatile String previousName;
        volatile String candidate;
        volatile boolean active;
        volatile boolean disguised;
    }

    private final NickPlugin plugin;
    private final NickStorage storage;
    private final NickDisguise disguise;
    private final SkinFetcher skinFetcher;

    private final Map<UUID, NickState> cache = new ConcurrentHashMap<UUID, NickState>();
    private final Set<UUID> awaitingChatInput = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());
    private final Set<UUID> acceptedDisclaimer = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());
    private final Map<UUID, Long> lastApplyMillis = new ConcurrentHashMap<UUID, Long>();

    public NickService(NickPlugin plugin, NickStorage storage, NickDisguise disguise, SkinFetcher skinFetcher) {
        this.plugin = plugin;
        this.storage = storage;
        this.disguise = disguise;
        this.skinFetcher = skinFetcher;
    }

    public void recordRealIdentity(Player player) {
        disguise.snapshotRealIdentity(player);
        NickState st = state(player);
        st.realName = disguise.getRealName(player);
    }

    private NickState state(Player player) {
        UUID uuid = player.getUniqueId();
        NickState existing = cache.get(uuid);
        if (existing != null) {
            return existing;
        }
        String path = "players." + uuid;
        String real = disguise.getRealName(player);
        NickState loaded = new NickState();
        loaded.realName = real;
        loaded.rank = storage.getString(path + ".rank", "DEFAULT");
        loaded.skin = storage.getString(path + ".skin", "normal");
        loaded.previousSkin = storage.getString(path + ".previous-skin", "normal");
        loaded.name = storage.getString(path + ".name", real);
        loaded.previousName = storage.getString(path + ".previous-name", "");
        loaded.candidate = storage.getString(path + ".candidate", "");
        loaded.active = storage.getBoolean(path + ".active", false);
        loaded.disguised = false;
        cache.put(uuid, loaded);
        return loaded;
    }

    public void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        awaitingChatInput.remove(uuid);
        acceptedDisclaimer.remove(uuid);
        NickState st = cache.get(uuid);
        if (st != null && st.disguised) {
            disguise.reset(player, false, null);
            st.disguised = false;
        }
        disguise.clearCache(uuid);
        cache.remove(uuid);
    }

    public void restoreOnShutdown(Player player) {
        UUID uuid = player.getUniqueId();
        awaitingChatInput.remove(uuid);
        acceptedDisclaimer.remove(uuid);
        NickState st = cache.get(uuid);
        if (st != null && st.disguised) {
            disguise.reset(player, false, null);
            st.disguised = false;
            TabHook.reset(player, realName(player), plugin.getConfig().getStringList("tab-hidden-lines"));
        }
    }

    public void flushStorageSync() {
        storage.saveSync();
    }

    public void reloadAll() {
        plugin.reloadConfig();
        skinFetcher.clearCache();
        skinFetcher.prewarm();
        for (Player online : Bukkit.getOnlinePlayers()) {
            NickState st = state(online);
            if (st.active) {
                if (isWorldDisabled(online.getWorld())) {
                    suspendForDisabledWorld(online);
                } else {
                    applyVisuals(online);
                }
            } else {
                TabHook.reset(online, realName(online), plugin.getConfig().getStringList("tab-hidden-lines"));
            }
        }
    }

    public void handleWorldChange(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        NickState st = state(player);
        if (!st.active) {
            return;
        }
        if (isWorldDisabled(player.getWorld())) {
            suspendForDisabledWorld(player);
        } else if (!st.disguised) {
            applyVisuals(player);
        } else {
            applyBukkitNames(player);
            applyTab(player);
            ActionBar.sendNicked(player);
        }
    }

    private void suspendForDisabledWorld(Player player) {
        NickState st = state(player);
        if (!st.disguised) {
            ActionBar.clear(player);
            return;
        }
        st.disguised = false;
        String real = realName(player);
        disguise.reset(player, true, () -> {
            if (!player.isOnline()) {
                return;
            }
            player.setDisplayName(real);
            player.setPlayerListName(null);
            TabHook.reset(player, real, plugin.getConfig().getStringList("tab-hidden-lines"));
            ActionBar.clear(player);
        });
        player.setDisplayName(real);
        player.setPlayerListName(null);
        TabHook.reset(player, real, plugin.getConfig().getStringList("tab-hidden-lines"));
        ActionBar.clear(player);
    }

    public boolean isWorldDisabled(World world) {
        if (world == null) {
            return false;
        }
        List<String> disabled = plugin.getConfig().getStringList("disabled-worlds");
        if (disabled == null || disabled.isEmpty()) {
            return false;
        }
        String worldName = world.getName();
        for (String item : disabled) {
            if (item != null && item.trim().equalsIgnoreCase(worldName)) {
                return true;
            }
        }
        return false;
    }

    public boolean shouldShowDisclaimer(Player player) {
        if (!plugin.getConfig().getBoolean("show-disclaimer-book", true)) {
            return false;
        }
        if (plugin.getConfig().getBoolean("disclaimer-once-per-session", true)) {
            return !acceptedDisclaimer.contains(player.getUniqueId());
        }
        return true;
    }

    public void markDisclaimerAccepted(Player player) {
        if (player != null) {
            acceptedDisclaimer.add(player.getUniqueId());
        }
    }

    public long getRemainingCooldownSeconds(Player player) {
        if (player == null || player.isOp()
                || player.hasPermission("nickplugin.bypass.cooldown")
                || player.hasPermission("nickplugin.admin")
                || player.hasPermission("nickplugin.developer")) {
            return 0L;
        }
        int cooldownSec = plugin.getConfig().getInt("nick-cooldown-seconds", 10);
        if (cooldownSec <= 0) {
            return 0L;
        }
        Long last = lastApplyMillis.get(player.getUniqueId());
        if (last == null) {
            return 0L;
        }
        long elapsedMs = System.currentTimeMillis() - last.longValue();
        long remainingMs = (cooldownSec * 1000L) - elapsedMs;
        if (remainingMs <= 0L) {
            return 0L;
        }
        return (remainingMs + 999L) / 1000L;
    }

    public void markCooldownUsed(Player player) {
        if (player != null) {
            lastApplyMillis.put(player.getUniqueId(), Long.valueOf(System.currentTimeMillis()));
        }
    }

    public void beginChatInput(Player player) {
        awaitingChatInput.add(player.getUniqueId());
    }

    public boolean consumeChatInput(Player player) {
        return player != null && awaitingChatInput.remove(player.getUniqueId());
    }

    public void cancelChatInput(Player player) {
        if (player != null) {
            awaitingChatInput.remove(player.getUniqueId());
        }
    }

    public NickProfile get(Player player) {
        NickState st = state(player);
        return new NickProfile(st.rank, st.skin, st.name);
    }

    public String realName(Player player) {
        NickState st = state(player);
        return st.realName != null ? st.realName : disguise.getRealName(player);
    }

    public String previousNick(Player player) {
        NickState st = state(player);
        String real = realName(player);
        if (st.previousName != null && !st.previousName.isEmpty() && !st.previousName.equalsIgnoreCase(real)) {
            return st.previousName;
        }
        if (st.name != null && !st.name.isEmpty() && !st.name.equalsIgnoreCase(real)) {
            return st.name;
        }
        return null;
    }

    public String validateCustomName(Player player, String raw) {
        if (raw == null) {
            return "You cannot enter an empty username.";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "You cannot enter an empty username.";
        }
        if (trimmed.length() < 3 || trimmed.length() > 16) {
            return "Usernames must be 3 to 16 characters long.";
        }
        if (!VALID_USERNAME.matcher(trimmed).matches()) {
            return "Use only letters (A-Z), numbers (0-9), and underscores (_).";
        }

        boolean bypassFilter = player.isOp()
                || player.hasPermission("nickplugin.bypass.filter")
                || player.hasPermission("nickplugin.developer");

        if (!bypassFilter) {
            List<String> blocked = plugin.getConfig().getStringList("blocked-custom-names");
            if (blocked != null) {
                for (String b : blocked) {
                    if (b != null && b.trim().equalsIgnoreCase(trimmed)) {
                        return "That username is not allowed.";
                    }
                }
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            List<String> blockedSubs = plugin.getConfig().getStringList("blocked-custom-substrings");
            if (blockedSubs != null) {
                for (String sub : blockedSubs) {
                    if (sub != null) {
                        String cleanSub = sub.trim().toLowerCase(Locale.ROOT);
                        if (!cleanSub.isEmpty() && lower.contains(cleanSub)) {
                            return "That username contains a blocked word.";
                        }
                    }
                }
            }
        }

        UUID selfId = player.getUniqueId();
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.getUniqueId().equals(selfId)) {
                continue;
            }
            if (realName(other).equalsIgnoreCase(trimmed) || shownName(other).equalsIgnoreCase(trimmed)) {
                return "That username is already used by an online player.";
            }
        }
        return null;
    }

    public void setCandidate(Player p, String customName) {
        NickState st = state(p);
        String clean = disguise.sanitizeNick(customName);
        st.candidate = clean;
        storage.set("players." + p.getUniqueId() + ".candidate", clean);
    }

    public boolean isOpCommandRealNameEnabled() {
        return plugin.getConfig().getBoolean("op-see-real-in-commands", true);
    }

    public boolean canSeeRealNames(CommandSender sender) {
        if (sender == null) {
            return false;
        }
        return sender.isOp() || sender.hasPermission("nickplugin.see.real") || sender.hasPermission("nickplugin.developer");
    }

    public boolean canUseAdminLookup(CommandSender sender) {
        if (sender == null) {
            return false;
        }
        return sender.isOp() || sender.hasPermission("nickplugin.admin") || sender.hasPermission("nickplugin.developer");
    }

    public Player findOnlineByNickOrReal(String query) {
        if (query == null || query.trim().isEmpty()) {
            return null;
        }
        String trimmed = query.trim();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (hasActiveNick(online) && get(online).name().equalsIgnoreCase(trimmed)) {
                return online;
            }
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (realName(online).equalsIgnoreCase(trimmed)) {
                return online;
            }
        }
        return null;
    }

    public String findRealNameByNick(String nick) {
        if (nick == null || nick.isEmpty()) {
            return null;
        }
        for (NickState st : cache.values()) {
            if (st.disguised && st.name != null && st.realName != null && st.name.equalsIgnoreCase(nick)) {
                return st.realName;
            }
        }
        return null;
    }

    public String findNickByRealName(String realName) {
        if (realName == null || realName.isEmpty()) {
            return null;
        }
        for (NickState st : cache.values()) {
            if (st.disguised && st.realName != null && st.name != null && st.realName.equalsIgnoreCase(realName)) {
                return st.name;
            }
        }
        return null;
    }

    public List<String> getOnlineRealNamesMatching(String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<String>();
        for (NickState st : cache.values()) {
            if (st.disguised && st.realName != null && st.realName.toLowerCase(Locale.ROOT).startsWith(lower)) {
                matches.add(st.realName);
            }
        }
        return matches;
    }

    public boolean isKnownOnlineName(String candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        for (NickState st : cache.values()) {
            if (st.realName != null && st.realName.equalsIgnoreCase(candidate)) {
                return true;
            }
            if (st.disguised && st.name != null && st.name.equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    public String maskMessageForPlayer(String message, Player player) {
        if (message == null || message.isEmpty() || player == null || !isNicked(player)) {
            return message;
        }
        String real = realName(player);
        String nick = shownName(player);
        if (real == null || real.isEmpty() || real.equalsIgnoreCase(nick)) {
            return message;
        }
        return replaceWordIgnoreCase(message, real, nick);
    }

    public String maskMessageAllNicked(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String updated = message;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (isNicked(online)) {
                String real = realName(online);
                String nick = shownName(online);
                if (real != null && !real.isEmpty() && !real.equalsIgnoreCase(nick)) {
                    updated = replaceWordIgnoreCase(updated, real, nick);
                }
            }
        }
        return updated;
    }

    private static String replaceWordIgnoreCase(String text, String target, String replacement) {
        Pattern pattern = Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(target) + "(?![A-Za-z0-9_])");
        return pattern.matcher(text).replaceAll(Matcher.quoteReplacement(replacement));
    }

    public String rewriteCommandForOp(String rawCommand, boolean hasLeadingSlash) {
        if (!isOpCommandRealNameEnabled() || rawCommand == null || rawCommand.isEmpty()) {
            return rawCommand;
        }
        String body = hasLeadingSlash && rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
        String[] parts = body.split(" ", -1);
        if (parts.length < 2) {
            return rawCommand;
        }

        String label = parts[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0 && colon + 1 < label.length()) {
            label = label.substring(colon + 1);
        }

        if (getPassthroughCommands().contains(label)) {
            return rawCommand;
        }

        boolean firstArgOnly = getChatMessageCommands().contains(label);
        int limit = firstArgOnly ? Math.min(2, parts.length) : parts.length;
        boolean changed = false;

        for (int i = 1; i < limit; i++) {
            String token = parts[i];
            if (token.isEmpty()) {
                continue;
            }
            String nick = findNickByRealName(token);
            if (nick != null && !nick.equalsIgnoreCase(token)) {
                parts[i] = nick;
                changed = true;
            }
        }

        if (!changed) {
            return rawCommand;
        }

        StringBuilder rebuilt = new StringBuilder(rawCommand.length() + 16);
        if (hasLeadingSlash) {
            rebuilt.append('/');
        }
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                rebuilt.append(' ');
            }
            rebuilt.append(parts[i]);
        }
        return rebuilt.toString();
    }

    private Set<String> getPassthroughCommands() {
        List<String> list = plugin.getConfig().getStringList("real-name-passthrough-commands");
        if (list == null || list.isEmpty()) {
            list = DEFAULT_PASSTHROUGH;
        }
        Set<String> set = new HashSet<String>();
        for (String item : list) {
            if (item != null) {
                set.add(item.trim().toLowerCase(Locale.ROOT));
            }
        }
        return set;
    }

    private Set<String> getChatMessageCommands() {
        List<String> list = plugin.getConfig().getStringList("chat-message-commands");
        if (list == null || list.isEmpty()) {
            list = DEFAULT_CHAT_COMMANDS;
        }
        Set<String> set = new HashSet<String>();
        for (String item : list) {
            if (item != null) {
                set.add(item.trim().toLowerCase(Locale.ROOT));
            }
        }
        return set;
    }

    public String findRankKey(String input) {
        if (input == null) {
            return null;
        }
        for (String key : ranks()) {
            if (key.equalsIgnoreCase(input)) {
                return key;
            }
        }
        return null;
    }

    public boolean setRank(Player p, String rankInput) {
        String key = findRankKey(rankInput);
        if (key == null || !plugin.getConfig().isString("ranks." + key)) {
            return false;
        }
        NickState st = state(p);
        st.rank = key;
        storage.set("players." + p.getUniqueId() + ".rank", key);
        if (isNicked(p)) {
            applyVisuals(p);
        }
        return true;
    }

    public String setSkin(Player p, String skinInput) {
        NickState st = state(p);
        String chosen = skinInput == null ? "normal" : skinInput.toLowerCase(Locale.ROOT);
        if ("previous".equals(chosen)) {
            chosen = (st.previousSkin != null && !st.previousSkin.isEmpty()) ? st.previousSkin : "normal";
        } else {
            st.previousSkin = st.skin;
            storage.set("players." + p.getUniqueId() + ".previous-skin", st.previousSkin);
        }
        st.skin = chosen;
        storage.set("players." + p.getUniqueId() + ".skin", chosen);
        if ("random".equals(chosen)) {
            skinFetcher.prefetchRandom();
        }
        if (isNicked(p)) {
            applyVisuals(p);
        }
        return chosen;
    }

    public String randomName(Player p) {
        List<String> names = new ArrayList<String>(plugin.getConfig().getStringList("random-names"));
        if (names.isEmpty()) {
            names.add("PixelPilot");
        }
        NickState st = state(p);
        String currentName = st.name;
        String currentCandidate = st.candidate;

        List<String> pool = new ArrayList<String>(names);
        if (pool.size() > 1) {
            pool.removeIf(n -> n.equalsIgnoreCase(currentCandidate));
        }
        if (pool.size() > 1) {
            pool.removeIf(n -> n.equalsIgnoreCase(currentName));
        }
        if (pool.isEmpty()) {
            pool = names;
        }

        String value = disguise.sanitizeNick(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
        st.candidate = value;
        storage.set("players." + p.getUniqueId() + ".candidate", value);
        return value;
    }

    public String candidate(Player p) {
        NickState st = state(p);
        if (st.candidate == null || st.candidate.trim().isEmpty()) {
            return randomName(p);
        }
        return st.candidate;
    }

    public void useCandidate(Player p) {
        NickState st = state(p);
        String chosen = disguise.sanitizeNick(candidate(p));
        if (st.name != null && !st.name.equalsIgnoreCase(chosen) && !st.name.equalsIgnoreCase(realName(p))) {
            st.previousName = st.name;
            storage.set("players." + p.getUniqueId() + ".previous-name", st.previousName);
        }
        st.name = chosen;
        storage.set("players." + p.getUniqueId() + ".name", chosen);
        markCooldownUsed(p);
        applySilently(p);
    }

    public void reset(Player p) {
        resetInternal(p, "&aNickname reset.");
    }

    public void forceReset(Player target, CommandSender actor) {
        resetInternal(target, "&eYour nickname was reset by an administrator.");
        if (actor != null && !(actor instanceof Player && ((Player) actor).getUniqueId().equals(target.getUniqueId()))) {
            actor.sendMessage(color("&8[&bNickPlugin&8] &aReset nickname for &f" + realName(target) + "&a."));
        }
    }

    private void resetInternal(Player p, String playerMessage) {
        awaitingChatInput.remove(p.getUniqueId());
        NickState st = state(p);
        if (st.active && st.name != null && !st.name.equalsIgnoreCase(realName(p))) {
            st.previousName = st.name;
            storage.set("players." + p.getUniqueId() + ".previous-name", st.previousName);
        }
        st.active = false;
        boolean wasDisguised = st.disguised;
        st.disguised = false;
        storage.set("players." + p.getUniqueId() + ".active", false);

        String real = realName(p);
        if (wasDisguised) {
            disguise.reset(p, true, () -> {
                if (!p.isOnline()) {
                    return;
                }
                p.setDisplayName(real);
                p.setPlayerListName(null);
                TabHook.reset(p, real, plugin.getConfig().getStringList("tab-hidden-lines"));
                ActionBar.clear(p);
            });
        }
        p.setDisplayName(real);
        p.setPlayerListName(null);
        TabHook.reset(p, real, plugin.getConfig().getStringList("tab-hidden-lines"));
        ActionBar.clear(p);
        if (playerMessage != null && !playerMessage.isEmpty()) {
            p.sendMessage(color(playerMessage));
        }
    }

    public List<String> ranks() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("ranks");
        if (section == null) {
            return Collections.emptyList();
        }
        return new ArrayList<String>(section.getKeys(false));
    }

    public void applySilently(Player p) {
        NickState st = state(p);
        st.active = true;
        storage.set("players." + p.getUniqueId() + ".active", true);
        if (isWorldDisabled(p.getWorld())) {
            suspendForDisabledWorld(p);
            return;
        }
        applyVisuals(p);
    }

    public void applyVisuals(Player p) {
        NickState st = state(p);
        if (!st.active || isWorldDisabled(p.getWorld())) {
            suspendForDisabledWorld(p);
            return;
        }
        String nick = disguise.sanitizeNick(st.name);
        st.name = nick;
        st.disguised = true;

        SkinFetcher.SkinTexture skinTexture = null;
        boolean needsAsyncSkinFetch = false;
        if ("random".equalsIgnoreCase(st.skin)
                && plugin.getConfig().getMapList("random-skins").isEmpty()
                && plugin.getConfig().getBoolean("fetch-random-skins-online", true)) {
            skinTexture = skinFetcher.getRandomCached();
            if (skinTexture == null) {
                needsAsyncSkinFetch = true;
            }
        }

        disguise.apply(p, nick, st.skin, skinTexture, () -> {
            if (!p.isOnline() || !isNicked(p)) {
                return;
            }
            applyBukkitNames(p);
            applyTab(p);
            ActionBar.sendNicked(p);
        });

        applyBukkitNames(p);
        applyTab(p);
        ActionBar.sendNicked(p);

        if (needsAsyncSkinFetch) {
            final String expectedNick = nick;
            skinFetcher.fetchRandomAsync(fetched -> {
                if (fetched == null || !p.isOnline() || !isNicked(p)) {
                    return;
                }
                NickState current = state(p);
                if ("random".equalsIgnoreCase(current.skin) && expectedNick.equalsIgnoreCase(current.name)) {
                    disguise.apply(p, expectedNick, current.skin, fetched, () -> {
                        if (!p.isOnline() || !isNicked(p)) {
                            return;
                        }
                        applyBukkitNames(p);
                        applyTab(p);
                        ActionBar.sendNicked(p);
                    });
                }
            });
        }
    }

    private void applyBukkitNames(Player p) {
        String shown = formattedName(p);
        p.setDisplayName(shown);

        // 1.8.8 tab list display names use full chat components (no 16-char limit).
        try {
            p.setPlayerListName(shown);
        } catch (IllegalArgumentException ex) {
            String list = shown.length() > 16 ? shown.substring(0, 16) : shown;
            if (list.endsWith("\u00A7")) {
                list = list.substring(0, list.length() - 1);
            }
            p.setPlayerListName(list);
        }
    }

    public void applyTab(Player p) {
        if (isNicked(p)) {
            String forcedTeam = null;
            if (plugin.getConfig().getBoolean("tab-force-sorting", false)) {
                String rawTeam = "nb_" + sortPriority(p) + "_" + shownName(p);
                forcedTeam = rawTeam.length() > 16 ? rawTeam.substring(0, 16) : rawTeam;
            }
            TabHook.apply(
                    p,
                    shownPrefix(p),
                    shownName(p),
                    forcedTeam,
                    plugin.getConfig().getBoolean("hide-nametag", false),
                    plugin.getConfig().getStringList("tab-hidden-lines")
            );
        } else {
            TabHook.reset(p, realName(p), plugin.getConfig().getStringList("tab-hidden-lines"));
        }
    }

    public String formattedName(Player p) {
        return shownPrefix(p) + shownName(p);
    }

    public String shownName(Player p) {
        return isNicked(p) ? get(p).name() : realName(p);
    }

    public String shownRank(Player p) {
        return isNicked(p) ? get(p).rank() : "";
    }

    public String sortPriority(Player p) {
        if (!isNicked(p)) {
            return "00";
        }
        String rank = get(p).rank();
        return plugin.getConfig().getString("rank-sort-priority." + rank, "99");
    }

    public String shownPrefix(Player p) {
        if (isNicked(p)) {
            return color(plugin.getConfig().getString("ranks." + get(p).rank(), "&7"));
        }
        return color(LuckPermsHook.prefix(p));
    }

    public String shownSuffix(Player p) {
        if (isNicked(p)) {
            return "";
        }
        return color(LuckPermsHook.suffix(p));
    }

    /**
     * True if the player has a nick enabled in data.yml (even if temporarily suspended in a disabled lobby world).
     */
    public boolean hasActiveNick(Player p) {
        return state(p).active;
    }

    /**
     * True if the player is actively disguised in their current world.
     */
    public boolean isNicked(Player p) {
        NickState st = state(p);
        return st.active && !isWorldDisabled(p.getWorld());
    }

    public String color(String text) {
        if (text == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
