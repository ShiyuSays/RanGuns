package com.says.modernwarfare.weapon;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.item.ItemFactory;
import com.says.modernwarfare.util.Scheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * 冲锋枪全自动开火状态机。
 *
 * <pre>
 * 单击 -> 打一发，进入待命
 * 继续收到挥臂心跳 -> 进入连发，按 800 发/分钟输出
 * 心跳中断 500ms / 换弹 / 切枪 / 打开界面 / 退出 -> 停止
 * </pre>
 *
 * <p>Minecraft 服务端拿不到“左键是否仍按住”的布尔值，只能通过客户端持续发送的
 * 挥臂事件判断长按。这里用一次短激活窗口过滤单击：单击只会打一发。</p>
 */
public final class SmgFireController {

    private static final long TICK_MS = 50L;
    private static final long ACTIVATION_DELAY_MS = 100L;
    private static final long HEARTBEAT_TIMEOUT_MS = 500L;

    private final ModernWarfarePlugin plugin;
    private final Predicate<Player> singleShot;
    private final Map<UUID, State> states = new ConcurrentHashMap<>();

    public SmgFireController(ModernWarfarePlugin plugin, Predicate<Player> singleShot) {
        this.plugin = plugin;
        this.singleShot = singleShot;
    }

    /**
     * 左键按下的起点：先打一发。之后持续挥臂才进入全自动。
     */
    public void press(Player player) {
        UUID uuid = player.getUniqueId();
        State existing = states.get(uuid);
        if (existing != null) {
            signal(existing);
            return;
        }
        if (!singleShot.test(player)) {
            return;
        }

        long now = System.currentTimeMillis();
        State state = new State(now);
        ScheduledTask task = Scheduler.playerTimer(
                plugin, player, 1L, 1L, () -> tick(player, state)
        );
        if (task == null) {
            return;
        }
        state.task = task;
        states.put(uuid, state);
    }

    /**
     * 客户端挥臂心跳。
     *
     * <p>对着天空左键时，部分客户端只会发挥臂包、不一定触发 PlayerInteractEvent；
     * 因此这里在状态不存在时也直接开始一次射击，避免天空完全不开火。</p>
     */
    public void swing(Player player) {
        State state = states.get(player.getUniqueId());
        if (state == null) {
            press(player);
            return;
        }
        signal(state);
    }

    private void signal(State state) {
        long now = System.currentTimeMillis();
        state.lastSignal = now;
        if (now - state.startedAt >= ACTIVATION_DELAY_MS) {
            state.auto = true;
        }
    }

    private void tick(Player player, State state) {
        UUID uuid = player.getUniqueId();
        if (states.get(uuid) != state) {
            cancel(state);
            return;
        }
        if (!player.isOnline()) {
            stop(player);
            return;
        }

        long now = System.currentTimeMillis();
        if (now - state.lastSignal > HEARTBEAT_TIMEOUT_MS) {
            stop(player);
            return;
        }
        if (!state.auto) {
            return;
        }

        ItemFactory items = plugin.items();
        ItemStack held = player.getInventory().getItemInMainHand();
        GunType type = items.gunType(held);
        if (type == null || !type.automatic()) {
            stop(player);
            return;
        }

        long interval = Math.max(1L, type.fireIntervalMs(plugin.settings()));
        state.accumulator += TICK_MS;
        int safety = 0;
        while (state.accumulator >= interval && safety++ < 20) {
            if (!singleShot.test(player)) {
                stop(player);
                return;
            }
            state.accumulator -= interval;
        }
    }

    public void stop(Player player) {
        State state = states.remove(player.getUniqueId());
        if (state != null) {
            cancel(state);
        }
    }

    public void clear() {
        for (State state : states.values()) {
            cancel(state);
        }
        states.clear();
    }

    private static void cancel(State state) {
        if (state.task != null && !state.task.isCancelled()) {
            state.task.cancel();
        }
    }

    private static final class State {
        private final long startedAt;
        private volatile long lastSignal;
        private volatile boolean auto;
        private long accumulator;
        private ScheduledTask task;

        private State(long startedAt) {
            this.startedAt = startedAt;
            this.lastSignal = startedAt;
        }
    }
}
