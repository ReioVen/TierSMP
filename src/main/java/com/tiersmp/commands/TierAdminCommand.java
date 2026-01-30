package com.tiersmp.commands;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Admin-only: /tieradmin latestkills | player <name> | set <player> <tier> | reset <player> | log <player> | reload [confirm]
 */
public class TierAdminCommand implements CommandExecutor, TabCompleter {

    private static final String PERM_ADMIN = "tiersmp.admin";
    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    private final TierSMPPlugin plugin;

    public TierAdminCommand(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Resolve a player by name: online first, then server cache, then offline players, then our storage (DB).
     * This ensures we find players even after server restart or when they are not in Bukkit's cache.
     */
    private OfflinePlayer resolveOfflinePlayer(String name) {
        if (name == null || name.isBlank()) return null;
        String trimmed = name.trim();
        // 1) Online player (exact name)
        Player online = plugin.getServer().getPlayerExact(trimmed);
        if (online != null) return online;
        // 2) Server's cached offline player (e.g. recently played)
        OfflinePlayer cached = plugin.getServer().getOfflinePlayerIfCached(trimmed);
        if (cached != null && (cached.hasPlayedBefore() || cached.isOnline())) return cached;
        // 3) Any offline player with matching name (from world player data)
        OfflinePlayer fromOffline = Arrays.stream(plugin.getServer().getOfflinePlayers())
                .filter(p -> trimmed.equalsIgnoreCase(p.getName()))
                .findFirst()
                .orElse(null);
        if (fromOffline != null) return fromOffline;
        // 4) Our storage: anyone who has ever had a tier (joined with plugin)
        Optional<UUID> uuidOpt = plugin.getStorage().getUUIDByPlayerName(trimmed);
        if (uuidOpt.isPresent()) {
            return plugin.getServer().getOfflinePlayer(uuidOpt.get());
        }
        return null;
    }

    private void logPlayerNotFound(String name) {
        plugin.getLogger().warning("TierAdmin: player not found: \"" + name + "\" (checked online, cached, offline, and tier storage).");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use /tieradmin.");
            return true;
        }
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "latestkills":
                return cmdLatestKills(sender);
            case "player":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /tieradmin player <name>");
                    return true;
                }
                return cmdPlayer(sender, args[1]);
            case "set":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /tieradmin set <player> <tier>");
                    return true;
                }
                return cmdSet(sender, args[1], args[2]);
            case "reset":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /tieradmin reset <player>");
                    return true;
                }
                return cmdReset(sender, args[1]);
            case "log":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /tieradmin log <player>");
                    return true;
                }
                return cmdLog(sender, args[1]);
            case "reload":
                return cmdReload(sender, args.length > 1 && "confirm".equalsIgnoreCase(args[1]));
            default:
                sendUsage(sender);
                return true;
        }
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "TierAdmin: " + ChatColor.YELLOW + "latestkills" + ChatColor.GRAY + " | " + ChatColor.YELLOW + "player <name>" + ChatColor.GRAY + " | " + ChatColor.YELLOW + "set <player> <tier>" + ChatColor.GRAY + " | " + ChatColor.YELLOW + "reset <player>" + ChatColor.GRAY + " | " + ChatColor.YELLOW + "log <player>" + ChatColor.GRAY + " | " + ChatColor.YELLOW + "reload [confirm]");
    }

    private boolean cmdLatestKills(CommandSender sender) {
        List<KillRecord> kills = plugin.getTierManager().getLatestKills(20);
        sender.sendMessage(ChatColor.GOLD + "═══ Last 20 PvP Kills ═══");
        if (kills.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No PvP kills recorded.");
            return true;
        }
        for (KillRecord k : kills) {
            String time = DATE_FMT.format(new Date(k.getTimestampMs()));
            sender.sendMessage(ChatColor.YELLOW + k.getKillerName() + ChatColor.GRAY + " killed " + ChatColor.YELLOW + k.getVictimName()
                    + ChatColor.GRAY + " | Killer: " + k.getKillerTierBefore() + "→" + k.getKillerTierAfter()
                    + " Victim: " + k.getVictimTierBefore() + "→" + k.getVictimTierAfter() + " | " + time);
        }
        return true;
    }

    private boolean cmdPlayer(CommandSender sender, String name) {
        OfflinePlayer off = resolveOfflinePlayer(name);
        if (off == null) {
            logPlayerNotFound(name);
            sender.sendMessage(ChatColor.RED + "Player not found: " + name);
            return true;
        }
        UUID uuid = off.getUniqueId();
        int tier = plugin.getTierManager().getTier(uuid);
        String displayName = off.getName() != null && !off.getName().isBlank() ? off.getName() : plugin.getStorage().getPlayerName(uuid);

        sender.sendMessage(ChatColor.GOLD + "═══ Tier: " + displayName + " ═══");
        sender.sendMessage(ChatColor.YELLOW + "Current Tier: " + ChatColor.WHITE + tier);

        List<KillRecord> kills = plugin.getStorage().getKillsForPlayer(uuid, 10);
        sender.sendMessage(ChatColor.GOLD + "Recent kills (as killer or victim):");
        if (kills.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "  None");
        } else {
            for (KillRecord k : kills) {
                boolean asKiller = k.getKillerId().equals(uuid);
                if (asKiller) {
                    sender.sendMessage(ChatColor.GRAY + "  Killed " + k.getVictimName() + " (" + k.getKillerTierBefore() + "→" + k.getKillerTierAfter() + ")");
                } else {
                    sender.sendMessage(ChatColor.GRAY + "  Killed by " + k.getKillerName() + " (" + k.getVictimTierBefore() + "→" + k.getVictimTierAfter() + ")");
                }
            }
        }
        return true;
    }

    private boolean cmdSet(CommandSender sender, String playerArg, String tierArg) {
        int tier;
        try {
            tier = Integer.parseInt(tierArg);
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid tier (1–10): " + tierArg);
            return true;
        }
        if (tier < 1 || tier > 10) {
            sender.sendMessage(ChatColor.RED + "Tier must be 1–10.");
            return true;
        }
        OfflinePlayer off = resolveOfflinePlayer(playerArg);
        if (off == null) {
            logPlayerNotFound(playerArg);
            sender.sendMessage(ChatColor.RED + "Player not found: " + playerArg);
            return true;
        }
        String name = off.getName() != null && !off.getName().isBlank() ? off.getName() : plugin.getStorage().getPlayerName(off.getUniqueId());
        plugin.getTierManager().setTier(off.getUniqueId(), name, tier);
        sender.sendMessage(ChatColor.GREEN + "Set " + name + " to Tier " + tier + ".");

        // Refresh buffs if online
        if (off.isOnline() && off.getPlayer() != null) {
            plugin.getTierBuffsApplier().applyForPlayer(off.getPlayer());
        }
        return true;
    }

    private boolean cmdReset(CommandSender sender, String name) {
        OfflinePlayer off = resolveOfflinePlayer(name);
        if (off == null) {
            logPlayerNotFound(name);
            sender.sendMessage(ChatColor.RED + "Player not found: " + name);
            return true;
        }
        String displayName = off.getName() != null && !off.getName().isBlank() ? off.getName() : plugin.getStorage().getPlayerName(off.getUniqueId());
        plugin.getTierManager().resetTier(off.getUniqueId(), displayName);
        sender.sendMessage(ChatColor.GREEN + "Reset " + displayName + " to Tier 1.");

        if (off.isOnline() && off.getPlayer() != null) {
            plugin.getTierBuffsApplier().applyForPlayer(off.getPlayer());
        }
        return true;
    }

    private boolean cmdLog(CommandSender sender, String name) {
        OfflinePlayer off = resolveOfflinePlayer(name);
        if (off == null) {
            logPlayerNotFound(name);
            sender.sendMessage(ChatColor.RED + "Player not found: " + name);
            return true;
        }
        UUID uuid = off.getUniqueId();
        String displayName = off.getName() != null && !off.getName().isBlank() ? off.getName() : plugin.getStorage().getPlayerName(uuid);
        List<TierChangeEntry> history = plugin.getTierManager().getTierHistory(uuid, 100);
        sender.sendMessage(ChatColor.GOLD + "═══ Tier history: " + displayName + " ═══");
        if (history.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No tier changes recorded.");
            return true;
        }
        for (TierChangeEntry e : history) {
            String time = DATE_FMT.format(new Date(e.getTimestampMs()));
            sender.sendMessage(ChatColor.GRAY + time + " " + e.getTierBefore() + "→" + e.getTierAfter() + " " + e.getReason() + " " + e.getDetail());
        }
        return true;
    }

    /**
     * /tieradmin reload — warn. /tieradmin reload confirm — reset ALL players to Tier 1 (saved to DB, persists on restart).
     */
    private boolean cmdReload(CommandSender sender, boolean confirm) {
        if (!confirm) {
            sender.sendMessage(ChatColor.YELLOW + "This will reset ALL players to Tier 1. Type " + ChatColor.GOLD + "/tieradmin reload confirm" + ChatColor.YELLOW + " to confirm.");
            return true;
        }
        List<UUID> all = plugin.getStorage().getAllPlayerUUIDs();
        int count = 0;
        for (UUID uuid : all) {
            String displayName = plugin.getStorage().getPlayerName(uuid);
            plugin.getTierManager().resetTier(uuid, displayName);
            count++;
        }
        plugin.getLogger().info("TierAdmin: reload confirm — reset " + count + " player(s) to Tier 1. Changes saved to storage.");
        sender.sendMessage(ChatColor.GREEN + "Reset " + count + " player(s) to Tier 1. Changes are saved and will persist after server restart.");

        // Refresh buffs and tab list for all online players
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (plugin.getTierBuffsApplier() != null) {
                plugin.getTierBuffsApplier().applyForPlayer(p);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERM_ADMIN)) return List.of();
        if (args.length == 1) {
            return List.of("latestkills", "player", "set", "reset", "log", "reload").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2 && "reload".equalsIgnoreCase(args[0])) {
            return List.of("confirm").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("player") || args[0].equalsIgnoreCase("reset") || args[0].equalsIgnoreCase("log") || args[0].equalsIgnoreCase("set"))) {
            String prefix = args[1].toLowerCase();
            Set<String> names = new java.util.HashSet<>();
            plugin.getServer().getOnlinePlayers().stream().map(Player::getName).forEach(names::add);
            for (UUID uuid : plugin.getStorage().getAllPlayerUUIDs()) {
                String n = plugin.getStorage().getPlayerName(uuid);
                if (n != null && !n.isBlank()) names.add(n);
            }
            return names.stream()
                    .filter(n -> n.toLowerCase().startsWith(prefix))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .collect(Collectors.toList());
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            return List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10").stream()
                    .filter(s -> s.startsWith(args[2])).collect(Collectors.toList());
        }
        return List.of();
    }
}
