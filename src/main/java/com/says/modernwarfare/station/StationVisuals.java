package com.says.modernwarfare.station;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 合成台上方的悬浮字。先选择配方，再显示该配方对应的材料进度。
 *
 * <p>展示实体不持久化，区块重新载入时由 {@code StationService} 根据 stations.yml
 * 重新生成，避免重启后出现重复悬浮字。</p>
 */
public final class StationVisuals {

    private static final int LINE_COUNT = 10;
    private static final double TITLE_Y = 3.47D;
    private static final double LINE_STEP = 0.22D;

    private final ModernWarfarePlugin plugin;
    private final Map<String, Visual> visuals = new ConcurrentHashMap<>();

    public StationVisuals(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 清理并按当前数据重建一台合成台的全部悬浮字。必须在合成台区域线程调用。
     */
    public void ensure(Station station) {
        World world = station.world();
        Location base = station.baseLocation();
        if (world == null || base == null) {
            return;
        }

        Visual old = visuals.remove(station.id());
        if (old != null) {
            old.remove();
        }
        removeTagged(station, base);

        List<TextDisplay> lines = new ArrayList<>(LINE_COUNT);
        for (int index = 0; index < LINE_COUNT; index++) {
            double y = TITLE_Y - (LINE_STEP * index);
            Location location = new Location(world, station.x() + 0.5D, station.y() + y, station.z() + 0.5D);
            TextDisplay display = world.spawn(location, TextDisplay.class, entity -> {
                configureBase(entity);
                entity.setAlignment(TextDisplay.TextAlignment.CENTER);
                entity.setLineWidth(240);
                entity.setSeeThrough(false);
                entity.setShadowed(true);
                entity.setDefaultBackground(false);
                entity.setBackgroundColor(Color.fromARGB(105, 0, 0, 0));
                entity.getPersistentDataContainer().set(
                        plugin.items().stationIdKey(), PersistentDataType.STRING, station.id());
                entity.getPersistentDataContainer().set(
                        plugin.items().displayKindKey(), PersistentDataType.STRING, "hologram");
            });
            display.text(lineText(station, index));
            lines.add(display);
        }

        visuals.put(station.id(), new Visual(lines));
    }

    /**
     * 只刷新文字。若实体丢失则自动 ensure。
     */
    public void update(Station station) {
        Visual visual = visuals.get(station.id());
        if (visual == null || visual.invalid()) {
            ensure(station);
            return;
        }

        for (int index = 0; index < LINE_COUNT; index++) {
            visual.lines().get(index).text(lineText(station, index));
        }
    }

    /**
     * 移除这台合成台的全部悬浮展示。必须在合成台区域线程调用。
     */
    public void remove(Station station) {
        Visual visual = visuals.remove(station.id());
        if (visual != null) {
            visual.remove();
        }
        World world = station.world();
        if (world != null) {
            removeTagged(station, station.baseLocation());
        }
    }

    private void configureBase(Display display) {
        display.setBillboard(Display.Billboard.CENTER);
        display.setPersistent(false);
        display.setInvulnerable(true);
        display.setGravity(false);
        display.setSilent(true);
        display.setViewRange(1.2F);
        display.setTeleportDuration(0);
    }

    private Component lineText(Station station, int index) {
        Settings settings = plugin.settings();
        StationRecipe selected = station.selectedRecipe();

        if (index == 0) {
            return Component.text(settings.hologramTitle(), NamedTextColor.GOLD, TextDecoration.BOLD);
        }
        if (selected == null) {
            return switch (index) {
                case 1 -> Component.text("尚未选择配方", NamedTextColor.GRAY);
                case 2 -> Component.text("右键打开合成台，左键选择配方", NamedTextColor.DARK_GRAY);
                case 9 -> Component.text("左键提交材料 · 右键打开合成台", NamedTextColor.GRAY);
                default -> Component.empty();
            };
        }

        boolean ready = isReady(station, selected);
        if (index == 1) {
            return Component.text("当前配方：" + selected.displayName(), NamedTextColor.GOLD, TextDecoration.BOLD);
        }
        if (index >= 2 && index <= 7) {
            int materialIndex = index - 2;
            List<StationMaterial> materials = selected.materials();
            if (materialIndex < materials.size()) {
                StationMaterial material = materials.get(materialIndex);
                return Text.countLine(material.displayName(), station.amountOf(material),
                        required(selected, material), NamedTextColor.WHITE);
            }
            return Component.empty();
        }
        if (index == 8) {
            return Text.greenYellow("产出：" + outputName(selected, settings));
        }
        return Component.text(
                ready ? "材料已齐 · 右键打开合成台" : "左键提交材料 · 右键打开合成台",
                ready ? NamedTextColor.GREEN : NamedTextColor.GRAY
        );
    }

    private int required(StationRecipe recipe, StationMaterial material) {
        return recipe.required(material, plugin.settings());
    }

    private String outputName(StationRecipe recipe, Settings settings) {
        return switch (recipe) {
            case PISTOL -> "手枪 ×1";
            case SMG -> "冲锋枪 ×1";
            case RIFLE -> "步枪 ×1";
            case SNIPER -> "狙击枪 ×1";
            case SHOTGUN -> "霰弹枪 ×1";
            case BULLETS -> "子弹 ×" + settings.bulletYield();
        };
    }

    private boolean isReady(Station station, StationRecipe recipe) {
        for (StationMaterial material : recipe.materials()) {
            if (station.amountOf(material) < required(recipe, material)) {
                return false;
            }
        }
        return true;
    }

    private void removeTagged(Station station, Location base) {
        World world = station.world();
        if (world == null || base == null) {
            return;
        }
        Location center = base.clone().add(0.5D, 2.2D, 0.5D);
        for (Entity entity : world.getNearbyEntities(center, 3.0D, 4.5D, 3.0D)) {
            if (!(entity instanceof TextDisplay) && !(entity instanceof ItemDisplay)) {
                continue;
            }
            String id = entity.getPersistentDataContainer().get(
                    plugin.items().stationIdKey(), PersistentDataType.STRING
            );
            if (station.id().equals(id)) {
                entity.remove();
            }
        }
    }

    private static final class Visual {
        private final List<TextDisplay> lines;

        private Visual(List<TextDisplay> lines) {
            this.lines = lines;
        }

        private List<TextDisplay> lines() {
            return lines;
        }

        private boolean invalid() {
            if (lines.size() != LINE_COUNT) {
                return true;
            }
            for (TextDisplay line : lines) {
                if (line == null || !line.isValid()) {
                    return true;
                }
            }
            return false;
        }

        private void remove() {
            for (TextDisplay line : lines) {
                if (line != null && line.isValid()) {
                    line.remove();
                }
            }
            lines.clear();
        }
    }
}
