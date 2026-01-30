package com.tiersmp.tier;

import com.tiersmp.TierSMPPlugin;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;

/**
 * Defines buff values per tier: mining speed, XP gain, mob drops, potion duration, and extra hearts.
 * Values are loaded from config and clamped to tier 1-10.
 */
public class TierBuffConfig {

    private static final int MIN_TIER = 1;
    private static final int MAX_TIER = 10;

    private final TierSMPPlugin plugin;
    private final Map<Integer, TierBuffs> buffsByTier = new HashMap<>();

    public TierBuffConfig(TierSMPPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Load buff configuration. If config is missing, uses built-in defaults per spec.
     */
    public void load() {
        buffsByTier.clear();
        FileConfiguration config = plugin.getConfig();

        // Built-in defaults per specification
        setDefault(config, "tiers.1.mining-multiplier", 0);
        setDefault(config, "tiers.1.xp-multiplier", 0);
        setDefault(config, "tiers.1.drops-multiplier", 0);
        setDefault(config, "tiers.1.potion-duration-multiplier", 0);
        setDefault(config, "tiers.1.extra-hearts", 0);

        setDefault(config, "tiers.2.mining-multiplier", 5);
        setDefault(config, "tiers.2.xp-multiplier", 5);
        setDefault(config, "tiers.2.drops-multiplier", 5);
        setDefault(config, "tiers.2.potion-duration-multiplier", 20);
        setDefault(config, "tiers.2.extra-hearts", 2);

        setDefault(config, "tiers.3.mining-multiplier", 5);
        setDefault(config, "tiers.3.xp-multiplier", 5);
        setDefault(config, "tiers.3.drops-multiplier", 5);
        setDefault(config, "tiers.3.potion-duration-multiplier", 20);
        setDefault(config, "tiers.3.extra-hearts", 3);

        setDefault(config, "tiers.4.mining-multiplier", 25);
        setDefault(config, "tiers.4.xp-multiplier", 25);
        setDefault(config, "tiers.4.drops-multiplier", 25);
        setDefault(config, "tiers.4.potion-duration-multiplier", 30);
        setDefault(config, "tiers.4.extra-hearts", 4);

        setDefault(config, "tiers.5.mining-multiplier", 25);
        setDefault(config, "tiers.5.xp-multiplier", 25);
        setDefault(config, "tiers.5.drops-multiplier", 25);
        setDefault(config, "tiers.5.potion-duration-multiplier", 30);
        setDefault(config, "tiers.5.extra-hearts", 5);

        setDefault(config, "tiers.6.mining-multiplier", 25);
        setDefault(config, "tiers.6.xp-multiplier", 25);
        setDefault(config, "tiers.6.drops-multiplier", 25);
        setDefault(config, "tiers.6.potion-duration-multiplier", 30);
        setDefault(config, "tiers.6.extra-hearts", 6);

        setDefault(config, "tiers.7.mining-multiplier", 40);
        setDefault(config, "tiers.7.xp-multiplier", 40);
        setDefault(config, "tiers.7.drops-multiplier", 40);
        setDefault(config, "tiers.7.potion-duration-multiplier", 50);
        setDefault(config, "tiers.7.extra-hearts", 7);

        setDefault(config, "tiers.8.mining-multiplier", 40);
        setDefault(config, "tiers.8.xp-multiplier", 40);
        setDefault(config, "tiers.8.drops-multiplier", 40);
        setDefault(config, "tiers.8.potion-duration-multiplier", 50);
        setDefault(config, "tiers.8.extra-hearts", 8);

        setDefault(config, "tiers.9.mining-multiplier", 60);
        setDefault(config, "tiers.9.xp-multiplier", 60);
        setDefault(config, "tiers.9.drops-multiplier", 60);
        setDefault(config, "tiers.9.potion-duration-multiplier", 75);
        setDefault(config, "tiers.9.extra-hearts", 9);

        setDefault(config, "tiers.10.mining-multiplier", 60);
        setDefault(config, "tiers.10.xp-multiplier", 60);
        setDefault(config, "tiers.10.drops-multiplier", 60);
        setDefault(config, "tiers.10.potion-duration-multiplier", 75);
        setDefault(config, "tiers.10.extra-hearts", 10);

        plugin.saveConfig();

        for (int t = MIN_TIER; t <= MAX_TIER; t++) {
            String base = "tiers." + t;
            TierBuffs b = new TierBuffs(
                    config.getInt(base + ".mining-multiplier", 0),
                    config.getInt(base + ".xp-multiplier", 0),
                    config.getInt(base + ".drops-multiplier", 0),
                    config.getInt(base + ".potion-duration-multiplier", 0),
                    config.getInt(base + ".extra-hearts", 0)
            );
            buffsByTier.put(t, b);
        }
    }

    private void setDefault(FileConfiguration config, String path, Object value) {
        if (!config.contains(path)) {
            config.set(path, value);
        }
    }

    /** Get buffs for a tier (1-10). Tier 1 returns no buffs; out-of-range returns tier 1. */
    public TierBuffs getBuffs(int tier) {
        int t = Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
        return buffsByTier.getOrDefault(t, buffsByTier.get(MIN_TIER));
    }

    public static int getMinTier() {
        return MIN_TIER;
    }

    public static int getMaxTier() {
        return MAX_TIER;
    }

    /** Immutable buff values for one tier. Multipliers are percentages (e.g. 5 = +5%). */
    public static class TierBuffs {
        private final int miningMultiplier;   // +X% mining speed
        private final int xpMultiplier;       // +X% XP gain
        private final int dropsMultiplier;    // +X% mob drops
        private final int potionDurationMultiplier; // +X% potion duration
        private final int extraHearts;        // permanent extra hearts (2 per heart)

        public TierBuffs(int miningMultiplier, int xpMultiplier, int dropsMultiplier,
                         int potionDurationMultiplier, int extraHearts) {
            this.miningMultiplier = miningMultiplier;
            this.xpMultiplier = xpMultiplier;
            this.dropsMultiplier = dropsMultiplier;
            this.potionDurationMultiplier = potionDurationMultiplier;
            this.extraHearts = Math.max(0, extraHearts);
        }

        public int getMiningMultiplier() { return miningMultiplier; }
        public int getXpMultiplier() { return xpMultiplier; }
        public int getDropsMultiplier() { return dropsMultiplier; }
        public int getPotionDurationMultiplier() { return potionDurationMultiplier; }
        public int getExtraHearts() { return extraHearts; }

        /** Multiplier for mining speed: 1.0 + (miningMultiplier/100). */
        public double getMiningSpeedFactor() {
            return 1.0 + (miningMultiplier / 100.0);
        }
        /** Multiplier for XP: 1.0 + (xpMultiplier/100). */
        public double getXpFactor() {
            return 1.0 + (xpMultiplier / 100.0);
        }
        /** Multiplier for mob drops: 1.0 + (dropsMultiplier/100). */
        public double getDropsFactor() {
            return 1.0 + (dropsMultiplier / 100.0);
        }
        /** Multiplier for potion duration: 1.0 + (potionDurationMultiplier/100). */
        public double getPotionDurationFactor() {
            return 1.0 + (potionDurationMultiplier / 100.0);
        }
        /** Damage bonus (PvP & PvE): same scale as mining (1.0 + miningMultiplier/100). */
        public double getDamageFactor() {
            return getMiningSpeedFactor();
        }
    }
}
