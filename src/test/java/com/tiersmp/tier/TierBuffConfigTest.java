package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TierBuffConfig: buff values per tier, extra hearts, multipliers.
 */
class TierBuffConfigTest {

    private TierSMPPlugin plugin;
    private TierBuffConfig config;

    @BeforeEach
    void setUp() {
        plugin = mock(TierSMPPlugin.class);
        when(plugin.getDataFolder()).thenReturn(new File(System.getProperty("java.io.tmpdir"), "TierSMP"));
        when(plugin.getConfig()).thenReturn(new org.bukkit.configuration.file.YamlConfiguration());
        doNothing().when(plugin).saveConfig();
        config = new TierBuffConfig(plugin);
        config.load();
    }

    @Test
    @DisplayName("Tier 1 has no buffs and 0 extra hearts")
    void tier1NoBuffs() {
        TierBuffConfig.TierBuffs b = config.getBuffs(1);
        assertEquals(0, b.getMiningMultiplier());
        assertEquals(0, b.getXpMultiplier());
        assertEquals(0, b.getDropsMultiplier());
        assertEquals(0, b.getPotionDurationMultiplier());
        assertEquals(0, b.getExtraHearts());
        assertEquals(1.0, b.getMiningSpeedFactor(), 0.001);
        assertEquals(1.0, b.getDamageFactor(), 0.001);
    }

    @Test
    @DisplayName("Tier 2 has +5% mining/XP/drops, +20% potion, 2 hearts")
    void tier2Buffs() {
        TierBuffConfig.TierBuffs b = config.getBuffs(2);
        assertEquals(5, b.getMiningMultiplier());
        assertEquals(5, b.getXpMultiplier());
        assertEquals(5, b.getDropsMultiplier());
        assertEquals(20, b.getPotionDurationMultiplier());
        assertEquals(2, b.getExtraHearts());
        assertEquals(1.05, b.getMiningSpeedFactor(), 0.001);
        assertEquals(1.05, b.getDamageFactor(), 0.001);
    }

    @Test
    @DisplayName("Tier 4 has +25% mining/XP/drops, +30% potion, 4 hearts")
    void tier4Buffs() {
        TierBuffConfig.TierBuffs b = config.getBuffs(4);
        assertEquals(25, b.getMiningMultiplier());
        assertEquals(30, b.getPotionDurationMultiplier());
        assertEquals(4, b.getExtraHearts());
    }

    @Test
    @DisplayName("Tier 7 has +40% mining/XP/drops, +50% potion, 7 hearts")
    void tier7Buffs() {
        TierBuffConfig.TierBuffs b = config.getBuffs(7);
        assertEquals(40, b.getMiningMultiplier());
        assertEquals(50, b.getPotionDurationMultiplier());
        assertEquals(7, b.getExtraHearts());
    }

    @Test
    @DisplayName("Tier 10 has +60% mining/XP/drops, +75% potion, 10 hearts")
    void tier10Buffs() {
        TierBuffConfig.TierBuffs b = config.getBuffs(10);
        assertEquals(60, b.getMiningMultiplier());
        assertEquals(75, b.getPotionDurationMultiplier());
        assertEquals(10, b.getExtraHearts());
        assertEquals(1.60, b.getMiningSpeedFactor(), 0.001);
        assertEquals(1.75, b.getPotionDurationFactor(), 0.001);
    }

    @Test
    @DisplayName("Permanent hearts: Tier 2=2, Tier 3=3, ... Tier 10=10")
    void permanentHeartsTier2To10() {
        for (int t = 2; t <= 10; t++) {
            assertEquals(t, config.getBuffs(t).getExtraHearts(), "Tier " + t + " should have " + t + " extra hearts");
        }
    }

    @Test
    @DisplayName("Out-of-range tier clamped to 1-10")
    void outOfRangeClamped() {
        assertNotNull(config.getBuffs(0));
        assertNotNull(config.getBuffs(11));
        assertEquals(config.getBuffs(1).getExtraHearts(), config.getBuffs(0).getExtraHearts());
        assertEquals(config.getBuffs(10).getExtraHearts(), config.getBuffs(11).getExtraHearts());
    }
}
