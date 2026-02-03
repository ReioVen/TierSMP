package com.tiersmp.storage;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

/**
 * SQLite persistence for tier data, kill records, and tier change history.
 * Survives reloads and server restarts.
 */
public class TierStorage {

    private static final int DEFAULT_TIER = 1;
    private static final long COOLDOWN_MS = 24 * 60 * 60 * 1000L; // 24 hours

    private final TierSMPPlugin plugin;
    private Connection connection;
    private File dbFile;

    public TierStorage(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Initialize SQLite database and create tables if they don't exist.
     */
    public boolean initialize() {
        dbFile = new File(plugin.getDataFolder(), "tiers.db");
        try {
            plugin.getDataFolder().mkdirs();
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
            createTables();
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Could not connect to SQLite", e);
            return false;
        }
    }

    private void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute(
                "CREATE TABLE IF NOT EXISTS player_tiers (" +
                "  uuid TEXT PRIMARY KEY," +
                "  name TEXT NOT NULL," +
                "  tier INTEGER NOT NULL DEFAULT 1," +
                "  updated_at INTEGER NOT NULL" +
                ")"
            );
            st.execute(
                "CREATE TABLE IF NOT EXISTS kill_records (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  killer_uuid TEXT NOT NULL," +
                "  killer_name TEXT NOT NULL," +
                "  victim_uuid TEXT NOT NULL," +
                "  victim_name TEXT NOT NULL," +
                "  killer_tier_before INTEGER NOT NULL," +
                "  killer_tier_after INTEGER NOT NULL," +
                "  victim_tier_before INTEGER NOT NULL," +
                "  victim_tier_after INTEGER NOT NULL," +
                "  timestamp_ms INTEGER NOT NULL" +
                ")"
            );
            st.execute(
                "CREATE TABLE IF NOT EXISTS tier_history (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  player_uuid TEXT NOT NULL," +
                "  player_name TEXT NOT NULL," +
                "  tier_before INTEGER NOT NULL," +
                "  tier_after INTEGER NOT NULL," +
                "  reason TEXT NOT NULL," +
                "  detail TEXT," +
                "  timestamp_ms INTEGER NOT NULL" +
                ")"
            );
            st.execute("CREATE INDEX IF NOT EXISTS idx_kill_timestamp ON kill_records(timestamp_ms DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_kill_killer ON kill_records(killer_uuid, timestamp_ms DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_kill_victim ON kill_records(victim_uuid, timestamp_ms DESC)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_history_player ON tier_history(player_uuid, timestamp_ms DESC)");
        }
    }

    /** Get current tier for a player. Returns DEFAULT_TIER if not found. */
    public int getTier(UUID uuid) {
        String sql = "SELECT tier FROM player_tiers WHERE uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Math.max(1, Math.min(10, rs.getInt("tier")));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getTier failed: " + e.getMessage());
        }
        return DEFAULT_TIER;
    }

    /** Get display name for player (from last known name in DB). */
    public String getPlayerName(UUID uuid) {
        String sql = "SELECT name FROM player_tiers WHERE uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("name");
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getPlayerName failed: " + e.getMessage());
        }
        return uuid.toString();
    }

    /**
     * Find a player's UUID by name (case-insensitive) from our stored player_tiers.
     * Use when Bukkit/Paper does not have the player cached (e.g. after restart, or name-only lookup).
     */
    public Optional<UUID> getUUIDByPlayerName(String name) {
        if (name == null || name.isBlank()) return Optional.empty();
        String normalized = name.trim().toLowerCase();
        String sql = "SELECT uuid FROM player_tiers WHERE LOWER(name) = ? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, normalized);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(UUID.fromString(rs.getString("uuid")));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getUUIDByPlayerName failed: " + e.getMessage());
        }
        return Optional.empty();
    }

    /**
     * Get all player UUIDs stored in player_tiers (for /tieradmin reload confirm).
     */
    public List<UUID> getAllPlayerUUIDs() {
        List<UUID> list = new ArrayList<>();
        String sql = "SELECT uuid FROM player_tiers";
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(UUID.fromString(rs.getString("uuid")));
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getAllPlayerUUIDs failed: " + e.getMessage());
        }
        return list;
    }

    /** Set tier for a player (used by TierManager after validation and for admin set). */
    public void setTier(UUID uuid, String name, int tier) {
        int clamped = Math.max(1, Math.min(10, tier));
        long now = System.currentTimeMillis();
        String sql = "INSERT INTO player_tiers (uuid, name, tier, updated_at) VALUES (?, ?, ?, ?) " +
                     "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, tier = excluded.tier, updated_at = excluded.updated_at";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setString(2, name != null ? name : uuid.toString());
            ps.setInt(3, clamped);
            ps.setLong(4, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("setTier failed: " + e.getMessage());
        }
    }

    /** Record a PvP kill (for admin latestkills and history). */
    public void recordKill(UUID killerId, String killerName, UUID victimId, String victimName,
                           int killerTierBefore, int killerTierAfter,
                           int victimTierBefore, int victimTierAfter) {
        String sql = "INSERT INTO kill_records (killer_uuid, killer_name, victim_uuid, victim_name, " +
                     "killer_tier_before, killer_tier_after, victim_tier_before, victim_tier_after, timestamp_ms) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, killerId.toString());
            ps.setString(2, killerName);
            ps.setString(3, victimId.toString());
            ps.setString(4, victimName);
            ps.setInt(5, killerTierBefore);
            ps.setInt(6, killerTierAfter);
            ps.setInt(7, victimTierBefore);
            ps.setInt(8, victimTierAfter);
            ps.setLong(9, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("recordKill failed: " + e.getMessage());
        }
    }

    /** Record a tier change (for /tieradmin log). */
    public void recordTierChange(UUID playerId, String playerName, int tierBefore, int tierAfter,
                                 String reason, String detail) {
        String sql = "INSERT INTO tier_history (player_uuid, player_name, tier_before, tier_after, reason, detail, timestamp_ms) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, playerId.toString());
            ps.setString(2, playerName != null ? playerName : playerId.toString());
            ps.setInt(3, tierBefore);
            ps.setInt(4, tierAfter);
            ps.setString(5, reason != null ? reason : "unknown");
            ps.setString(6, detail);
            ps.setLong(7, System.currentTimeMillis());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("recordTierChange failed: " + e.getMessage());
        }
    }

    /**
     * Check if killer has killed this victim within the last 24 hours.
     * Only the most recent kill of (killer, victim) is considered.
     */
    public boolean hasKilledWithinCooldown(UUID killerId, UUID victimId) {
        String sql = "SELECT timestamp_ms FROM kill_records WHERE killer_uuid = ? AND victim_uuid = ? " +
                     "ORDER BY timestamp_ms DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, killerId.toString());
            ps.setString(2, victimId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long then = rs.getLong("timestamp_ms");
                    return (System.currentTimeMillis() - then) < COOLDOWN_MS;
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("hasKilledWithinCooldown failed: " + e.getMessage());
        }
        return false;
    }

    /**
     * True if this killer has killed this victim at least once within the given window (ms).
     * Used for anti-farming: repeat kills within the window make the killer lose 1 tier instead of gaining.
     */
    public boolean hasKilledWithinFarmingWindow(UUID killerId, UUID victimId, long windowMs) {
        if (windowMs <= 0) return false;
        String sql = "SELECT timestamp_ms FROM kill_records WHERE killer_uuid = ? AND victim_uuid = ? " +
                     "ORDER BY timestamp_ms DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, killerId.toString());
            ps.setString(2, victimId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long then = rs.getLong("timestamp_ms");
                    return (System.currentTimeMillis() - then) < windowMs;
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("hasKilledWithinFarmingWindow failed: " + e.getMessage());
        }
        return false;
    }

    /** Get last N kill records (for /tieradmin latestkills). */
    public List<KillRecord> getLatestKills(int limit) {
        List<KillRecord> list = new ArrayList<>();
        String sql = "SELECT killer_uuid, killer_name, victim_uuid, victim_name, " +
                     "killer_tier_before, killer_tier_after, victim_tier_before, victim_tier_after, timestamp_ms " +
                     "FROM kill_records ORDER BY timestamp_ms DESC LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new KillRecord(
                            UUID.fromString(rs.getString("killer_uuid")),
                            rs.getString("killer_name"),
                            UUID.fromString(rs.getString("victim_uuid")),
                            rs.getString("victim_name"),
                            rs.getInt("killer_tier_before"),
                            rs.getInt("killer_tier_after"),
                            rs.getInt("victim_tier_before"),
                            rs.getInt("victim_tier_after"),
                            rs.getLong("timestamp_ms")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getLatestKills failed: " + e.getMessage());
        }
        return list;
    }

    /** Get full tier change history for a player (for /tieradmin log &lt;player&gt;). */
    public List<TierChangeEntry> getTierHistory(UUID playerId, int limit) {
        List<TierChangeEntry> list = new ArrayList<>();
        String sql = "SELECT player_uuid, player_name, tier_before, tier_after, reason, detail, timestamp_ms " +
                     "FROM tier_history WHERE player_uuid = ? ORDER BY timestamp_ms DESC LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, playerId.toString());
            ps.setInt(2, limit <= 0 ? 500 : limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TierChangeEntry.Reason reason;
                    try {
                        reason = TierChangeEntry.Reason.valueOf(rs.getString("reason"));
                    } catch (Exception ignored) {
                        reason = TierChangeEntry.Reason.ADMIN_SET;
                    }
                    list.add(new TierChangeEntry(
                            UUID.fromString(rs.getString("player_uuid")),
                            rs.getString("player_name"),
                            rs.getInt("tier_before"),
                            rs.getInt("tier_after"),
                            reason,
                            rs.getString("detail"),
                            rs.getLong("timestamp_ms")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getTierHistory failed: " + e.getMessage());
        }
        return list;
    }

    /** Get recent kills where this player was killer or victim (for /tieradmin player &lt;name&gt;). */
    public List<KillRecord> getKillsForPlayer(UUID playerId, int limit) {
        List<KillRecord> list = new ArrayList<>();
        String sql = "SELECT killer_uuid, killer_name, victim_uuid, victim_name, " +
                     "killer_tier_before, killer_tier_after, victim_tier_before, victim_tier_after, timestamp_ms " +
                     "FROM kill_records WHERE killer_uuid = ? OR victim_uuid = ? ORDER BY timestamp_ms DESC LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            String id = playerId.toString();
            ps.setString(1, id);
            ps.setString(2, id);
            ps.setInt(3, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new KillRecord(
                            UUID.fromString(rs.getString("killer_uuid")),
                            rs.getString("killer_name"),
                            UUID.fromString(rs.getString("victim_uuid")),
                            rs.getString("victim_name"),
                            rs.getInt("killer_tier_before"),
                            rs.getInt("killer_tier_after"),
                            rs.getInt("victim_tier_before"),
                            rs.getInt("victim_tier_after"),
                            rs.getLong("timestamp_ms")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getKillsForPlayer failed: " + e.getMessage());
        }
        return list;
    }

    /** Get top players by tier (for /tier top). */
    public List<PlayerTierRow> getTopTiers(int limit) {
        List<PlayerTierRow> list = new ArrayList<>();
        String sql = "SELECT uuid, name, tier FROM player_tiers WHERE tier > 1 ORDER BY tier DESC, updated_at DESC LIMIT ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new PlayerTierRow(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("name"),
                            rs.getInt("tier")
                    ));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("getTopTiers failed: " + e.getMessage());
        }
        return list;
    }

    public static class PlayerTierRow {
        public final UUID uuid;
        public final String name;
        public final int tier;

        public PlayerTierRow(UUID uuid, String name, int tier) {
            this.uuid = uuid;
            this.name = name;
            this.tier = tier;
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Close storage failed: " + e.getMessage());
        }
        connection = null;
    }
}
