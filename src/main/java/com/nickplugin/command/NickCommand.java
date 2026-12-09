package com.nickplugin.command;

import com.nickplugin.NickPlugin;
import com.nickplugin.service.NickService;
import com.nickplugin.ui.NickBook;
import com.nickplugin.ui.SignGui;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class NickCommand implements TabExecutor {
    private static final String PREFIX = "&8[&bNickPlugin&8] ";
    private static final List<String> SUBCOMMANDS = Arrays.asList("rank", "skin", "name", "custom", "reset");
    private static final List<String> ADMIN_SUBCOMMANDS = Arrays.asList("rank", "skin", "name", "custom", "reset", "check", "list", "reload");
    private static final List<String> SKIN_OPTIONS = Arrays.asList("normal", "alex", "steve", "random", "previous");
    private static final List<String> NAME_OPTIONS = Arrays.asList("random", "custom", "sign", "chat", "reuse", "previous");

    private final NickPlugin plugin;
    private final NickService service;
    private final RealNameCommand realNameCommand;

    public NickCommand(NickPlugin plugin, NickService service, RealNameCommand realNameCommand) {
        this.plugin = plugin;
        this.service = service;
        this.realNameCommand = realNameCommand;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Admin/Developer subcommands work from both players and console.
        if (args.length > 0) {
            String first = args[0].toLowerCase(Locale.ROOT);
            if ("reload".equals(first)) {
                if (!service.canUseAdminLookup(sender)) {
                    sender.sendMessage(service.color(PREFIX + "&cNo permission."));
                    return true;
                }
                service.reloadAll();
                sender.sendMessage(service.color(PREFIX + "&aReloaded config.yml and refreshed online nicked players."));
                return true;
            }
            if ("list".equals(first)) {
                if (!service.canUseAdminLookup(sender)) {
                    sender.sendMessage(service.color(PREFIX + "&cNo permission."));
                    return true;
                }
                realNameCommand.sendNickedList(sender);
                return true;
            }
            if ("check".equals(first) || "realname".equals(first)) {
                if (!service.canUseAdminLookup(sender)) {
                    sender.sendMessage(service.color(PREFIX + "&cNo permission."));
                    return true;
                }
                if (args.length > 1) {
                    realNameCommand.sendLookup(sender, args[1]);
                } else {
                    realNameCommand.sendNickedList(sender);
                }
                return true;
            }
            if ("reset".equals(first) && args.length > 1) {
                if (!service.canUseAdminLookup(sender)) {
                    sender.sendMessage(service.color(PREFIX + "&cNo permission."));
                    return true;
                }
                Player target = service.findOnlineByNickOrReal(args[1]);
                if (target == null) {
                    sender.sendMessage(service.color(PREFIX + "&cNo online player found with nick or name '&f" + args[1] + "&c'."));
                    return true;
                }
                if (!service.hasActiveNick(target)) {
                    sender.sendMessage(service.color(PREFIX + "&e" + service.realName(target) + " &7is not currently nicked."));
                    return true;
                }
                service.forceReset(target, sender);
                return true;
            }
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage("Console usage: /nick reload | /nick list | /nick check <name> | /nick reset <player>");
            return true;
        }
        Player player = (Player) sender;
        if (!player.hasPermission("nickplugin.use")) {
            player.sendMessage(service.color("&cNo permission."));
            return true;
        }
        if (args.length == 0) {
            if (service.shouldShowDisclaimer(player)) {
                NickBook.openDisclaimer(plugin, player, service);
            } else {
                NickBook.openRank(plugin, player, service);
            }
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if ("_agree".equals(sub)) {
            service.markDisclaimerAccepted(player);
            openNextTick(() -> NickBook.openRank(plugin, player, service));
            return true;
        }

        if ("reset".equals(sub)) {
            service.reset(player);
            return true;
        }

        if ("custom".equals(sub)) {
            if (!player.hasPermission("nickplugin.custom")) {
                player.sendMessage(service.color("&cYou do not have permission to use custom nicknames."));
                return true;
            }
            if (args.length > 1) {
                handleCustomSubmission(player, args[1]);
            } else {
                openNextTick(() -> NickBook.openCustomName(plugin, player, service));
            }
            return true;
        }

        if ("rank".equals(sub)) {
            if (args.length > 1) {
                String rankKey = service.findRankKey(args[1]);
                if (rankKey != null && service.setRank(player, rankKey)) {
                    player.sendMessage(service.color("&aYou set your nick rank to " + rankKey));
                    openNextTick(() -> NickBook.openSkin(plugin, player, service));
                } else {
                    player.sendMessage(service.color("&cInvalid rank. Choose one from the book."));
                    openNextTick(() -> NickBook.openRank(plugin, player, service));
                }
            } else {
                NickBook.openRank(plugin, player, service);
            }
            return true;
        }

        if ("skin".equals(sub)) {
            if (args.length > 1) {
                String savedSkin = service.setSkin(player, args[1]);
                player.sendMessage(service.color("&aYou set your nick skin to " + savedSkin.toUpperCase(Locale.ROOT) + "!"));
                openNextTick(() -> NickBook.openName(plugin, player, service));
            } else {
                NickBook.openSkin(plugin, player, service);
            }
            return true;
        }

        if ("name".equals(sub)) {
            if (args.length == 1) {
                openNextTick(() -> NickBook.openName(plugin, player, service));
                return true;
            }
            String arg = args[1];
            if ("random".equalsIgnoreCase(arg)) {
                player.sendMessage(service.color("&aGenerating a unique random name. Please wait..."));
                openNextTick(() -> NickBook.openRandomName(plugin, player, service));
            } else if ("previous".equalsIgnoreCase(arg)) {
                applyCandidateAndConfirm(player);
            } else if ("reuse".equalsIgnoreCase(arg)) {
                String prev = service.previousNick(player);
                if (prev == null || prev.isEmpty()) {
                    player.sendMessage(service.color("&cYou do not have a previous nickname to reuse."));
                    openNextTick(() -> NickBook.openName(plugin, player, service));
                } else {
                    service.setCandidate(player, prev);
                    applyCandidateAndConfirm(player);
                }
            } else if ("custom".equalsIgnoreCase(arg) || "sign".equalsIgnoreCase(arg)) {
                if (!player.hasPermission("nickplugin.custom")) {
                    player.sendMessage(service.color("&cYou do not have permission to use custom nicknames."));
                    return true;
                }
                openSignOrChatFallback(player);
            } else if ("chat".equalsIgnoreCase(arg)) {
                if (!player.hasPermission("nickplugin.custom")) {
                    player.sendMessage(service.color("&cYou do not have permission to use custom nicknames."));
                    return true;
                }
                startChatInput(player);
            } else {
                if (!player.hasPermission("nickplugin.custom")) {
                    player.sendMessage(service.color("&cYou do not have permission to use custom nicknames."));
                    return true;
                }
                handleCustomSubmission(player, arg);
            }
            return true;
        }

        if ("_use".equals(sub)) {
            applyCandidateAndConfirm(player);
            return true;
        }

        NickBook.openRank(plugin, player, service);
        return true;
    }

    private void openSignOrChatFallback(Player player) {
        service.cancelChatInput(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            boolean opened = SignGui.open(plugin, player, entered -> handleCustomSubmission(player, entered));
            if (opened) {
                player.sendMessage(service.color("&aEnter your custom nickname on the sign (or run &e/nick name <name>&a)."));
            } else {
                startChatInput(player);
            }
        }, 2L);
    }

    private void startChatInput(Player player) {
        service.beginChatInput(player);
        player.sendMessage(service.color("&aType your custom nickname in chat now (3-16 chars). Type &ccancel &ato cancel."));
    }

    private void handleCustomSubmission(Player player, String rawName) {
        if (!player.isOnline()) {
            return;
        }
        String error = service.validateCustomName(player, rawName);
        if (error != null) {
            player.sendMessage(service.color("&c" + error));
            openNextTick(() -> NickBook.openInvalidName(plugin, player, service, error));
            return;
        }
        String clean = rawName.trim();
        service.setCandidate(player, clean);
        openNextTick(() -> NickBook.openCustomConfirm(plugin, player, service, clean));
    }

    private void applyCandidateAndConfirm(Player player) {
        long remaining = service.getRemainingCooldownSeconds(player);
        if (remaining > 0L) {
            player.sendMessage(service.color("&cPlease wait &e" + remaining + "s &cbefore changing your nickname again."));
            return;
        }
        service.useCandidate(player);
        if (service.isWorldDisabled(player.getWorld())) {
            player.sendMessage(service.color("&aNickname saved as &f" + service.get(player).name()
                    + "&a! You will be nicked when you enter a game world."));
        } else {
            player.sendMessage(service.color("&aYou are now nicked as " + service.get(player).name() + "!"));
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> NickBook.openConfirmation(plugin, player, service), 3L);
    }

    private void openNextTick(Runnable action) {
        Bukkit.getScheduler().runTaskLater(plugin, action, 1L);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> base = service.canUseAdminLookup(sender) ? ADMIN_SUBCOMMANDS : SUBCOMMANDS;
            return StringUtil.copyPartialMatches(args[0], base, new ArrayList<String>());
        }
        if (args.length == 2) {
            if ("rank".equalsIgnoreCase(args[0])) {
                return StringUtil.copyPartialMatches(args[1], service.ranks(), new ArrayList<String>());
            }
            if ("skin".equalsIgnoreCase(args[0])) {
                return StringUtil.copyPartialMatches(args[1], SKIN_OPTIONS, new ArrayList<String>());
            }
            if ("name".equalsIgnoreCase(args[0])) {
                return StringUtil.copyPartialMatches(args[1], NAME_OPTIONS, new ArrayList<String>());
            }
            if (("check".equalsIgnoreCase(args[0]) || "realname".equalsIgnoreCase(args[0]) || "reset".equalsIgnoreCase(args[0]))
                    && service.canUseAdminLookup(sender)) {
                return realNameCommand.suggestTargets(args[1], false);
            }
        }
        return Collections.emptyList();
    }
}
