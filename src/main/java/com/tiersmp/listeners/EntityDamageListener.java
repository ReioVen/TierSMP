package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffConfig;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * 1) Records PvP damage for "victim fought back" validation (damager and damaged are players).
 * 2) Applies tier damage bonus: when a player damages any entity (PvP or PvE), multiply damage by tier damage factor.
 */
public class EntityDamageListener implements Listener {

    private final TierSMPPlugin plugin;

    public EntityDamageListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity)) return;

        // Resolve damager to player (direct hit or projectile shooter)
        Player damager = null;
        if (event.getDamager() instanceof Player) {
            damager = (Player) event.getDamager();
        } else if (event.getDamager() instanceof org.bukkit.projectiles.ProjectileSource) {
            if (event.getDamager() instanceof org.bukkit.entity.Projectile) {
                org.bukkit.entity.Projectile proj = (org.bukkit.entity.Projectile) event.getDamager();
                if (proj.getShooter() instanceof Player) {
                    damager = (Player) proj.getShooter();
                }
            }
        }

        if (damager != null) {
            // Apply damage bonus (PvP & PvE)
            int tier = plugin.getTierManager().getTier(damager.getUniqueId());
            TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);
            double factor = buffs.getDamageFactor();
            if (factor > 1.0) {
                double newDamage = event.getDamage() * factor;
                event.setDamage(newDamage);
            }

            // Record PvP damage for "victim fought back" check
            if (event.getEntity() instanceof Player) {
                Player damaged = (Player) event.getEntity();
                double halfHearts = event.getFinalDamage() / 2.0; // 1 heart = 2 half-hearts in Bukkit
                plugin.getDamageTracker().recordPvPDamage(damager, damaged, halfHearts);
            }
        }
    }
}
