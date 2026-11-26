package com.says.modernwarfare.listener;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.station.Station;
import com.says.modernwarfare.station.StationGui;
import com.says.modernwarfare.station.StationHolder;
import com.says.modernwarfare.station.StationRecipe;
import com.says.modernwarfare.station.StationService;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Iterator;

/**
 * 工作台转换、合成台交互、大箱子 GUI 点击与保护。
 *
 * <p>普通工作台已恢复原版功能；只有顶面放着橡木压力板的工作台才是枪械合成台。</p>
 */
public final class StationListener implements Listener {

    private final ModernWarfarePlugin plugin;
    private final StationService stations;

    public StationListener(ModernWarfarePlugin plugin, StationService stations) {
        this.plugin = plugin;
        this.stations = stations;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            handleRightClick(event, player, block);
            return;
        }
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            handleLeftClick(event, player, block);
        }
    }

    private void handleRightClick(PlayerInteractEvent event, Player player, Block block) {
        ItemStack held = player.getInventory().getItemInMainHand();

        if (block.getType() == Material.CRAFTING_TABLE) {
            Station station = stations.stationAt(block, true);
            if (station != null) {
                event.setCancelled(true);
                event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                stations.open(player, station);
                return;
            }

            // 普通工作台保持原版功能；只有拿着橡木压力板且顶面为空时才转换成合成台。
            if (held.getType() == Material.OAK_PRESSURE_PLATE && block.getRelative(BlockFace.UP).isEmpty()) {
                event.setCancelled(true);
                event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
                placePlateOnTop(player, block, held);
            }
            return;
        }

        if (block.getType() == Material.OAK_PRESSURE_PLATE
                && block.getRelative(BlockFace.DOWN).getType() == Material.CRAFTING_TABLE) {
            Station station = stations.stationAt(block, true);
            if (station == null) {
                return;
            }
            event.setCancelled(true);
            event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
            stations.open(player, station);
        }
    }

    private void handleLeftClick(PlayerInteractEvent event, Player player, Block block) {
        // 潜行左键留给 BlockBreakEvent 拆台，避免与提交材料冲突。
        if (player.isSneaking()) {
            return;
        }

        Station station = stations.existingAt(block);
        boolean isStationStructure = station != null
                || block.getType() == Material.CRAFTING_TABLE
                || (block.getType() == Material.OAK_PRESSURE_PLATE
                && block.getRelative(BlockFace.DOWN).getType() == Material.CRAFTING_TABLE);
        if (!isStationStructure) {
            return;
        }
        if (station == null && block.getType() == Material.CRAFTING_TABLE
                && block.getRelative(BlockFace.UP).getType() != Material.OAK_PRESSURE_PLATE) {
            return;
        }

        event.setCancelled(true);
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        stations.deposit(player, block);
    }

    /**
     * 手动把压力板放到工作台顶面。仍然先触发 BlockPlaceEvent，领地/保护插件
     * 可以正常拦截。这样无论玩家点到工作台的哪一面，都能稳定完成转换。
     */
    private void placePlateOnTop(Player player, Block table, ItemStack held) {
        Block target = table.getRelative(BlockFace.UP);
        if (!target.isEmpty()) {
            stations.actionBar(player, "§e工作台上方需要留空。");
            return;
        }

        BlockPlaceEvent placeEvent = new BlockPlaceEvent(
                target, target.getState(), table, held.clone(), player, true, EquipmentSlot.HAND
        );
        org.bukkit.Bukkit.getPluginManager().callEvent(placeEvent);
        if (placeEvent.isCancelled() || !placeEvent.canBuild() || !target.isEmpty()) {
            stations.message(player, "§c这里无法放置橡木压力板。");
            return;
        }

        target.setType(Material.OAK_PRESSURE_PLATE, true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.getAmount() <= 1) {
                player.getInventory().setItemInMainHand(null);
            } else {
                hand.setAmount(hand.getAmount() - 1);
                player.getInventory().setItemInMainHand(hand);
            }
        }
        stations.onPlatePlaced(target, player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() != Material.OAK_PRESSURE_PLATE) {
            return;
        }
        stations.onPlatePlaced(event.getBlockPlaced(), event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        stations.handleBreak(event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof StationHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != top || !event.isLeftClick()) {
            return;
        }

        int slot = event.getRawSlot();
        if (slot == StationGui.PISTOL_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.PISTOL);
        } else if (slot == StationGui.SMG_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.SMG);
        } else if (slot == StationGui.RIFLE_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.RIFLE);
        } else if (slot == StationGui.SNIPER_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.SNIPER);
        } else if (slot == StationGui.SHOTGUN_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.SHOTGUN);
        } else if (slot == StationGui.BULLET_SLOT) {
            stations.playButtonSound(player);
            stations.selectRecipe(player, holder.stationId(), StationRecipe.BULLETS);
        } else if (slot == StationGui.RED_SLOT) {
            stations.playButtonSound(player);
            stations.refund(player, holder.stationId());
        } else if (slot == StationGui.GREEN_SLOT) {
            stations.playButtonSound(player);
            stations.craft(player, holder.stationId());
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StationHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDisplayDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof TextDisplay
                && event.getEntity().getPersistentDataContainer().has(
                plugin.items().stationIdKey(), PersistentDataType.STRING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        stations.onChunkLoad(event.getChunk());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!plugin.settings().protectStations()) {
            return;
        }
        Iterator<Block> iterator = event.blockList().iterator();
        while (iterator.hasNext()) {
            if (stations.isStationBlock(iterator.next())) {
                iterator.remove();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!plugin.settings().protectStations()) {
            return;
        }
        Iterator<Block> iterator = event.blockList().iterator();
        while (iterator.hasNext()) {
            if (stations.isStationBlock(iterator.next())) {
                iterator.remove();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!plugin.settings().protectStations()) {
            return;
        }
        for (Block block : event.getBlocks()) {
            if (stations.isStationBlock(block)
                    || stations.isStationBlock(block.getRelative(event.getDirection()))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!plugin.settings().protectStations()) {
            return;
        }
        for (Block block : event.getBlocks()) {
            if (stations.isStationBlock(block)
                    || stations.isStationBlock(block.getRelative(event.getDirection()))) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (plugin.settings().protectStations() && stations.isStationBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        if (plugin.settings().protectStations() && stations.isStationBlock(event.getToBlock())) {
            event.setCancelled(true);
        }
    }
}
