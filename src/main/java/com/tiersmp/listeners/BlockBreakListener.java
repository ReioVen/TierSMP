package com.tiersmp.listeners;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.tier.TierBuffConfig;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

/**
 * Applies tier mining speed buff: break events are processed faster by increasing
 * the block's break speed (we cannot change actual break time easily, so we use
 * setBlockBreakSpeed or similar). Paper/Bukkit: we can't directly speed up breaking
 * in BlockBreakEvent (block is already broken). We need to use PlayerAnimationEvent
 * or modify break speed via NMS or use BlockDamageEvent.
 *
 * In Paper 1.20+, we can use PlayerGameModeChangeEvent and attribute modifiers, or
 * we hook into the break by giving instant break for certain blocks. The standard
 * approach is to listen to BlockBreakEvent and do nothing for speed (client-side
 * break speed is fixed). Alternatively, we can set a custom break speed via
 * Player.setCooldown or by applying haste effect equivalent.
 *
 * Paper API: There's no direct "mining speed multiplier" in events. We can apply
 * a potion effect (HASTE) scaled by tier to simulate faster mining. So we give
 * the player a Haste effect level based on tier when they're mining, or we could
 * use AttributeModifier for BLOCK_BREAK_SPEED if available.
 *
 * Checking: In Paper 1.20+, EntityAttribute.BLOCK_BREAK_SPEED exists. We can add
 * attribute modifiers to the player for BLOCK_BREAK_SPEED based on tier. That way
 * mining speed is always applied. So the listener that applies "mining speed" should
 * be on join and when tier changes - we update the player's BLOCK_BREAK_SPEED
 * attribute. So we don't need BlockBreakListener for speed; we need to apply
 * attribute in PlayerJoinListener and when tier changes. So BlockBreakListener
 * might only be needed if we want to do something on break (e.g. bonus drops from
 * blocks - but spec says "Mining speed", "XP gain", "Mob drops" - not block drops).
 * So mining speed = attribute BLOCK_BREAK_SPEED. I'll add that to PlayerJoinListener
 * and when we apply hearts we can re-apply attributes. So remove BlockBreakListener
 * for speed and use attributes in PlayerJoinListener. Let me keep BlockBreakListener
 * empty or for future use, or use it to apply block break speed in real-time (each
 * break we ensure attribute is set). Actually the cleanest is: on join and when
 * tier changes, set the player's BLOCK_BREAK_SPEED modifier. So I'll put that in
 * PlayerJoinListener and in a method that TierManager or a listener calls when
 * tier changes. So BlockBreakListener can be removed or left as placeholder.
 * I'll use PlayerJoinListener to apply all buffs (hearts + block break speed).
 * And when tier changes (on death) we need to update the victim and killer - we
 * can do that in PlayerDeathListener after processPvPKill, and on PlayerJoin.
 *
 * So BlockBreakListener: no need unless we want to grant bonus XP for block break.
 * Spec says "XP gain" - that could be from blocks (mining) and from mobs. So we
 * need to multiply XP from BlockBreakEvent (event.getExpToDrop()) and from
 * EntityDeathEvent (mob/player XP). So BlockBreakListener: multiply event.setExpToDrop().
 */
public class BlockBreakListener implements Listener {

    private final TierSMPPlugin plugin;

    public BlockBreakListener(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Apply tier XP gain buff to block break: multiply dropped XP by tier XP factor.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        int tier = plugin.getTierManager().getTier(player.getUniqueId());
        TierBuffConfig.TierBuffs buffs = plugin.getBuffConfig().getBuffs(tier);
        double factor = buffs.getXpFactor();
        if (factor > 1.0) {
            int exp = event.getExpToDrop();
            if (exp > 0) {
                event.setExpToDrop((int) Math.ceil(exp * factor));
            }
        }
    }
}
