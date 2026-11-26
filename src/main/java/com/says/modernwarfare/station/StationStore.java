package com.says.modernwarfare.station;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.util.Scheduler;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * 合成台数据持久化。数据量很小，保存成独立 stations.yml。
 *
 * <p>快照在区域线程生成，实际磁盘写入交给 Folia 的 AsyncScheduler，避免在
 * 区域线程里做 I/O。</p>
 */
public final class StationStore {

    private final ModernWarfarePlugin plugin;
    private final File file;
    private final Map<String, Station> stations = new ConcurrentHashMap<>();

    private final Object saveLock = new Object();
    private final Object fileLock = new Object();
    private String pendingYaml;
    private boolean writerRunning;
    private volatile boolean closed;

    public StationStore(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stations.yml");
    }

    public void load() {
        stations.clear();
        if (!file.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("stations");
        if (section == null) {
            return;
        }

        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null) {
                continue;
            }
            try {
                String worldRaw = entry.getString("world");
                UUID worldId = parseUuid(worldRaw);
                if (worldId == null) {
                    String worldName = entry.getString("world-name");
                    World world = worldName == null ? null : Bukkit.getWorld(worldName);
                    if (world == null) {
                        plugin.getLogger().warning("跳过找不到世界的合成台: " + id);
                        continue;
                    }
                    worldId = world.getUID();
                }

                Station station = new Station(
                        worldId,
                        entry.getInt("x"),
                        entry.getInt("y"),
                        entry.getInt("z"),
                        entry.getInt("materials.iron"),
                        entry.getInt("materials.glowstone"),
                        entry.getInt("materials.redstone"),
                        entry.getInt("materials.copper"),
                        entry.getInt("materials.gunpowder"),
                        entry.getInt("materials.oak-planks"),
                        entry.getInt("materials.lapis-lazuli"),
                        entry.getInt("materials.spyglass"),
                        entry.getInt("materials.gold-ingots"),
                        entry.getInt("materials.diamond"),
                        entry.getInt("materials.oak-logs"),
                        entry.getInt("materials.blaze-rods"),
                        entry.getInt("materials.gold-blocks"),
                        entry.getInt("materials.iron-blocks")
                );
                station.selectedRecipe(StationRecipe.fromKey(entry.getString("selected-recipe")));
                stations.put(station.id(), station);

                if (entry.contains("result")) {
                    plugin.getLogger().warning("合成台 " + id
                            + " 含有旧版悬浮成品。新版本改为合成后自动放入背包，该旧成品已忽略。");
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "读取合成台失败: " + id, ex);
            }
        }
        plugin.getLogger().info("已载入 " + stations.size() + " 台枪械合成台。");
    }

    public Station get(String id) {
        return id == null ? null : stations.get(id);
    }

    public Station getAt(World world, int x, int y, int z) {
        if (world == null) {
            return null;
        }
        return stations.get(Station.idOf(world.getUID(), x, y, z));
    }

    public Station getAt(Block block) {
        if (block == null) {
            return null;
        }
        return getAt(block.getWorld(), block.getX(), block.getY(), block.getZ());
    }

    public Station createAt(Block block) {
        Station existing = getAt(block);
        if (existing != null) {
            return existing;
        }
        Station station = new Station(
                block.getWorld().getUID(),
                block.getX(), block.getY(), block.getZ(),
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
        );
        stations.put(station.id(), station);
        saveAsync();
        return station;
    }

    public void remove(String id) {
        if (id != null && stations.remove(id) != null) {
            saveAsync();
        }
    }

    public Collection<Station> all() {
        return List.copyOf(new ArrayList<>(stations.values()));
    }

    public int size() {
        return stations.size();
    }

    /**
     * 生成当前数据快照并异步落盘。多次调用会合并，永远写最新快照。
     */
    public void saveAsync() {
        if (closed) {
            return;
        }
        final String yaml;
        try {
            yaml = snapshot();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "生成合成台数据快照失败", ex);
            return;
        }

        synchronized (saveLock) {
            pendingYaml = yaml;
            if (writerRunning) {
                return;
            }
            writerRunning = true;
        }

        try {
            Scheduler.async(plugin, this::drainSaves);
        } catch (RuntimeException ex) {
            synchronized (saveLock) {
                writerRunning = false;
            }
            plugin.getLogger().log(Level.WARNING, "提交异步保存任务失败，改为同步保存", ex);
            saveNow();
        }
    }

    private void drainSaves() {
        while (true) {
            String yaml;
            synchronized (saveLock) {
                if (closed) {
                    writerRunning = false;
                    return;
                }
                yaml = pendingYaml;
                pendingYaml = null;
                if (yaml == null) {
                    writerRunning = false;
                    return;
                }
            }
            synchronized (fileLock) {
                if (closed) {
                    synchronized (saveLock) {
                        writerRunning = false;
                    }
                    return;
                }
                writeToDisk(yaml);
            }
        }
    }

    public void saveNow() {
        closed = true;
        String yaml;
        try {
            yaml = snapshot();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "生成合成台数据快照失败", ex);
            return;
        }
        synchronized (fileLock) {
            writeToDisk(yaml);
        }
    }

    private String snapshot() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().header("Ran的枪械插件 - 枪械合成台数据。请勿在服务器运行时手改。");
        for (Station station : stations.values()) {
            String path = "stations." + station.id();
            yaml.set(path + ".world", station.worldId().toString());
            World world = station.world();
            if (world != null) {
                yaml.set(path + ".world-name", world.getName());
            }
            yaml.set(path + ".x", station.x());
            yaml.set(path + ".y", station.y());
            yaml.set(path + ".z", station.z());
            yaml.set(path + ".materials.iron", station.iron());
            yaml.set(path + ".materials.glowstone", station.glowstone());
            yaml.set(path + ".materials.redstone", station.redstone());
            yaml.set(path + ".materials.copper", station.copper());
            yaml.set(path + ".materials.gunpowder", station.gunpowder());
            yaml.set(path + ".materials.oak-planks", station.oakPlanks());
            yaml.set(path + ".materials.lapis-lazuli", station.lapisLazuli());
            yaml.set(path + ".materials.spyglass", station.spyglass());
            yaml.set(path + ".materials.gold-ingots", station.goldIngot());
            yaml.set(path + ".materials.diamond", station.diamond());
            yaml.set(path + ".materials.oak-logs", station.oakLog());
            yaml.set(path + ".materials.blaze-rods", station.blazeRod());
            yaml.set(path + ".materials.gold-blocks", station.goldBlock());
            yaml.set(path + ".materials.iron-blocks", station.ironBlock());
            StationRecipe selected = station.selectedRecipe();
            yaml.set(path + ".selected-recipe", selected == null ? null : selected.name());
        }
        return yaml.saveToString();
    }

    private void writeToDisk(String yaml) {
        try {
            Path target = file.toPath();
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(temp, yaml, StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "保存 stations.yml 失败", ex);
        }
    }

    private static UUID parseUuid(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
