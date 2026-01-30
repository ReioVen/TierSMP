package com.tiersmp.pvp;

import com.tiersmp.TierSMPPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks PvP damage: who damaged whom and how much.
 * Used to validate "victim fought back" (minimum damage threshold) before granting tier to killer.
 */
public class DamageTracker {

    /** Minimum damage the victim must have dealt to the killer (in half-hearts) to count as "fought back". */
    public static final double MIN_VICTIM_DAMAGE_HALF_HEARTS = 1.0;

    private final TierSMPPlugin plugin;
    /** damageDealtTo[damagedUUID][damagerUUID] = total damage (half-hearts). So "damage dealt TO killer BY victim" = get(killerId).get(victimId). */
    private final Map<UUID, Map<UUID, Double>> damageDealtTo = new ConcurrentHashMap<>();

    public DamageTracker(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Record damage from one player to another (PvP only).
     * Call from EntityDamageByEntityEvent when both damager and damaged are Players.
     */
    public void recordPvPDamage(Player damager, Player damaged, double damageHalfHearts) {
        if (damager == null || damaged == null || damager.equals(damaged)) return;
        UUID damagerId = damager.getUniqueId();
        UUID damagedId = damaged.getUniqueId();
        damageDealtTo
                .computeIfAbsent(damagedId, k -> new ConcurrentHashMap<>())
                .merge(damagerId, damageHalfHearts, Double::sum);
    }

    /**
     * Check if the victim (damaged player) has dealt at least MIN_VICTIM_DAMAGE_HALF_HEARTS to the killer.
     * Used when processing PvP death: only then does the killer gain a tier.
     */
    public boolean victimFoughtBack(UUID victimId, UUID killerId) {
        Map<UUID, Double> damageToKiller = damageDealtTo.get(killerId);
        if (damageToKiller == null) return false;
        Double total = damageToKiller.get(victimId);
        double threshold = getMinVictimDamageHalfHearts();
        return total != null && total >= threshold;
    }

    /**
     * Clear damage tracking for a victim after death (so next fight is fresh).
     */
    public void clearVictimDamage(UUID victimId, UUID killerId) {
        Map<UUID, Double> map = damageDealtTo.get(killerId);
        if (map != null) {
            map.remove(victimId);
            if (map.isEmpty()) {
                damageDealtTo.remove(killerId);
            }
        }
    }

    /** Clear all damage for a player (e.g. on quit). */
    public void clearForPlayer(UUID playerId) {
        damageDealtTo.remove(playerId);
        damageDealtTo.values().forEach(m -> m.remove(playerId));
    }

    public double getMinVictimDamageHalfHearts() {
        return plugin.getConfig().getDouble("pvp.min-victim-damage-half-hearts", MIN_VICTIM_DAMAGE_HALF_HEARTS);
    }
}
