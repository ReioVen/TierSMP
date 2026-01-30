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
 * Unit tests for TierManager: tier gain/loss, victim fought back,
 * min/max tier, repeated kills (no 24h cooldown), cross-tier kills.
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
    @DisplayName("Tier gain scales with victim; victim loses 2 (or 3 if tier 8+)")
    void tierGainAndLoss() {
        storage.setTier(killerId, "Killer", 3);
        storage.setTier(victimId, "Victim", 5);
        // Victim must have "fought back" (damaged killer) for killer to gain tier
        org.bukkit.entity.Player victimPlayer = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player killerPlayer = mock(org.bukkit.entity.Player.class);
        when(victimPlayer.getUniqueId()).thenReturn(victimId);
        when(killerPlayer.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(victimPlayer, killerPlayer, 2.0); // victim damaged killer = fought back

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(changed);
        // Killer gain = floor((5-3+1)/2) = 1 → killer 4. Victim tier 5 loses 2 → 3.
        assertEquals(4, storage.getTier(killerId));
        assertEquals(3, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Killer at max tier 10 does not go above 10")
    void killerMaxTierCap() {
        storage.setTier(killerId, "Killer", 10);
        storage.setTier(victimId, "Victim", 5);
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        when(v.getName()).thenReturn("Victim");
        when(k.getName()).thenReturn("Killer");
        damageTracker.recordPvPDamage(v, k, 2.0);

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(changed);
        assertEquals(10, storage.getTier(killerId));
        assertEquals(3, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Victim at tier 1 stays at min 1; killer gets min +1 for any valid kill")
    void victimMinTierFloor() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 1);
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(v, k, 2.0);

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(changed);
        // Scaled gain = 0 but min gain 1 → killer 2+1=3. Victim 1-2 = floor 1.
        assertEquals(3, storage.getTier(killerId));
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("No tier gain if victim did not fight back; victim still loses 2")
    void noGainIfVictimDidNotFightBack() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 4);
        // Do NOT record any damage from victim to killer

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertFalse(changed);
        assertEquals(2, storage.getTier(killerId));
        assertEquals(2, storage.getTier(victimId)); // victim tier 4 loses 2
    }

    @Test
    @DisplayName("No 24h cooldown: killing same victim twice gives tier both times")
    void noCooldownSameVictimCanGainTwice() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 4);
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(v, k, 2.0);

        tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertEquals(3, storage.getTier(killerId));
        assertEquals(2, storage.getTier(victimId));

        // Second kill same victim: no cooldown, killer gains again
        storage.setTier(victimId, "Victim", 3);
        damageTracker.recordPvPDamage(v, k, 2.0);
        boolean second = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(second);
        assertEquals(4, storage.getTier(killerId)); // 3 + gain(3-3+1)/2=0 -> max(1,0)=1 -> 4
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Tier 1 vs tier 1: killer gets +1 (min gain), victim stays 1")
    void tier1vsTier1MinGain() {
        storage.setTier(killerId, "Killer", 1);
        storage.setTier(victimId, "Victim", 1);
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(v, k, 2.0);

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(changed);
        assertEquals(2, storage.getTier(killerId));
        assertEquals(1, storage.getTier(victimId));
    }

    @Test
    @DisplayName("Victim tier 8–10 loses 3 on death")
    void victimHighTierLosesThree() {
        storage.setTier(killerId, "Killer", 2);
        storage.setTier(victimId, "Victim", 9);
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(v, k, 2.0);

        boolean changed = tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");
        assertTrue(changed);
        // Killer gain = floor((9-2+1)/2) = 4 → killer 6. Victim tier 9 loses 3 → 6.
        assertEquals(6, storage.getTier(killerId));
        assertEquals(6, storage.getTier(victimId));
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
        org.bukkit.entity.Player v = mock(org.bukkit.entity.Player.class);
        org.bukkit.entity.Player k = mock(org.bukkit.entity.Player.class);
        when(v.getUniqueId()).thenReturn(victimId);
        when(k.getUniqueId()).thenReturn(killerId);
        damageTracker.recordPvPDamage(v, k, 2.0);
        tierManager.processPvPKill(killerId, "Killer", victimId, "Victim");

        List<KillRecord> kills = tierManager.getLatestKills(20);
        assertFalse(kills.isEmpty());
        assertEquals("Killer", kills.get(0).getKillerName());
        assertEquals("Victim", kills.get(0).getVictimName());
        // Killer 2, victim 4: gain 1 → killer 3; victim 4 loses 2 → 2
        assertEquals(2, kills.get(0).getKillerTierBefore());
        assertEquals(3, kills.get(0).getKillerTierAfter());
        assertEquals(4, kills.get(0).getVictimTierBefore());
        assertEquals(2, kills.get(0).getVictimTierAfter());

        List<TierChangeEntry> histKiller = tierManager.getTierHistory(killerId, 10);
        assertFalse(histKiller.isEmpty());
        assertEquals(TierChangeEntry.Reason.PVP_KILL, histKiller.get(0).getReason());
        List<TierChangeEntry> histVictim = tierManager.getTierHistory(victimId, 10);
        assertFalse(histVictim.isEmpty());
        assertEquals(TierChangeEntry.Reason.PVP_DEATH, histVictim.get(0).getReason());
    }
}
