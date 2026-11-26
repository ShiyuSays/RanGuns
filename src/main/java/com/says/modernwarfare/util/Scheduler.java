package com.says.modernwarfare.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.plugin.Plugin;

/**
 * Folia / Paper 统一调度入口。
 *
 * <p>Folia 没有全局主线程，不能使用 Bukkit.getScheduler()。所有区域相关操作都必须
 * 投递到坐标所属区域或实体所属区域。Paper 同样实现了这些调度器，因此一份代码
 * 可以同时跑在 Paper 与 Folia 上。</p>
 */
public final class Scheduler {

    private Scheduler() {
    }

    public static void region(Plugin plugin, Location location, Runnable runnable) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        Bukkit.getRegionScheduler().execute(plugin, location, runnable);
    }

    public static void regionLater(Plugin plugin, Location location, long delayTicks, Runnable runnable) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        Bukkit.getRegionScheduler().runDelayed(
                plugin,
                location,
                task -> runnable.run(),
                Math.max(1L, delayTicks)
        );
    }

    public static void player(Plugin plugin, Player player, Runnable runnable) {
        player.getScheduler().run(plugin, task -> runnable.run(), null);
    }

    public static void playerLater(Plugin plugin, Player player, long delayTicks, Runnable runnable) {
        player.getScheduler().runDelayed(
                plugin,
                task -> runnable.run(),
                null,
                Math.max(1L, delayTicks)
        );
    }

    public static void entity(Plugin plugin, Entity entity, Runnable runnable) {
        entity.getScheduler().run(plugin, task -> runnable.run(), null);
    }

    /**
     * 按固定频率在玩家所属区域执行。返回的任务可用于取消。
     */
    public static ScheduledTask playerTimer(Plugin plugin, Player player, long delayTicks,
                                            long periodTicks, Runnable runnable) {
        return player.getScheduler().runAtFixedRate(
                plugin,
                task -> runnable.run(),
                null,
                Math.max(1L, delayTicks),
                Math.max(1L, periodTicks)
        );
    }

    public static void async(Plugin plugin, Runnable runnable) {
        Bukkit.getAsyncScheduler().runNow(plugin, task -> runnable.run());
    }

    public static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }
}
