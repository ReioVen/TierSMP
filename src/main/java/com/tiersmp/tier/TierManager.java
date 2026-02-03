package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;
import com.tiersmp.storage.TierStorage;

import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/**
 * Core tier logic: gain/loss on PvP kill. No fight-back required.
 * 24h cooldown (persistent in DB): only ONE kill per (killer, victim) pair per 24h gives tier to the killer.
 * So revenge works once (B kills A after A killed B = B gains), then 24h cooldown for further kills between the same pair.
 * Drain: killer gains 1 less, victim loses 1 more (e.g. victim −3, killer +2). Tiers 8–10 lose 4; others lose 3.
 */
public class TierManager {

    /** Result of processing a PvP kill. */
    public enum ProcessPvPResult {
        /** Tier changed normally (first kill of this victim in 24h: killer gained, victim lost). */
        APPLIED,
        /** 24h cooldown: killer already killed this victim in last 24h — no tier gain for killer, victim still loses. */
        COOLDOWN,
        /** Invalid (same player, null, etc.) — no tier change. */
        SKIPPED
    }

    /** Victim tiers 8, 9, 10 lose this many tiers on death (drain: +1 more than before). */
    private static final int VICTIM_LOSS_HIGH = 4;
    /** Victim tiers 1–7 lose this many tiers on death. */
    private static final int VICTIM_LOSS_NORMAL = 3;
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
     * 24h cooldown (persistent): only the first kill of this victim by this killer in the last 24h gives tier.
     * Revenge works once (each side gets one tier-gaining kill per 24h against the other); further kills = cooldown (no killer gain).
     * Drain: killer gain = max(0, scaled - 1), victim loss = 3 (tiers 1–7) or 4 (tiers 8–10). Time is stored in DB so survives restart.
     */
    public ProcessPvPResult processPvPKill(UUID killerId, String killerName, UUID victimId, String victimName) {
        if (killerId == null || victimId == null || killerId.equals(victimId)) {
            return ProcessPvPResult.SKIPPED;
        }

        int killerTierBefore = storage.getTier(killerId);
        int victimTierBefore = storage.getTier(victimId);
        int victimLoss = victimTierBefore >= HIGH_TIER_THRESHOLD ? VICTIM_LOSS_HIGH : VICTIM_LOSS_NORMAL;
        int victimTierAfter = Math.max(MIN_TIER, victimTierBefore - victimLoss);

        // 24h cooldown (persistent in kill_records): if this killer already killed this victim in last 24h, no tier gain
        if (storage.hasKilledWithinCooldown(killerId, victimId)) {
            storage.setTier(victimId, victimName, victimTierAfter);
            storage.recordKill(killerId, killerName, victimId, victimName,
                    killerTierBefore, killerTierBefore, victimTierBefore, victimTierAfter);
            storage.recordTierChange(victimId, victimName, victimTierBefore, victimTierAfter,
                    TierChangeEntry.Reason.PVP_DEATH.name(), "Killed by " + killerName + " (24h cooldown – no tier gain for killer)");
            plugin.logInfo(String.format("PvP cooldown: %s killed %s again within 24h – no tier for killer; victim %d->%d", killerName, victimName, victimTierBefore, victimTierAfter));
            return ProcessPvPResult.COOLDOWN;
        }

        // First kill of this victim by this killer in 24h: drain formula. 5+ tiers above victim = 0 gain (no reward for stomping).
        int killerGain;
        if (killerTierBefore - victimTierBefore >= 5) {
            killerGain = 0; // killer is 5+ tiers above victim — no tier gain
        } else {
            int scaledGain = (victimTierBefore - killerTierBefore + 1) / 2;
            killerGain = Math.max(1, scaledGain - 1); // drain: 1 less than scaled, min 1
            killerGain = Math.min(killerGain, MAX_TIER - killerTierBefore); // cap so we don't exceed 10
        }
        int killerTierAfter = Math.min(MAX_TIER, killerTierBefore + killerGain);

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
        return ProcessPvPResult.APPLIED;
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
