package com.tiersmp;

import com.tiersmp.commands.TierAdminCommand;
import com.tiersmp.commands.TierCommand;
import com.tiersmp.listeners.*;
import com.tiersmp.storage.TierStorage;
import com.tiersmp.tier.TierManager;
import com.tiersmp.tier.TierBuffConfig;
import com.tiersmp.tier.TierBuffsApplier;
import com.tiersmp.pvp.DamageTracker;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.logging.Level;

/**
 * Main plugin class for TierSMP.
 * Manages tier-based PvP, buffs, persistence, and commands.
 * Compatible with Paper 1.20+.
 */
public final class TierSMPPlugin extends JavaPlugin {

    private TierStorage storage;
    private TierManager tierManager;
    private DamageTracker damageTracker;
    private TierBuffConfig buffConfig;
    private TierBuffsApplier tierBuffsApplier;
    private int tabListTaskId = -1;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        // Load buff configuration (mining, XP, drops, hearts per tier)
        buffConfig = new TierBuffConfig(this);
        buffConfig.load();

        // Persistent storage (SQLite)
        storage = new TierStorage(this);
        if (!storage.initialize()) {
            getLogger().severe("Failed to initialize tier storage. Plugin disabled.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Core tier logic: gain/loss, validation, history
        tierManager = new TierManager(this, storage, buffConfig);

        // Tracks who damaged whom (for "victim fought back" validation)
        damageTracker = new DamageTracker(this);

        tierBuffsApplier = new TierBuffsApplier(this);

        // Register commands
        Objects.requireNonNull(getCommand("tier")).setExecutor(new TierCommand(this));
        Objects.requireNonNull(getCommand("tier")).setTabCompleter(new TierCommand(this));
        Objects.requireNonNull(getCommand("tieradmin")).setExecutor(new TierAdminCommand(this));
        Objects.requireNonNull(getCommand("tieradmin")).setTabCompleter(new TierAdminCommand(this));

        // Register event listeners
        getServer().getPluginManager().registerEvents(new PlayerDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new BlockBreakListener(this), this);
        getServer().getPluginManager().registerEvents(new EntityDeathListener(this), this);
        getServer().getPluginManager().registerEvents(new EntityDamageListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerJoinListener(this), this);
        getServer().getPluginManager().registerEvents(new PotionEffectListener(this), this);

        // Repeating task: refresh tab list names so we overwrite other display plugins (TAB, etc.)
        if (getConfig().getBoolean("tab-list.show-tier", true)) {
            int refreshTicks = Math.max(20, getConfig().getInt("tab-list.refresh-ticks", 40));
            tabListTaskId = getServer().getScheduler().scheduleSyncRepeatingTask(this, this::refreshAllTabListNames, refreshTicks, refreshTicks);
        }

        // Optional: PlaceholderAPI so tab plugins can use %tiersmp_tier% in their layout
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new com.tiersmp.placeholders.TierSMPPlaceholders(this).register();
            getLogger().info("PlaceholderAPI found: use %tiersmp_tier% in your tab plugin for tier.");
        }

        getLogger().info("TierSMP enabled. Tier system active.");
    }

    /** Refresh tab list name for all online players (used by repeating task to overwrite other tab plugins). */
    void refreshAllTabListNames() {
        if (tierBuffsApplier == null) return;
        for (org.bukkit.entity.Player player : getServer().getOnlinePlayers()) {
            int tier = tierManager.getTier(player.getUniqueId());
            tierBuffsApplier.updateTabListName(player, tier);
        }
    }

    @Override
    public void onDisable() {
        if (tabListTaskId != -1) {
            getServer().getScheduler().cancelTask(tabListTaskId);
            tabListTaskId = -1;
        }
        if (storage != null) {
            storage.close();
        }
        getLogger().info("TierSMP disabled.");
    }

    public TierStorage getStorage() {
        return storage;
    }

    public TierManager getTierManager() {
        return tierManager;
    }

    public DamageTracker getDamageTracker() {
        return damageTracker;
    }

    public TierBuffConfig getBuffConfig() {
        return buffConfig;
    }

    public TierBuffsApplier getTierBuffsApplier() {
        return tierBuffsApplier;
    }

    /** Log a message at INFO level (respects admin logging toggle from config). */
    public void logInfo(String message) {
        if (getConfig().getBoolean("admin-logging", true)) {
            getLogger().info(message);
        }
    }
}
