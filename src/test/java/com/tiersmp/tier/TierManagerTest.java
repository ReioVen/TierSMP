package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import com.tiersmp.model.KillRecord;
import com.tiersmp.model.TierChangeEntry;
import com.tiersmp.pvp.DamageTracker;
import com.tiersmp.storage.TierStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TierManager: 24h cooldown (one kill per victim per 24h gives tier),
 * drain formula (killer gain −1, victim loss +1).
 */
class TierManagerTest {

    @TempDir
    Path tempDir;
    private TierSMPPlugin plugin;
    private TierStorage storage;
    private TierManager tierManager;
    private DamageTracker damageTracker;
    private TierBuffConfig buffConfig;
    private UUID killerId;
    private UUID victimId;

    @BeforeEach
    void setUp() throws Exception {
        plugin = mock(TierSMPPlugin.class);
        File dataFolder = tempDir.resolve("TierSMP").toFile();
        dataFolder.mkdirs();
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.getLogger()).thenReturn(java.util.logging.Logger.getLogger("TierSMP"));
        when(plugin.getConfig()).thenReturn(new org.bukkit.configuration.file.YamlConfiguration());
        doNothing().when(plugin).saveConfig();

        buffConfig = new TierBuffConfig(plugin);
        buffConfig.load();

        storage = new TierStorage(plugin);
        assertTrue(storage.initialize());

        damageTracker = new DamageTracker(plugin);
        when(plugin.getDamageTracker()).thenReturn(damageTracker);
        when(plugin.getStorage()).thenReturn(storage);

        tierManager = new TierManager(plugin, storage, buffConfig);
        when(plugin.getTierManager()).thenReturn(tierManager);

        killerId = UUID.randomUUID();
        victimId = UUID.randomUUID();
    }

    @AfterEach
    void tearDown() {
        if (storage != null) storage.close();
    }

    @Test
    @DisplayName("Drain: killer gains at least +1, victim loses 3 (tiers 1–7) or 4 (8+)")
    void tierGainAndLoss() {
        storage.setTier(killerId, "Killer", 3);
        storage.setTier(victimId, "Victim", 5);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        // scaled = 1, gain = max(1, 0) = 1. Victim 5 loses 3 → 2.
        assertEquals(4, storage.getTier(killerId));
        assertEquals(2, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Killer at max tier 10 does not go above 10; victim still loses 3")
    void killerMaxTierCap() {
        storage.setTier(killerId, "Killer", 10);
        storage.setTier(victimId, "Victim", 5);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        assertEquals(10, storage.getTier(killerId));
        assertEquals(2, storage.getTier(victimId)); // 5 - 3
    }

    @Test
    @DisplayName("Killer 5+ tiers above victim gains 0 (no reward for stomping)")
    void killerFivePlusTiersAboveVictimGainsZero() {
        storage.setTier(killerId, "Killer", 8);
        storage.setTier(victimId, "Victim", 2); // 6 tiers above
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        assertEquals(8, storage.getTier(killerId)); // no gain
        assertEquals(1, storage.getTier(victimId)); // 2 - 3 = floor 1
    }

    @Test
    @DisplayName("Victim at tier 1 stays at min 1; killer gets at least +1")
    void victimMinTierFloor() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 1);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        // scaled = 0, gain = max(1, -1) = 1. Victim 1 - 3 = floor 1.
        assertEquals(3, storage.getTier(killerId));
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Killer gains at least +1; drain still reduces scale")
    void gainWhenVictimDidNotFightBack() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 4);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        // scaled = 1, gain = max(1, 0) = 1. Victim 4 - 3 = 1.
        assertEquals(3, storage.getTier(killerId));
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("24h cooldown: only first kill per victim per 24h gives tier; 2nd kill = no tier for killer")
    void cooldownSecondKillSameVictim() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 4);
        TierManager.ProcessPvPResult first = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, first);
        assertEquals(3, storage.getTier(killerId)); // gain 1
        assertEquals(1, storage.getTier(victimId)); // 4 - 3

        // Second kill of same victim within 24h: cooldown — no tier gain for killer, victim still loses
        storage.setTier(victimId, "Victim", 2); // victim respawned at 2
        TierManager.ProcessPvPResult second = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.COOLDOWN, second);
        assertEquals(3, storage.getTier(killerId)); // unchanged
        assertEquals(1, storage.getTier(victimId)); // 2 - 3 = floor 1
    }

    @Test
    @DisplayName("Tier 1 vs tier 1: killer gets at least +1, victim stays 1")
    void tier1vsTier1MinGain() {
        storage.setTier(killerId, "Killer", 1);
        storage.setTier(victimId, "Victim", 1);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        // scaled = 0, gain = max(1, -1) = 1. Victim 1 - 3 = floor 1.
        assertEquals(2, storage.getTier(killerId));
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Victim tier 8–10 loses 4 on death; killer gain = scaled − 1")
    void victimHighTierLosesFour() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 9);
        TierManager.ProcessPvPResult result = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(TierManager.ProcessPvPResult.APPLIED, result);
        // scaled = 4, gain = 3 (drain). Killer 2+3=5. Victim 9 loses 4 → 5.
        assertEquals(5, storage.getTier(killerId));
        assertEquals(5, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Admin set and reset tier")
    void adminSetAndReset() {
        storage.setTier(killerId, "Killer", 5);
        tierManager.setTier(killerId, "Killer", 8);
        assertEquals(8, storage.getTier(killerId));
        tierManager.resetTier(killerId, "Killer");
        assertEquals(1, storage.getTier(killerId));
    }

    @Test
    @DisplayName("Latest kills and tier history recorded")
    void latestKillsAndHistoryRecorded() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 4);
        tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");

        List<KillRecord> kills = tierManager.getLatestKills(20);
        assertFalse(kills.isEmpty());
        assertEquals("Killer", kills.get(0).getKillerName());
        assertEquals("Victim", kills.get(0).getVictimName());
        // Killer 2, victim 4: gain 1 → killer 3; victim 4 loses 3 → 1
        assertEquals(2, kills.get(0).getKillerTierBefore());
        assertEquals(3, kills.get(0).getKillerTierAfter());
        assertEquals(4, kills.get(0).getVictimTierBefore());
        assertEquals(1, kills.get(0).getVictimTierAfter());

        List<TierChangeEntry> histKiller = tierManager.getTierHistory(killerId, 10);
        assertFalse(histKiller.isEmpty());
        assertEquals(TierChangeEntry.Reason.PVP_KILL, histKiller.get(0).getReason());
        List<TierChangeEntry> histVictim = tierManager.getTierHistory(victimId, 10);
        assertFalse(histVictim.isEmpty());
        assertEquals(TierChangeEntry.Reason.PVP_DEATH, histVictim.get(0).getReason());
    }
}
