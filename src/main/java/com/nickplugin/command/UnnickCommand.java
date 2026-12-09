package com.nickplugin.command;

import com.nickplugin.service.NickService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Resets your own nickname (/unnick) or force-resets another player's nickname (/unnick <player>).
 */
public final class UnnickCommand implements TabExecutor {
    private static final String PREFIX = "&8[&bNickPlugin&8] ";
    private final NickService service;

    public UnnickCommand(NickService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Usage: /unnick <player>");
                return true;
            }
            Player self = (Player) sender;
            if (!self.hasPermission("nickplugin.use")) {
                self.sendMessage(service.color("&cNo permission."));
                return true;
            }
            service.reset(self);
            return true;
        }

        if (!service.canUseAdminLookup(sender)) {
            sender.sendMessage(service.color(PREFIX + "&cNo permission."));
            return true;
        }

        Player target = service.findOnlineByNickOrReal(args[0]);
        if (target == null) {
            sender.sendMessage(service.color(PREFIX + "&cNo online player found with nick or name '&f" + args[0] + "&c'."));
            return true;
        }
        if (!service.hasActiveNick(target)) {
            sender.sendMessage(service.color(PREFIX + "&e" + service.realName(target) + " &7is not currently nicked."));
            return true;
        }
        service.forceReset(target, sender);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !service.canUseAdminLookup(sender)) {
            return Collections.emptyList();
        }
        Set<String> options = new LinkedHashSet<String>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (service.hasActiveNick(online)) {
                options.add(service.get(online).name());
                options.add(service.realName(online));
            }
        }
        List<String> matches = StringUtil.copyPartialMatches(args[0], options, new ArrayList<String>());
        Collections.sort(matches, String.CASE_INSENSITIVE_ORDER);
        return matches;
    }
}
