package com.says.modernwarfare.listener;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.item.ItemFactory;
import com.says.modernwarfare.weapon.GunService;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.entity.Player;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * 左键开火、右键换弹、禁止拿枪破坏方块。
 */
public final class GunListener implements Listener {

    private final ModernWarfarePlugin plugin;
    private final GunService guns;

    public GunListener(ModernWarfarePlugin plugin, GunService guns) {
        this.plugin = plugin;
        this.guns = guns;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK
                && action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();

        // 开镜期间主手是望远镜；右键松开由 PlayerStopUsingItemEvent 处理。
        if (plugin.scope().isScoped(player)) {
            event.setCancelled(true);
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            return;
        }

        ItemFactory items = plugin.items();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!items.isGun(item)) {
            return;
        }

        // 右键合成台时优先打开界面，而不是开镜或换弹。
        if (action == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
            var clicked = event.getClickedBlock();
            if (clicked.getType() == org.bukkit.Material.CRAFTING_TABLE
                    || (clicked.getType() == org.bukkit.Material.OAK_PRESSURE_PLATE
                    && clicked.getRelative(org.bukkit.block.BlockFace.DOWN).getType() == org.bukkit.Material.CRAFTING_TABLE)) {
                return;
            }
        }

        if (items.gunType(item).automatic()) {
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                if (player.isSneaking()) {
                    guns.reload(player);
                } else {
                    guns.leftClick(player);
                }
                return;
            }
            if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
                event.setCancelled(true);
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                if (player.isSneaking()) {
                    guns.leftClick(player);
                }
                return;
            }
        }

        boolean sniper = items.gunType(item) == com.says.modernwarfare.weapon.GunType.SNIPER;
        if (sniper) {
            if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                if (player.isSneaking()) {
                    guns.reload(player);
                } else {
                    plugin.scope().open(player);
                }
                return;
            }
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);

        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            guns.leftClick(player);
        } else {
            guns.reload(player);
        }
    }



    /**
     * 按住左键时客户端会持续挥臂。冲锋枪用这个心跳维持全自动射击。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onArmSwing(PlayerArmSwingEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        guns.onSwing(event.getPlayer());
    }

    /**
     * Bukkit 的旧挥臂事件作为兼容回调；Paper 的 PlayerArmSwingEvent 已覆盖时跳过，
     * 避免同一次挥臂重复续期。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAnimation(PlayerAnimationEvent event) {
        if (event instanceof PlayerArmSwingEvent) {
            return;
        }
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) {
            return;
        }
        guns.onSwing(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        if (!plugin.items().isGun(item)) {
            return;
        }
        event.setCancelled(true);
        event.getPlayer().sendActionBar("§c枪械无法破坏方块");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDamage(BlockDamageEvent event) {
        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        if (!plugin.items().isGun(item)) {
            return;
        }
        event.setCancelled(true);
        if (plugin.items().gunType(item).automatic()) {
            guns.onSwing(event.getPlayer());
        }
    }

    @EventHandler
    public void onToggleSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking()) {
            // 松开潜行后停止左键连发；右键连射不受影响。
            guns.stopAutoFire(event.getPlayer());
        }
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        guns.stopAutoFire(player);
        guns.cancelReload(player);
        plugin.scope().close(player);
    }

    @EventHandler
    public void onStopUsing(PlayerStopUsingItemEvent event) {
        Player player = event.getPlayer();
        if (!plugin.scope().isScoped(player)) {
            return;
        }
        boolean stillHoldingScope = player.getInventory().getItemInMainHand().getType() == Material.SPYGLASS;
        plugin.scope().close(player);
        if (stillHoldingScope) {
            // 右键松开：先恢复狙击枪，再打出这一发。
            guns.leftClick(player);
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            guns.stopAutoFire(player);
            guns.cancelReload(player);
            plugin.scope().close(player);
        }
    }

    /**
     * 受击会中断望远镜使用；先主动关镜，避免 PlayerStopUsingItemEvent
     * 把“受击中断”误判成“松开右键”而被动开火。
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && plugin.scope().isScoped(player)) {
            plugin.scope().close(player);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        plugin.scope().close(event.getEntity());
        guns.clear(event.getEntity());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        guns.cancelReload(event.getPlayer());
        if (plugin.scope().isScoped(event.getPlayer())) {
            event.setCancelled(true);
            plugin.scope().close(event.getPlayer());
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        guns.cancelReload(event.getPlayer());
        if (plugin.scope().isScoped(event.getPlayer())) {
            event.setCancelled(true);
            plugin.scope().close(event.getPlayer());
        }
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        plugin.scope().close(event.getPlayer());
    }

    /**
     * 右键实体不再开枪，只阻止枪械被当成马铠/狼铠装备。
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!plugin.items().isGun(item)) {
            return;
        }
        event.setCancelled(true);
        if (plugin.items().gunType(item).automatic()) {
            if (player.isSneaking()) {
                guns.reload(player);
            } else {
                guns.rightClick(player);
            }
        }
    }

    /**
     * 左键点击实体：取消近战，改用枪械射线开一枪。
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        if (guns.isApplyingGunDamage(player)) {
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (!plugin.items().isGun(item)) {
            return;
        }
        // 枪械命中实体时也会触发这个事件，避免把枪弹伤害再次当近战开枪。
        event.setCancelled(true);
        if (plugin.scope().isScoped(player)) {
            return;
        }
        if (plugin.items().gunType(item).automatic()
                && !player.isSneaking()) {
            return;
        }
        guns.leftClick(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.scope().close(event.getPlayer());
        guns.clear(event.getPlayer());
    }
}
