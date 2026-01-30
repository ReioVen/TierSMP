package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.UUID;

// Paper Adventure API for tab list (Paper 1.20+)
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Applies tier buffs to a player: permanent hearts, block break speed, and TAB list name.
 * Used on join and after PvP tier changes.
 */
public class TierBuffsApplier {

    private static final UUID TIER_HEARTS_MODIFIER = UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890");
    private static final UUID TIER_MINING_MODIFIER = UUID.fromString("b2c3d4e5-f6a7-8901-bcde-f12345678901");

    private final TierSMPPlugin plugin;

    public TierBuffsApplier(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /** Apply permanent hearts and block break speed for the given tier. */
    public void applyBuffs(Player player, int tier) {
        TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);

        AttributeInstance maxHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.removeModifier(TIER_HEARTS_MODIFIER);
            int extraHearts = buffs.getExtraHearts();
            if (extraHearts > 0) {
                double amount = extraHearts * 2.0;
                maxHealth.addModifier(new AttributeModifier(TIER_HEARTS_MODIFIER, "tiersmp.hearts", amount, AttributeModifier.Operation.ADD_NUMBER));
            }
        }

        // BLOCK_BREAK_SPEED exists in Paper 1.20+; use reflection for compatibility
        try {
            Attribute blockBreakSpeed = Attribute.valueOf("BLOCK_BREAK_SPEED");
            AttributeInstance breakSpeed = player.getAttribute(blockBreakSpeed);
            if (breakSpeed != null) {
                breakSpeed.removeModifier(TIER_MINING_MODIFIER);
                double factor = buffs.getMiningSpeedFactor();
                if (factor > 1.0) {
                    double add = factor - 1.0;
                    breakSpeed.addModifier(new AttributeModifier(TIER_MINING_MODIFIER, "tiersmp.mining", add, AttributeModifier.Operation.ADD_NUMBER));
                }
            }
        } catch (IllegalArgumentException | NoSuchFieldError ignored) {
            // BLOCK_BREAK_SPEED may not exist on older Bukkit/Spigot
        }
    }

    /** Set TAB list name to "[Tier X] PlayerName" with tier color (green→blue→yellow→orange→red). */
    public void updateTabListName(Player player, int tier) {
        String color = TierColors.getTierColorCodeLegacy(tier);
        String legacy = color + "[Tier " + tier + "] §r" + player.getName();
        try {
            // Paper 1.20+ uses Adventure; playerListName(Component) is what the client displays
            Component component = LegacyComponentSerializer.legacySection().deserialize(legacy);
            player.playerListName(component);
        } catch (NoSuchMethodError | NoClassDefFoundError ignored) {
            // Fallback for non-Paper or older API (§ is accepted by Bukkit)
            player.setPlayerListName(legacy);
        }
    }

    /** Apply buffs and tab list for current tier. */
    public void applyForPlayer(Player player) {
        int tier = plugin.getTierManager().getTier(player.getUniqueId());
        applyBuffs(player, tier);
        updateTabListName(player, tier);
    }
}
