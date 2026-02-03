package com.tiersmp.model;

import java.util.UUID;

/**
 * A single tier change event for a player (gain/loss from PvP or admin set).
 * Used for full tier history (e.g. /tieradmin log).
 */
public class TierChangeEntry {

    public enum Reason {
        PVP_KILL,      // +tier from final blow
        PVP_DEATH,     // -2 or -3 as victim
        FARMING_PENALTY, // killer lost 1 for repeatedly killing same victim
        ADMIN_SET,
        ADMIN_RESET
    }

    private final UUID playerId;
    private final String playerName;
    private final int tierBefore;
    private final int tierAfter;
    private final Reason reason;
    private final String detail;  // e.g. "Killed PlayerB" or "Killed by PlayerA"
    private final long timestampMs;

    public TierChangeEntry(UUID playerId, String playerName, int tierBefore, int tierAfter,
                           Reason reason, String detail, long timestampMs) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.tierBefore = tierBefore;
        this.tierAfter = tierAfter;
        this.reason = reason;
        this.detail = detail != null ? detail : "";
        this.timestampMs = timestampMs;
    }

    public UUID getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public int getTierBefore() { return tierBefore; }
    public int getTierAfter() { return tierAfter; }
    public Reason getReason() { return reason; }
    public String getDetail() { return detail; }
    public long getTimestampMs() { return timestampMs; }
}
