package com.says.modernwarfare;

import com.says.modernwarfare.command.MwCommand;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.item.ItemFactory;
import com.says.modernwarfare.listener.GunListener;
import com.says.modernwarfare.listener.StationListener;
import com.says.modernwarfare.station.StationService;
import com.says.modernwarfare.station.StationStore;
import com.says.modernwarfare.station.StationVisuals;
import com.says.modernwarfare.util.Scheduler;
import com.says.modernwarfare.weapon.GunService;
import com.says.modernwarfare.weapon.SniperScopeService;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Ran的枪械插件主类。
 */
public final class ModernWarfarePlugin extends JavaPlugin {

    private volatile Settings settings;
    private ItemFactory items;
    private StationStore stationStore;
    private StationVisuals stationVisuals;
    private StationService stationService;
    private GunService gunService;
    private SniperScopeService sniperScopeService;

    @Override
    public void onEnable() {
        migrateLegacyDataFolder();
        saveDefaultConfig();
        migrateConfig();
        this.settings = Settings.load(getConfig());
        this.items = new ItemFactory(this);
        this.stationStore = new StationStore(this);
        this.stationStore.load();
        this.stationVisuals = new StationVisuals(this);
        this.stationService = new StationService(this, stationStore, stationVisuals);
        this.gunService = new GunService(this);
        this.sniperScopeService = new SniperScopeService(this);

        GunListener gunListener = new GunListener(this, gunService);
        StationListener stationListener = new StationListener(this, stationService);
        Bukkit.getPluginManager().registerEvents(gunListener, this);
        Bukkit.getPluginManager().registerEvents(stationListener, this);

        MwCommand command = new MwCommand(this);
        if (getCommand("mw") != null) {
            getCommand("mw").setExecutor(command);
            getCommand("mw").setTabCompleter(command);
        }

        stationService.restoreAll();

        getLogger().info("Ran的枪械插件已启用。平台: "
                + (Scheduler.isFolia() ? "Folia" : "Paper")
                + "，合成台: " + stationStore.size()
                + "，弹夹: " + settings.magazineSize() + " 发");
    }

    @Override
    public void onDisable() {
        if (sniperScopeService != null) {
            sniperScopeService.closeAll();
        }
        if (stationStore != null) {
            stationStore.saveNow();
        }
        getLogger().info("Ran的枪械插件已关闭。");
    }

    public void reload() {
        if (sniperScopeService != null) {
            sniperScopeService.closeAll();
        }
        reloadConfig();
        migrateConfig();
        this.settings = Settings.load(getConfig());
        stationService.refreshAll();
    }

    /**
     * 把旧版配置里的默认射程/换弹时间/子弹产出升级到当前值。只升级旧默认值，
     * 已经手动改过的数值保持不动。
     */
    private void migrateLegacyDataFolder() {
        File target = getDataFolder();
        File legacy = new File(target.getParentFile(), "ModernWarfare");
        if (!legacy.isDirectory()) {
            return;
        }
        String[] existing = target.list();
        if (existing != null && existing.length > 0) {
            return;
        }
        try {
            Path source = legacy.toPath();
            Path destination = target.toPath();
            try (var paths = Files.walk(source)) {
                for (Path path : (Iterable<Path>) paths::iterator) {
                    Path relative = source.relativize(path);
                    Path output = destination.resolve(relative.toString());
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(output);
                    } else {
                        Files.createDirectories(output.getParent());
                        Files.copy(path, output, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            getLogger().info("已从 plugins/ModernWarfare 迁移旧配置与合成台数据。");
        } catch (Exception exception) {
            getLogger().warning("旧数据目录迁移失败: " + exception.getMessage());
        }
    }

    private void migrateConfig() {
        int version = getConfig().getInt("config-version", 0);
        if (version >= 21) {
            return;
        }

        boolean changed = false;
        if (version < 2) {
            if (Math.abs(getConfig().getDouble("pistol.range", 40.0D) - 40.0D) < 1.0E-6D) {
                getConfig().set("pistol.range", 16.0D);
                changed = true;
            }
            if (!getConfig().isSet("pistol.reload-time-ms")) {
                getConfig().set("pistol.reload-time-ms", 1500L);
                changed = true;
            }
            if (!getConfig().isSet("bullet.output")) {
                getConfig().set("bullet.output", 30);
                changed = true;
            }
            if (!getConfig().isSet("bullet.recipe.copper-ingots")) {
                getConfig().set("bullet.recipe.copper-ingots", 20);
                changed = true;
            }
            if (!getConfig().isSet("bullet.recipe.gunpowder")) {
                getConfig().set("bullet.recipe.gunpowder", 20);
                changed = true;
            }
            if (getConfig().isSet("pistol.reload-cooldown-ms")) {
                getConfig().set("pistol.reload-cooldown-ms", null);
                changed = true;
            }
            if (getConfig().isSet("bullet.yield")) {
                getConfig().set("bullet.yield", null);
                changed = true;
            }
        }

        changed |= setDefault("pistol.armor-penetration-chance", 0.4D);
        changed |= setDefault("smg.armor-penetration-chance", 0.4D);
        changed |= setDefault("rifle.armor-penetration-chance", 0.5D);
        changed |= setDefault("sniper.armor-penetration-chance", 0.8D);
        changed |= setDefault("shotgun.armor-penetration-chance", 0.3D);
        changed |= setDefault("pistol.recoil", 0.04D);
        changed |= setDefault("smg.recoil", 0.04D);
        changed |= setDefault("rifle.recoil", 0.06D);
        changed |= setDefault("sniper.recoil", 0.08D);
        changed |= setDefault("shotgun.recoil", 0.1D);

        changed |= setDefault("smg.magazine-size", 40);
        changed |= setDefault("smg.damage", 7.0D);
        changed |= setDefault("smg.range", 16.0D);
        changed |= setDefault("smg.reload-time-ms", 2000L);
        changed |= setDefault("smg.recipe.iron-ingots", 22);
        changed |= setDefault("smg.recipe.oak-planks", 4);
        changed |= setDefault("smg.recipe.glowstone-dust", 2);
        changed |= setDefault("smg.recipe.redstone", 3);
        changed |= setDefault("smg.recipe.lapis-lazuli", 2);
        changed |= setDefault("smg.fire-rate-rpm", 800);
        if (getConfig().isSet("smg.fire-cooldown-ms")) {
            getConfig().set("smg.fire-cooldown-ms", null);
            changed = true;
        }

        if (getConfig().isSet("models")) {
            getConfig().set("models", null);
            changed = true;
        }
        if (getConfig().isSet("resource-pack")) {
            getConfig().set("resource-pack", null);
            changed = true;
        }

        changed |= setDefault("rifle.magazine-size", 30);
        changed |= setDefault("rifle.damage", 10.0D);
        changed |= setDefault("rifle.range", 28.0D);
        changed |= setDefault("rifle.fire-rate-rpm", 600);
        changed |= setDefault("rifle.reload-time-ms", 2500L);
        changed |= setDefault("rifle.recipe.iron-blocks", 2);
        changed |= setDefault("rifle.recipe.iron-ingots", 13);
        changed |= setDefault("rifle.recipe.oak-logs", 3);
        changed |= setDefault("rifle.recipe.lapis-lazuli", 3);
        changed |= setDefault("rifle.recipe.redstone", 4);

        changed |= setDefault("sniper.magazine-size", 5);
        changed |= setDefault("sniper.damage", 24.0D);
        changed |= setDefault("sniper.range", 64.0D);
        changed |= setDefault("sniper.fire-cooldown-ms", 1200L);
        changed |= setDefault("sniper.reload-time-ms", 3000L);
        changed |= setDefault("sniper.recipe.iron-ingots", 40);
        changed |= setDefault("sniper.recipe.oak-planks", 10);
        changed |= setDefault("sniper.recipe.spyglass", 1);
        changed |= setDefault("sniper.recipe.redstone", 3);
        changed |= setDefault("sniper.recipe.gold-ingots", 2);
        changed |= setDefault("sniper.recipe.diamond", 1);

        if (version < 6
                && Math.abs(getConfig().getDouble("sniper.damage", 24.0D) - 18.0D) < 1.0E-6D) {
            getConfig().set("sniper.damage", 24.0D);
            changed = true;
        }

        changed |= setDefault("shotgun.magazine-size", 7);
        changed |= setDefault("shotgun.damage", 4.0D);
        changed |= setDefault("shotgun.range", 10.0D);
        changed |= setDefault("shotgun.pellets", 8);
        changed |= setDefault("shotgun.spread", 0.12D);
        changed |= setDefault("shotgun.fire-cooldown-ms", 1000L);
        changed |= setDefault("shotgun.shell-load-time-ms", 700L);
        changed |= setDefault("shotgun.recipe.iron-ingots", 20);
        changed |= setDefault("shotgun.recipe.oak-logs", 6);
        changed |= setDefault("shotgun.recipe.blaze-rod", 1);
        changed |= setDefault("shotgun.recipe.gold-block", 1);

        long oldShellTime = getConfig().getLong("shotgun.shell-load-time-ms", 700L);
        if (version < 10 && (oldShellTime == 600L || oldShellTime == 800L)) {
            getConfig().set("shotgun.shell-load-time-ms", 700L);
            changed = true;
        }

        if (version < 12
                && Math.abs(getConfig().getDouble("rifle.damage", 10.0D) - 8.0D) < 1.0E-6D) {
            getConfig().set("rifle.damage", 10.0D);
            changed = true;
        }

        if (version < 13
                && getConfig().getLong("rifle.reload-time-ms", 2500L) == 2800L) {
            getConfig().set("rifle.reload-time-ms", 2500L);
            changed = true;
        }

        if (version < 17) {
            if ("§8[§6现代战争§8] §r".equals(getConfig().getString("messages.prefix"))) {
                getConfig().set("messages.prefix", "§8[§6Ran的枪械§8] §r");
                changed = true;
            }
        }
        if (version < 18
                && "Ran的枪械合成台".equals(getConfig().getString("station.hologram-title"))) {
            getConfig().set("station.hologram-title", "枪械合成台");
            changed = true;
        }

        if (version < 21) {
            if (Math.abs(getConfig().getDouble("pistol.recoil", 0.04D) - 0.0D) < 1.0E-6D) {
                getConfig().set("pistol.recoil", 0.04D);
                changed = true;
            }
            if (Math.abs(getConfig().getDouble("smg.recoil", 0.04D) - 0.0D) < 1.0E-6D) {
                getConfig().set("smg.recoil", 0.04D);
                changed = true;
            }
            if (Math.abs(getConfig().getDouble("rifle.recoil", 0.06D) - 0.2D) < 1.0E-6D) {
                getConfig().set("rifle.recoil", 0.06D);
                changed = true;
            }
            if (Math.abs(getConfig().getDouble("sniper.recoil", 0.08D) - 0.4D) < 1.0E-6D) {
                getConfig().set("sniper.recoil", 0.08D);
                changed = true;
            }
            if (Math.abs(getConfig().getDouble("shotgun.recoil", 0.1D) - 0.6D) < 1.0E-6D) {
                getConfig().set("shotgun.recoil", 0.1D);
                changed = true;
            }
        }

        getConfig().set("config-version", 21);
        if (changed || version < 21) {
            saveConfig();
        }
    }

    private boolean setDefault(String path, Object value) {
        if (getConfig().isSet(path)) {
            return false;
        }
        getConfig().set(path, value);
        return true;
    }

    public Settings settings() {
        return settings;
    }

    public ItemFactory items() {
        return items;
    }

    public StationService stations() {
        return stationService;
    }

    public StationStore stationStore() {
        return stationStore;
    }

    public GunService guns() {
        return gunService;
    }

    public SniperScopeService scope() {
        return sniperScopeService;
    }
}
