package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffConfig;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Applies tier potion duration buff: when a player receives a potion effect,
 * multiply duration by tier's potion duration factor (e.g. +20% -> 1.2x).
 */
public class PotionEffectListener implements Listener {

    private final TierSMPPlugin plugin;

    public PotionEffectListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        if (event.getAction() != EntityPotionEffectEvent.Action.ADDED && event.getAction() != EntityPotionEffectEvent.Action.CHANGED) {
            return;
        }
        // Skip effects we added (avoid re-applying our multiplier)
        if (event.getCause() == EntityPotionEffectEvent.Cause.PLUGIN) return;

        Player player = (Player) event.getEntity();
        int tier = plugin.getTierManager().getTier(player.getUniqueId());
        TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);
        double factor = buffs.getPotionDurationFactor();
        if (factor <= 1.0) return;

        PotionEffect newEffect = event.getNewEffect();
        if (newEffect == null) return;

        int newDuration = (int) Math.ceil(newEffect.getDuration() * factor);
        int maxDuration = newEffect.getType().equals(PotionEffectType.NIGHT_VISION) ? Integer.MAX_VALUE : (int) (20 * 60 * 20); // cap ~20 min
        newDuration = Math.min(newDuration, maxDuration);
        if (newDuration != newEffect.getDuration()) {
            event.setCancelled(true);
            player.addPotionEffect(new PotionEffect(newEffect.getType(), newDuration, newEffect.getAmplifier(), newEffect.isAmbient(), newEffect.hasParticles(), newEffect.hasIcon()), true);
        }
    }
}
