package com.tiersmp.commands;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffConfig;
import com.tiersmp.storage.TierStorage;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * /tier → your tier & buffs
 * /tier top → top tier players
 * /tier info → explains tier system, stealing, buffs
 * /tier help → full guide
 */
public class TierCommand implements CommandExecutor, TabCompleter {

    private final TierSMPPlugin plugin;

    public TierCommand(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return cmdTierSelf(sender);
        }
        switch (args[0].toLowerCase()) {
            case "top":
                return cmdTop(sender);
            case "info":
                return cmdInfo(sender);
            case "help":
                return cmdHelp(sender);
            default:
                sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use: /tier [top|info|help]");
                return true;
        }
    }

    private boolean cmdTierSelf(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use /tier (no args).");
            return true;
        }
        Player player = (Player) sender;
        int tier = plugin.getTierManager().getTier(player.getUniqueId());
        TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);

        sender.sendMessage(ChatColor.GOLD + "═══ Your Tier ═══");
        sender.sendMessage(ChatColor.YELLOW + "Tier: " + ChatColor.WHITE + tier + ChatColor.GRAY + " (1–10)");
        sender.sendMessage("");
        sender.sendMessage(ChatColor.GOLD + "Buffs:");
        sender.sendMessage(ChatColor.GRAY + "  • Mining speed: " + (buffs.getMiningMultiplier() > 0 ? "+" + buffs.getMiningMultiplier() + "%" : "—"));
        sender.sendMessage(ChatColor.GRAY + "  • XP gain: " + (buffs.getXpMultiplier() > 0 ? "+" + buffs.getXpMultiplier() + "%" : "—"));
        sender.sendMessage(ChatColor.GRAY + "  • Mob drops: " + (buffs.getDropsMultiplier() > 0 ? "+" + buffs.getDropsMultiplier() + "%" : "—"));
        sender.sendMessage(ChatColor.GRAY + "  • Potion duration: " + (buffs.getPotionDurationMultiplier() > 0 ? "+" + buffs.getPotionDurationMultiplier() + "%" : "—"));
        sender.sendMessage(ChatColor.GRAY + "  • Damage (PvP & PvE): " + (buffs.getMiningMultiplier() > 0 ? "+" + buffs.getMiningMultiplier() + "%" : "—"));
        sender.sendMessage(ChatColor.GRAY + "  • Extra hearts: " + (buffs.getExtraHearts() > 0 ? "+" + buffs.getExtraHearts() : "—"));
        return true;
    }

    private boolean cmdTop(CommandSender sender) {
        List<TierStorage.PlayerTierRow> top = plugin.getTierManager().getTopTiers(10);
        sender.sendMessage(ChatColor.GOLD + "═══ Top Tiers ═══");
        if (top.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No players above Tier 1 yet.");
            return true;
        }
        for (int i = 0; i < top.size(); i++) {
            TierStorage.PlayerTierRow row = top.get(i);
            sender.sendMessage(ChatColor.YELLOW + String.valueOf(i + 1) + ". " + ChatColor.WHITE + row.name + ChatColor.GRAY + " — Tier " + row.tier);
        }
        return true;
    }

    private boolean cmdInfo(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "═══ Tier System ═══");
        sender.sendMessage(ChatColor.YELLOW + "Tiers 1–10. Kill players to steal Tier; die in PvP to lose Tier.");
        sender.sendMessage("");
        sender.sendMessage(ChatColor.GOLD + "Tier stealing:");
        sender.sendMessage(ChatColor.GRAY + "  • Killer: +1 Tier (max 10)");
        sender.sendMessage(ChatColor.GRAY + "  • Victim: −2 Tiers (min 1)");
        sender.sendMessage(ChatColor.GRAY + "  • Only the final blow counts.");
        sender.sendMessage(ChatColor.GRAY + "  • You don't gain Tier if you killed the same player in the last 24 hours.");
        sender.sendMessage(ChatColor.GRAY + "  • You don't gain Tier if the victim didn't fight back (deal damage to you).");
        sender.sendMessage("");
        sender.sendMessage(ChatColor.GOLD + "Buffs:");
        sender.sendMessage(ChatColor.GRAY + "  • Higher Tier = more mining speed, XP, mob drops, potion duration, damage, and extra hearts.");
        sender.sendMessage(ChatColor.GRAY + "  • Use " + ChatColor.WHITE + "/tier" + ChatColor.GRAY + " to see your current buffs.");
        return true;
    }

    private boolean cmdHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "═══ TierSMP — Full Guide ═══");
        sender.sendMessage(ChatColor.YELLOW + "/tier" + ChatColor.GRAY + " — Your Tier and buffs");
        sender.sendMessage(ChatColor.YELLOW + "/tier top" + ChatColor.GRAY + " — Top Tier players");
        sender.sendMessage(ChatColor.YELLOW + "/tier info" + ChatColor.GRAY + " — How Tiers and stealing work");
        sender.sendMessage(ChatColor.YELLOW + "/tier help" + ChatColor.GRAY + " — This guide");
        sender.sendMessage("");
        sender.sendMessage(ChatColor.GOLD + "Rules:");
        sender.sendMessage(ChatColor.GRAY + "  • PvP kill: you +1 Tier, victim −2 Tiers.");
        sender.sendMessage(ChatColor.GRAY + "  • Same victim within 24h = no Tier gain for you (victim still loses).");
        sender.sendMessage(ChatColor.GRAY + "  • Victim must have damaged you (fought back) for you to gain Tier.");
        sender.sendMessage(ChatColor.GRAY + "  • TAB shows [Tier X] Name. Death message: \"PlayerA stole a Tier from PlayerB (−2 Tiers)\".");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        String sub = args[0].toLowerCase();
        List<String> options = List.of("top", "info", "help");
        return options.stream().filter(s -> s.startsWith(sub)).collect(Collectors.toList());
    }
}
