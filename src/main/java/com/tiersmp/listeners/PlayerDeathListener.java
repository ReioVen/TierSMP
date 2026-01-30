package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffsApplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Handles PvP death: only the final-blow killer gets credit.
 * Applies tier change (killer +1, victim -2) after validation (24h cooldown, victim fought back).
 * Sets custom death message: "PlayerA stole a Tier from PlayerB (−2 Tiers)".
 */
public class PlayerDeathListener implements Listener {

    private final TierSMPPlugin plugin;

    public PlayerDeathListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer == null || !killer.getUniqueId().equals(victim.getUniqueId())) {
            // Not PvP (no killer or killer is self)
            return;
        }

        // Only different players count
        if (killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        int victimTierBefore = plugin.getTierManager().getTier(victim.getUniqueId());
        boolean tierChanged = plugin.getTierManager().processPvPKill(
                killer.getUniqueId(),
                killer.getName(),
                victim.getUniqueId(),
                victim.getName()
        );

        // Custom death message: "PlayerA stole a Tier from PlayerB (−2 Tiers)"
        int victimTierAfter = Math.max(1, victimTierBefore - 2);
        int lost = victimTierBefore - victimTierAfter;
        String msg = String.format("%s stole a Tier from %s (−%d Tier%s)",
                killer.getName(), victim.getName(), lost, lost == 1 ? "" : "s");
        try {
            event.deathMessage(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(org.bukkit.ChatColor.GRAY + msg));
        } catch (NoClassDefFoundError | Exception ignored) {
            try {
                event.setDeathMessage(org.bukkit.ChatColor.GRAY + msg);
            } catch (Exception ignored2) { }
        }

        // Refresh buffs and TAB list for killer and victim (hearts, mining speed, tab name)
        int killerTier = plugin.getTierManager().getTier(killer.getUniqueId());
        int victimTierNew = plugin.getTierManager().getTier(victim.getUniqueId());
        TierBuffsApplier applier = plugin.getTierBuffsApplier();
        if (applier != null) {
            applier.applyBuffs(killer, killerTier);
            applier.updateTabListName(killer, killerTier);
            applier.applyBuffs(victim, victimTierNew);
            applier.updateTabListName(victim, victimTierNew);
        }
    }
}
