package com.nickplugin.hook;

import com.nickplugin.NickPlugin;
import com.nickplugin.service.NickService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class NickExpansion extends PlaceholderExpansion {
    private final NickPlugin plugin;

    public NickExpansion(NickPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "nickplugin";
    }

    @Override
    public String getAuthor() {
        return "Oryvex";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        if (params == null || offline == null || !offline.isOnline()) {
            return "";
        }
        Player player = offline.getPlayer();
        if (player == null) {
            return "";
        }
        NickService s = plugin.getNickService();
        switch (params.toLowerCase(Locale.ROOT)) {
            case "name":
                return s.shownName(player);
            case "prefix":
                return s.shownPrefix(player);
            case "suffix":
                return s.shownSuffix(player);
            case "displayname":
                return s.shownPrefix(player) + s.shownName(player) + s.shownSuffix(player);
            case "realname":
                return s.realName(player);
            case "is_nicked":
                return String.valueOf(s.isNicked(player));
            case "rank":
                return s.shownRank(player);
            case "sort":
                return s.sortPriority(player);
            default:
                return null;
        }
    }
}
