package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffConfig;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies tier buffs on mob kill: bonus XP and bonus mob drops (multiplier).
 * Only applies when a player kills the entity (killer is Player).
 */
public class EntityDeathListener implements Listener {

    private final TierSMPPlugin plugin;

    public EntityDeathListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) return;

        int tier = plugin.getTierManager().getTier(killer.getUniqueId());
        TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);

        // XP gain buff
        double xpFactor = buffs.getXpFactor();
        if (xpFactor > 1.0 && event.getDroppedExp() > 0) {
            event.setDroppedExp((int) Math.ceil(event.getDroppedExp() * xpFactor));
        }

        // Mob drops buff: multiply drop count (we can't easily "roll extra drops", so we add duplicate drops)
        double dropsFactor = buffs.getDropsFactor();
        if (dropsFactor > 1.0 && !event.getDrops().isEmpty()) {
            List<ItemStack> extra = new ArrayList<>();
            for (ItemStack stack : event.getDrops()) {
                if (stack == null || stack.getType().isAir()) continue;
                double mult = dropsFactor - 1.0; // e.g. 1.25 -> 0.25 extra
                int extraCount = (int) Math.floor(stack.getAmount() * mult);
                if (extraCount > 0) {
                    ItemStack copy = stack.clone();
                    copy.setAmount(Math.min(extraCount, copy.getMaxStackSize()));
                    extra.add(copy);
                }
            }
            event.getDrops().addAll(extra);
        }
    }
}
