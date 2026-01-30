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
 * Applies tier change (killer gain scales with victim tier; victim loses 2 or 3) after validation.
 * Sets custom death message with actual tier loss.
 */
public class PlayerDeathListener implements Listener {

    private final TierSMPPlugin plugin;

    public PlayerDeathListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
            return;
        }

        int victimTierBefore = plugin.getTierManager().getTier(victim.getUniqueId());
        int killerTierBefore = plugin.getTierManager().getTier(killer.getUniqueId());
        boolean tierChanged = plugin.getTierManager().processPvPKill(
                killer.getUniqueId(),
                killer.getName(),
                victim.getUniqueId(),
                victim.getName()
        );

        int victimTierNew = plugin.getTierManager().getTier(victim.getUniqueId());
        int killerTierNew = plugin.getTierManager().getTier(killer.getUniqueId());
        int lost = victimTierBefore - victimTierNew;
        int gained = killerTierNew - killerTierBefore;

        String msg;
        if (lost > 0 && gained > 0) {
            msg = String.format("%s stole tiers from %s (−%d for victim, +%d for killer)", killer.getName(), victim.getName(), lost, gained);
        } else if (lost > 0) {
            msg = String.format("%s stole tiers from %s (−%d Tier%s)", killer.getName(), victim.getName(), lost, lost == 1 ? "" : "s");
        } else if (gained > 0) {
            msg = String.format("%s stole a tier from %s (+%d for killer)", killer.getName(), victim.getName(), gained);
        } else {
            msg = String.format("%s killed %s", killer.getName(), victim.getName());
        }

        try {
            event.deathMessage(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(org.bukkit.ChatColor.GRAY + msg));
        } catch (NoClassDefFoundError | Exception ignored) {
            try {
                event.setDeathMessage(org.bukkit.ChatColor.GRAY + msg);
            } catch (Exception ignored2) { }
        }

        TierBuffsApplier applier = plugin.getTierBuffsApplier();
        if (applier != null) {
            applier.applyBuffs(killer, killerTierNew);
            applier.updateTabListName(killer, killerTierNew);
            applier.applyBuffs(victim, victimTierNew);
            applier.updateTabListName(victim, victimTierNew);
        }
    }
}
