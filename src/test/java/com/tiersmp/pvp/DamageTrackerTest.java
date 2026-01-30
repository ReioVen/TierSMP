package com.tiersmp.pvp;

import com.tiersmp.TierSMPPlugin;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for DamageTracker: victim fought back threshold, record and clear.
 */
class DamageTrackerTest {

    private TierSMPPlugin plugin;
    private DamageTracker tracker;
    private UUID victimId;
    private UUID killerId;

    @BeforeEach
    void setUp() {
        plugin = mock(TierSMPPlugin.class);
        when(plugin.getConfig()).thenReturn(new org.bukkit.configuration.file.YamlConfiguration());
        tracker = new DamageTracker(plugin);
        victimId = UUID.randomUUID();
        killerId = UUID.randomUUID();
    }

    @Test
    @DisplayName("Victim fought back: false when no damage recorded")
    void victimFoughtBackFalseWhenNoDamage() {
        assertFalse(tracker.victimFoughtBack(victimId, killerId));
    }

    @Test
    @DisplayName("Victim fought back: true when damage >= threshold")
    void victimFoughtBackTrueWhenEnoughDamage() {
        Player victim = mock(Player.class);
        Player killer = mock(Player.class);
        when(victim.getUniqueId()).thenReturn(victimId);
        when(killer.getUniqueId()).thenReturn(killerId);
        tracker.recordPvPDamage(victim, killer, 2.0); // victim damaged killer
        assertTrue(tracker.victimFoughtBack(victimId, killerId));
    }

    @Test
    @DisplayName("Victim fought back: false when damage below threshold")
    void victimFoughtBackFalseWhenBelowThreshold() {
        Player victim = mock(Player.class);
        Player killer = mock(Player.class);
        when(victim.getUniqueId()).thenReturn(victimId);
        when(killer.getUniqueId()).thenReturn(killerId);
        tracker.recordPvPDamage(victim, killer, 0.5);
        assertFalse(tracker.victimFoughtBack(victimId, killerId));
    }

    @Test
    @DisplayName("Clear victim damage removes tracking")
    void clearVictimDamage() {
        Player victim = mock(Player.class);
        Player killer = mock(Player.class);
        when(victim.getUniqueId()).thenReturn(victimId);
        when(killer.getUniqueId()).thenReturn(killerId);
        tracker.recordPvPDamage(victim, killer, 2.0);
        assertTrue(tracker.victimFoughtBack(victimId, killerId));
        tracker.clearVictimDamage(victimId, killerId);
        assertFalse(tracker.victimFoughtBack(victimId, killerId));
    }

    @Test
    @DisplayName("Clear for player removes all tracking for that player")
    void clearForPlayer() {
        Player victim = mock(Player.class);
        Player killer = mock(Player.class);
        when(victim.getUniqueId()).thenReturn(victimId);
        when(killer.getUniqueId()).thenReturn(killerId);
        tracker.recordPvPDamage(victim, killer, 2.0);
        tracker.clearForPlayer(victimId);
        assertFalse(tracker.victimFoughtBack(victimId, killerId));
    }
}
