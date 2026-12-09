package com.nickplugin;

import com.nickplugin.command.NickCommand;
import com.nickplugin.command.RealNameCommand;
import com.nickplugin.command.UnnickCommand;
import com.nickplugin.hook.CommandTabHook;
import com.nickplugin.hook.PapiHook;
import com.nickplugin.hook.TabHook;
import com.nickplugin.listener.NickListener;
import com.nickplugin.service.NickDisguise;
import com.nickplugin.service.NickService;
import com.nickplugin.service.NickStorage;
import com.nickplugin.service.SkinFetcher;
import com.nickplugin.util.ActionBar;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class NickPlugin extends JavaPlugin {
    private NickStorage nickStorage;
    private SkinFetcher skinFetcher;
    private NickDisguise nickDisguise;
    private NickService nickService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        nickStorage = new NickStorage(this);
        skinFetcher = new SkinFetcher(this);
        nickDisguise = new NickDisguise(this);
        nickService = new NickService(this, nickStorage, nickDisguise, skinFetcher);

        RealNameCommand realNameCommand = new RealNameCommand(nickService);
        UnnickCommand unnickCommand = new UnnickCommand(nickService);

        PluginCommand nickCmd = getCommand("nick");
        if (nickCmd != null) {
            NickCommand command = new NickCommand(this, nickService, realNameCommand);
            nickCmd.setExecutor(command);
            nickCmd.setTabCompleter(command);
        } else {
            getLogger().severe("Command 'nick' is missing from plugin.yml!");
        }

        PluginCommand realNameCmd = getCommand("realname");
        if (realNameCmd != null) {
            realNameCmd.setExecutor(realNameCommand);
            realNameCmd.setTabCompleter(realNameCommand);
        } else {
            getLogger().severe("Command 'realname' is missing from plugin.yml!");
        }

        PluginCommand unnickCmd = getCommand("unnick");
        if (unnickCmd != null) {
            unnickCmd.setExecutor(unnickCommand);
            unnickCmd.setTabCompleter(unnickCommand);
        } else {
            getLogger().severe("Command 'unnick' is missing from plugin.yml!");
        }

        getServer().getPluginManager().registerEvents(new NickListener(this, nickService), this);

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                if (PapiHook.register(this)) {
                    getLogger().info("Hooked into PlaceholderAPI (%nickplugin_...% placeholders).");
                }
            } catch (Throwable t) {
                getLogger().warning("PlaceholderAPI hook failed: " + t.getMessage());
            }
        } else {
            getLogger().warning("PlaceholderAPI not found: LPC and placeholder configs cannot show nicks.");
        }

        // Hook into TAB if installed (retry once on tick 1 in case TAB initializes late).
        if (!TabHook.init(this, nickService) && Bukkit.getPluginManager().getPlugin("TAB") != null) {
            Bukkit.getScheduler().runTask(this, () -> {
                if (TabHook.init(this, nickService)) {
                    reapplyOnlinePlayers();
                }
            });
        }

        // Snapshot, inject packet hook, and re-apply to online players (e.g. after /reload).
        for (Player player : Bukkit.getOnlinePlayers()) {
            nickService.recordRealIdentity(player);
            CommandTabHook.inject(this, nickService, player);
        }
        reapplyOnlinePlayers();

        // Pre-warm a few random skins asynchronously in the background.
        skinFetcher.prewarm();

        // Action bar ticker: &fYou are currently &cNICKED
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (nickService.isNicked(player)) {
                    ActionBar.sendNicked(player);
                }
            }
        }, 20L, 40L);
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            CommandTabHook.uninject(player);
            if (nickService != null) {
                nickService.restoreOnShutdown(player);
            }
        }
        CommandTabHook.clearAll();
        if (nickService != null) {
            nickService.flushStorageSync();
        }
    }

    private void reapplyOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (nickService.hasActiveNick(player)) {
                nickService.applySilently(player);
            }
        }
    }

    public NickService getNickService() {
        return nickService;
    }

    public NickDisguise getNickDisguise() {
        return nickDisguise;
    }

    public NickStorage getNickStorage() {
        return nickStorage;
    }
}
