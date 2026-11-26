package com.says.modernwarfare.weapon;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.item.ItemFactory;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 狙击枪的真实望远镜开镜。
 *
 * <p>开镜时把主手临时换成真正的望远镜并 startUsingItem，客户端进入原版
 * 望远镜视角；蓝框/橙色遮罩等外观由客户端资源包决定。关镜时清掉使用状态，
 * 把原来的狙击枪连同弹夹数据放回原快捷栏。</p>
 */
public final class SniperScopeService {

    private final ModernWarfarePlugin plugin;
    private final Map<UUID, ScopeState> scoped = new ConcurrentHashMap<>();

    public SniperScopeService(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isScoped(Player player) {
        return player != null && scoped.containsKey(player.getUniqueId());
    }

    public void open(Player player) {
        if (player == null || player.getGameMode() == GameMode.SPECTATOR || isScoped(player)) {
            return;
        }

        ItemFactory items = plugin.items();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (items.gunType(held) != GunType.SNIPER || plugin.guns().isReloading(player)) {
            return;
        }

        int slot = player.getInventory().getHeldItemSlot();
        ScopeState state = new ScopeState(held.clone(), slot);
        scoped.put(player.getUniqueId(), state);

        player.getInventory().setItemInMainHand(new ItemStack(Material.SPYGLASS));
        player.startUsingItem(EquipmentSlot.HAND);
        player.sendActionBar("§d狙击镜已打开 §7· §f松开右键开火");
        player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_USE, 0.9F, 1.0F);
    }

    public void close(Player player) {
        if (player == null) {
            return;
        }
        ScopeState state = scoped.remove(player.getUniqueId());
        if (state == null || !player.isOnline()) {
            return;
        }

        player.clearActiveItem();
        if (player.getInventory().getHeldItemSlot() == state.slot) {
            player.getInventory().setItemInMainHand(state.sniper);
        } else {
            player.getInventory().setItem(state.slot, state.sniper);
        }
        player.sendActionBar("§7狙击镜已关闭");
        player.playSound(player.getLocation(), Sound.ITEM_SPYGLASS_STOP_USING, 0.8F, 1.0F);
    }

    public void closeAll() {
        for (UUID uuid : scoped.keySet()) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null) {
                close(player);
            } else {
                scoped.remove(uuid);
            }
        }
    }

    private record ScopeState(ItemStack sniper, int slot) {
    }
}
