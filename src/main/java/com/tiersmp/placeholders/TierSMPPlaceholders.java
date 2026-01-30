package com.tiersmp.placeholders;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierColors;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI expansion so tab/chat plugins can show tier in their layout.
 * Placeholders: %tiersmp_tier%, %tiersmp_tier_color%, %tiersmp_tier_colored%, %tiersmp_tier_PlayerName%
 */
public class TierSMPPlaceholders extends PlaceholderExpansion {

    private final TierSMPPlugin plugin;

    public TierSMPPlaceholders(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "tiersmp";
    }

    @Override
    public @NotNull String getAuthor() {
        return plugin.getDescription().getAuthors().isEmpty() ? "TierSMP" : plugin.getDescription().getAuthors().get(0);
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        int tier = player != null && player.getUniqueId() != null
                ? plugin.getTierManager().getTier(player.getUniqueId())
                : 1;

        if (params.equalsIgnoreCase("tier")) {
            return String.valueOf(tier);
        }
        // %tiersmp_tier_color% - color code for tier (green→blue→yellow→orange→red), e.g. "&a"
        if (params.equalsIgnoreCase("tier_color")) {
            return TierColors.getTierColorCode(tier);
        }
        // %tiersmp_tier_colored% - color code + number, e.g. "&a5" for tier 5 in yellow
        if (params.equalsIgnoreCase("tier_colored")) {
            return TierColors.getTierColoredNumber(tier);
        }
        // %tiersmp_tier_PlayerName% - tier of another player by name
        // %tiersmp_tier_PlayerName% - tier of another player by name
        if (params.toLowerCase().startsWith("tier_")) {
            String name = params.substring(5).trim();
            if (name.isEmpty()) return "1";
            java.util.Optional<java.util.UUID> uuid = plugin.getStorage().getUUIDByPlayerName(name);
            if (uuid.isPresent()) {
                return String.valueOf(plugin.getTierManager().getTier(uuid.get()));
            }
            org.bukkit.entity.Player online = plugin.getServer().getPlayerExact(name);
            if (online != null) {
                return String.valueOf(plugin.getTierManager().getTier(online.getUniqueId()));
            }
            return "1";
        }
        return null;
    }
}
