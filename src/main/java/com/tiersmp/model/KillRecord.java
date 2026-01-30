package com.tiersmp.model;

import java.util.UUID;

/**
 * Record of a single PvP kill: who killed whom, tier changes, and when.
 * Used for persistence and admin logs (e.g. last 20 kills).
 */
public class KillRecord {

    private final UUID killerId;
    private final String killerName;
    private final UUID victimId;
    private final String victimName;
    private final int killerTierBefore;
    private final int killerTierAfter;
    private final int victimTierBefore;
    private final int victimTierAfter;
    private final long timestampMs;

    public KillRecord(UUID killerId, String killerName, UUID victimId, String victimName,
                      int killerTierBefore, int killerTierAfter,
                      int victimTierBefore, int victimTierAfter,
                      long timestampMs) {
        this.killerId = killerId;
        this.killerName = killerName;
        this.victimId = victimId;
        this.victimName = victimName;
        this.killerTierBefore = killerTierBefore;
        this.killerTierAfter = killerTierAfter;
        this.victimTierBefore = victimTierBefore;
        this.victimTierAfter = victimTierAfter;
        this.timestampMs = timestampMs;
    }

    public UUID getKillerId() { return killerId; }
    public String getKillerName() { return killerName; }
    public UUID getVictimId() { return victimId; }
    public String getVictimName() { return victimName; }
    public int getKillerTierBefore() { return killerTierBefore; }
    public int getKillerTierAfter() { return killerTierAfter; }
    public int getVictimTierBefore() { return victimTierBefore; }
    public int getVictimTierAfter() { return victimTierAfter; }
    public long getTimestampMs() { return timestampMs; }
}
