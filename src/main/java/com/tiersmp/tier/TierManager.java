package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;
import com.tiersmp.storage.TierStorage;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * Core tier logic: gain/loss on PvP kill, validation (final blow, 24h cooldown, victim fought back),
 * and recording kill + tier history.
 * Killer gain scales with victim tier (higher victim = more gain). Tiers 8–10 lose 3 on death; others lose 2.
 */
public class TierManager {

    /** Victim tiers 8, 9, 10 lose this many tiers on death. */
    private static final int VICTIM_LOSS_HIGH = 3;
    /** Victim tiers 1–7 lose this many tiers on death. */
    private static final int VICTIM_LOSS_NORMAL = 2;
    /** Victim at or above this tier loses VICTIM_LOSS_HIGH. */
    private static final int HIGH_TIER_THRESHOLD = 8;

    private static final int MIN_TIER = TierBuffConfig.getMinTier();
    private static final int MAX_TIER = TierBuffConfig.getMaxTier();

    private final TierSMPPlugin plugin;
    private final TierStorage storage;
    private final TierBuffConfig buffConfig;

    public TierManager(TierSMPPlugin plugin, TierStorage storage, TierBuffConfig buffConfig) {
        this.plugin = plugin;
        this.storage = storage;
        this.buffConfig = buffConfig;
    }

    /**
     * Get current tier for a player (from storage; defaults to 1 if never set).
     */
    public int getTier(UUID playerId) {
        return storage.getTier(playerId);
    }

    /**
     * Get current tier for a player by name (lookup UUID from server if online, else from storage).
     */
    public int getTierByName(String name) {
        Player p = plugin.getServer().getPlayerExact(name);
        if (p != null) return getTier(p.getUniqueId());
        // Offline: we'd need a name->UUID cache or Bukkit.getOfflinePlayer(name)
        org.bukkit.OfflinePlayer off = plugin.getServer().getOfflinePlayerIfCached(name);
        if (off != null) return getTier(off.getUniqueId());
        return MIN_TIER;
    }

    /**
     * Process a PvP kill: only the final-blow killer is passed.
     * Validates: different players, killer did not kill this victim in last 24h, victim fought back.
     * Killer gain scales with victim tier: gain = floor((victim - killer + 1) / 2), cap 10.
     * Victim loss: tiers 8–10 lose 3, tiers 1–7 lose 2 (floor 1). Records kill and tier history.
     *
     * @param killerId final-blow killer
     * @param killerName killer display name
     * @param victimId victim
     * @param victimName victim display name
     * @return true if tier was actually changed for killer (and victim); false if invalid/cooldown/no fight back
     */
    public boolean processPvPKill(UUID killerId, String killerName, UUID victimId, String victimName) {
        if (killerId == null || victimId == null || killerId.equals(victimId)) {
            return false;
        }

        int killerTierBefore = storage.getTier(killerId);
        int victimTierBefore = storage.getTier(victimId);

        // Cooldown: killer cannot gain tier if they killed this victim within 24h
        if (storage.hasKilledWithinCooldown(killerId, victimId)) {
            applyVictimLossOnly(killerId, killerName, killerTierBefore, victimId, victimName, victimTierBefore);
            return false;
        }

        // Victim must have fought back (minimum damage to killer)
        if (!plugin.getDamageTracker().victimFoughtBack(victimId, killerId)) {
            applyVictimLossOnly(killerId, killerName, killerTierBefore, victimId, victimName, victimTierBefore);
            return false;
        }

        // Killer gain scales with tier difference: higher victim = more gain (e.g. tier 1 kills 4 → +2, tier 3 kills 9 → +3)
        int killerGain = Math.max(0, (victimTierBefore - killerTierBefore + 1) / 2);
        int killerTierAfter = Math.min(MAX_TIER, killerTierBefore + killerGain);
        // Victim loss: tiers 8–10 lose 3, others lose 2
        int victimLoss = victimTierBefore >= HIGH_TIER_THRESHOLD ? VICTIM_LOSS_HIGH : VICTIM_LOSS_NORMAL;
        int victimTierAfter = Math.max(MIN_TIER, victimTierBefore - victimLoss);

        storage.setTier(killerId, killerName, killerTierAfter);
        storage.setTier(victimId, victimName, victimTierAfter);

        storage.recordKill(killerId, killerName, victimId, victimName,
                killerTierBefore, killerTierAfter, victimTierBefore, victimTierAfter);

        storage.recordTierChange(killerId, killerName, killerTierBefore, killerTierAfter,
                TierChangeEntry.Reason.PVP_KILL.name(), "Killed " + victimName);
        storage.recordTierChange(victimId, victimName, victimTierBefore, victimTierAfter,
                TierChangeEntry.Reason.PVP_DEATH.name(), "Killed by " + killerName);

        plugin.getDamageTracker().clearVictimDamage(victimId, killerId);
        plugin.logInfo(String.format("PvP: %s (%d->%d) killed %s (%d->%d)", killerName, killerTierBefore, killerTierAfter, victimName, victimTierBefore, victimTierAfter));
        return true;
    }

    /** Apply only victim loss (no killer gain) when cooldown or no fight back. Tiers 8–10 lose 3, others lose 2. */
    private void applyVictimLossOnly(UUID killerId, String killerName, int killerTierBefore,
                                      UUID victimId, String victimName, int victimTierBefore) {
        int victimLoss = victimTierBefore >= HIGH_TIER_THRESHOLD ? VICTIM_LOSS_HIGH : VICTIM_LOSS_NORMAL;
        int victimTierAfter = Math.max(MIN_TIER, victimTierBefore - victimLoss);
        storage.setTier(victimId, victimName, victimTierAfter);
        storage.recordKill(killerId, killerName, victimId, victimName,
                killerTierBefore, killerTierBefore, victimTierBefore, victimTierAfter);
        storage.recordTierChange(victimId, victimName, victimTierBefore, victimTierAfter,
                TierChangeEntry.Reason.PVP_DEATH.name(), "Killed by " + killerName + " (no tier gain for killer)");
    }

    /**
     * Admin: set a player's tier (1-10). Records tier history.
     */
    public void setTier(UUID playerId, String playerName, int tier) {
        int before = storage.getTier(playerId);
        int clamped = Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
        storage.setTier(playerId, playerName, clamped);
        storage.recordTierChange(playerId, playerName, before, clamped,
                TierChangeEntry.Reason.ADMIN_SET.name(), "Admin set to " + clamped);
    }

    /**
     * Admin: reset player tier to 1. Records tier history.
     */
    public void resetTier(UUID playerId, String playerName) {
        int before = storage.getTier(playerId);
        storage.setTier(playerId, playerName, MIN_TIER);
        storage.recordTierChange(playerId, playerName, before, MIN_TIER,
                TierChangeEntry.Reason.ADMIN_RESET.name(), "Admin reset");
    }

    public List<KillRecord> getLatestKills(int limit) {
        return storage.getLatestKills(limit);
    }

    public List<TierChangeEntry> getTierHistory(UUID playerId, int limit) {
        return storage.getTierHistory(playerId, limit);
    }

    public List<KillRecord> getKillsForPlayer(UUID playerId, int limit) {
        return storage.getKillsForPlayer(playerId, limit);
    }

    public List<TierStorage.PlayerTierRow> getTopTiers(int limit) {
        return storage.getTopTiers(limit);
    }

    public TierBuffConfig getBuffConfig() {
        return buffConfig;
    }
}
