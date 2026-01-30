package com.tiersmp.storage;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TierStorage: persistence, get/set tier, kill records, tier history, cooldown, top tiers.
 */
class TierStorageTest {

    @TempDir
    Path tempDir;
    private TierSMPPlugin plugin;
    private TierStorage storage;
    private UUID uuid1;
    private UUID uuid2;

    @BeforeEach
    void setUp() {
        plugin = mock(TierSMPPlugin.class);
        when(plugin.getDataFolder()).thenReturn(tempDir.resolve("TierSMP").toFile());
        when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getLogger("TierSMP"));
        storage = new TierStorage(plugin);
        assertTrue(storage.initialize());
        uuid1 = UUID.randomUUID();
        uuid2 = UUID.randomUUID();
    }

    @AfterEach
    void tearDown() {
        if (storage != null) storage.close();
    }

    @Test
    @DisplayName("Get tier returns 1 for new player")
    void getTierNewPlayer() {
        assertEquals(1, storage.getTier(uuid1));
    }

    @Test
    @DisplayName("Set and get tier persist")
    void setAndGetTier() {
        storage.setTier(uuid1, "Player1", 5);
        assertEquals(5, storage.getTier(uuid1));
        assertEquals("Player1", storage.getPlayerName(uuid1));
    }

    @Test
    @DisplayName("Tier clamped to 1-10 on set")
    void tierClamped() {
        storage.setTier(uuid1, "P", 0);
        assertEquals(1, storage.getTier(uuid1));
        storage.setTier(uuid1, "P", 15);
        assertEquals(10, storage.getTier(uuid1));
    }

    @Test
    @DisplayName("Record kill and get latest kills")
    void recordKillAndLatestKills() {
        storage.setTier(uuid1, "Killer", 3);
        storage.setTier(uuid2, "Victim", 4);
        storage.recordKill(uuid1, "Killer", uuid2, "Victim", 3, 4, 4, 2);
        List<KillRecord> kills = storage.getLatestKills(20);
        assertFalse(kills.isEmpty());
        assertEquals("Killer", kills.get(0).getKillerName());
        assertEquals("Victim", kills.get(0).getVictimName());
        assertEquals(3, kills.get(0).getKillerTierBefore());
        assertEquals(4, kills.get(0).getKillerTierAfter());
        assertEquals(4, kills.get(0).getVictimTierBefore());
        assertEquals(2, kills.get(0).getVictimTierAfter());
    }

    @Test
    @DisplayName("Record tier change and get history")
    void recordTierChangeAndHistory() {
        storage.setTier(uuid1, "P", 2);
        storage.recordTierChange(uuid1, "P", 1, 2, TierChangeEntry.Reason.PVP_KILL.name(), "Killed X");
        List<TierChangeEntry> hist = storage.getTierHistory(uuid1, 10);
        assertFalse(hist.isEmpty());
        assertEquals(1, hist.get(0).getTierBefore());
        assertEquals(2, hist.get(0).getTierAfter());
        assertEquals(TierChangeEntry.Reason.PVP_KILL, hist.get(0).getReason());
    }

    @Test
    @DisplayName("Has killed within cooldown: false before any kill")
    void cooldownFalseBeforeKill() {
        assertFalse(storage.hasKilledWithinCooldown(uuid1, uuid2));
    }

    @Test
    @DisplayName("Has killed within cooldown: true right after kill")
    void cooldownTrueAfterKill() {
        storage.recordKill(uuid1, "K", uuid2, "V", 2, 3, 4, 2);
        assertTrue(storage.hasKilledWithinCooldown(uuid1, uuid2));
    }

    @Test
    @DisplayName("Get top tiers returns players above tier 1")
    void getTopTiers() {
        storage.setTier(uuid1, "A", 5);
        storage.setTier(uuid2, "B", 3);
        List<TierStorage.PlayerTierRow> top = storage.getTopTiers(10);
        assertTrue(top.size() >= 2);
        assertTrue(top.stream().anyMatch(r -> r.name.equals("A") && r.tier == 5));
        assertTrue(top.stream().anyMatch(r -> r.name.equals("B") && r.tier == 3));
    }

    @Test
    @DisplayName("Get kills for player (killer or victim)")
    void getKillsForPlayer() {
        storage.recordKill(uuid1, "K", uuid2, "V", 2, 3, 4, 2);
        List<KillRecord> forKiller = storage.getKillsForPlayer(uuid1, 10);
        List<KillRecord> forVictim = storage.getKillsForPlayer(uuid2, 10);
        assertFalse(forKiller.isEmpty());
        assertFalse(forVictim.isEmpty());
        assertEquals(uuid1, forKiller.get(0).getKillerId());
        assertEquals(uuid2, forVictim.get(0).getVictimId());
    }

    @Test
    @DisplayName("Close does not throw")
    void close() {
        storage.close();
        assertDoesNotThrow(() -> storage.close());
    }
}
