package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * On join: ensure player has tier (storage defaults to 1), apply permanent hearts and
 * mining speed from tier via TierBuffsApplier. Also set TAB list name to "[Tier X] PlayerName".
 * On quit: clear damage tracker for player.
 */
public class PlayerJoinListener implements Listener {

    private final TierSMPPlugin plugin;

    public PlayerJoinListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        java.util.UUID uuid = player.getUniqueId();
        // Ensure player has tier (first join gets 1 from storage)
        int tier = plugin.getTierManager().getTier(uuid);
        plugin.getStorage().setTier(uuid, player.getName(), tier); // update name

        if (plugin.getTierBuffsApplier() != null) {
            plugin.getTierBuffsApplier().applyForPlayer(player);
            // Re-apply tab list name at several delays so we overwrite server/other plugins (1, 5, 20, 60, 100 ticks)
            long[] delays = {1L, 5L, 20L, 60L, 100L};
            for (long delay : delays) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && plugin.getTierBuffsApplier() != null) {
                        int t = plugin.getTierManager().getTier(uuid);
                        plugin.getTierBuffsApplier().updateTabListName(player, t);
                    }
                }, delay);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getDamageTracker().clearForPlayer(event.getPlayer().getUniqueId());
    }
}
