package com.says.modernwarfare.station;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.util.Scheduler;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 枪械合成台的全部玩法逻辑。所有涉及方块/实体的操作都投递到合成台所在区域。
 *
 * <p>手枪与子弹共用一个材料池。合成台保存当前选择的配方，悬浮字只显示该
 * 配方对应的材料；合成成功后成品直接放入玩家背包。</p>
 */
public final class StationService {

    private final ModernWarfarePlugin plugin;
    private final StationStore store;
    private final StationVisuals visuals;

    public StationService(ModernWarfarePlugin plugin, StationStore store, StationVisuals visuals) {
        this.plugin = plugin;
        this.store = store;
        this.visuals = visuals;
    }

    public StationStore store() {
        return store;
    }

    /**
     * 由工作台或其上方的橡木压力板找出合成台。create=true 时，已经摆好结构
     * 但还没有数据记录的工作台会自动登记。
     */
    public Station stationAt(Block clicked, boolean create) {
        if (clicked == null) {
            return null;
        }
        Block base = baseOf(clicked);
        if (base == null) {
            return null;
        }

        Station existing = store.getAt(base);
        if (existing != null) {
            return existing;
        }
        if (!create || !isStructure(base)) {
            return null;
        }

        Station station = store.createAt(base);
        Scheduler.regionLater(plugin, base.getLocation(), 1L, () -> ensureStation(station));
        return station;
    }

    /**
     * 只按方块找已有记录，不检查结构。用于拆除与保护逻辑。
     */
    public Station existingAt(Block clicked) {
        Block base = baseOf(clicked);
        return base == null ? null : store.getAt(base);
    }

    public boolean isStationBlock(Block block) {
        return existingAt(block) != null;
    }

    public boolean isStructure(Block base) {
        return base.getType() == Material.CRAFTING_TABLE
                && base.getRelative(BlockFace.UP).getType() == Material.OAK_PRESSURE_PLATE;
    }

    public void onPlatePlaced(Block plate, Player player) {
        Block base = plate.getRelative(BlockFace.DOWN);
        if (base.getType() != Material.CRAFTING_TABLE) {
            return;
        }
        Station existing = store.getAt(base);
        if (existing != null) {
            return;
        }
        Station station = store.createAt(base);
        Scheduler.regionLater(plugin, base.getLocation(), 1L, () -> ensureStation(station));
        message(player, "§a枪械合成台已创建。§7右键打开界面，先选择配方，再左键提交材料。");
        plate.getWorld().playSound(plate.getLocation().add(0.5D, 0.5D, 0.5D),
                Sound.BLOCK_NOTE_BLOCK_PLING, 0.8F, 1.6F);
    }

    public void open(Player player, Station station) {
        if (station == null) {
            return;
        }
        World world = station.world();
        Location base = station.baseLocation();
        if (world == null || base == null || !world.isChunkLoaded(station.x() >> 4, station.z() >> 4)) {
            message(player, "§c合成台所在区块未加载。");
            return;
        }
        if (!isStructure(base.getBlock())) {
            removeInvalid(station);
            message(player, "§c合成台结构已损坏，请重新放置橡木压力板。");
            return;
        }

        visuals.update(station);
        Inventory inventory = StationGui.create(plugin, snapshot(station));
        player.openInventory(inventory);
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_DOOR_OPEN, 0.6F, 1.4F);
    }

    /**
     * 选择配方。配方是合成台级别的状态，悬浮字会立刻切换为该配方的材料。
     * 状态修改投递到合成台区域，界面刷新投递回玩家区域。
     */
    public void selectRecipe(Player player, String stationId, StationRecipe recipe) {
        Station station = store.get(stationId);
        if (station == null || recipe == null) {
            return;
        }
        Location base = station.baseLocation();
        if (base == null) {
            message(player, "§c合成台所在世界未加载。");
            return;
        }

        Scheduler.region(plugin, base, () -> {
            Station current = store.get(stationId);
            if (current == null) {
                Scheduler.player(plugin, player, () -> closeIfOpen(player, stationId));
                return;
            }
            current.selectedRecipe(recipe);
            store.saveAsync();
            visuals.update(current);

            StationGui.StationSnapshot snapshot = snapshot(current);
            Scheduler.player(plugin, player, () -> {
                refreshOpenInventory(player, snapshot);
                actionBar(player, "§a已选择配方：§f" + recipe.displayName());
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.65F, 1.35F);
            });
        });
    }

    /**
     * 玩家手持材料左键合成台：一次提交“补齐当前材料还缺的数量”，多余的留在手上。
     */
    public void deposit(Player player, Block clicked) {
        Station station = stationAt(clicked, true);
        if (station == null) {
            return;
        }
        World world = station.world();
        Location base = station.baseLocation();
        if (world == null || base == null || !isStructure(base.getBlock())) {
            removeInvalid(station);
            message(player, "§c合成台结构不完整。");
            return;
        }

        StationRecipe recipe = station.selectedRecipe();
        if (recipe == null) {
            actionBar(player, "§e请先右键合成台，在界面里选择配方");
            return;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        StationMaterial material = StationMaterial.fromMaterial(held.getType());
        if (material == null || !recipe.materials().contains(material)) {
            actionBar(player, "§6手持当前配方需要的材料，左键提交");
            return;
        }

        int required = recipe.required(material, plugin.settings());
        int current = station.amountOf(material);
        if (current >= required) {
            actionBar(player, "§e" + material.displayName() + " 已足够，不需要再提交");
            return;
        }

        int take = Math.min(held.getAmount(), required - current);
        if (take <= 0) {
            return;
        }

        if (held.getAmount() <= take) {
            player.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - take);
            player.getInventory().setItemInMainHand(held);
        }
        station.add(material, take);
        store.saveAsync();
        visuals.update(station);

        actionBar(player, "§a已提交 §f" + take + " §a个" + material.displayName()
                + " §7(" + station.amountOf(material) + "/" + required + ")");
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.55F, 1.45F);
    }

    public void refund(Player player, String stationId) {
        Station station = store.get(stationId);
        if (station == null) {
            closeIfOpen(player, stationId);
            message(player, "§c合成台数据不存在。");
            return;
        }
        Location base = station.baseLocation();
        if (base == null) {
            message(player, "§c合成台所在世界未加载。");
            return;
        }
        Scheduler.region(plugin, base, () -> refundOnRegion(player, stationId));
    }

    private void refundOnRegion(Player player, String stationId) {
        Station station = store.get(stationId);
        if (station == null) {
            Scheduler.player(plugin, player, () -> message(player, "§c合成台数据不存在。"));
            return;
        }

        if (!station.hasAnyMaterial()) {
            StationGui.StationSnapshot snapshot = snapshot(station);
            Scheduler.player(plugin, player, () -> {
                actionBar(player, "§7没有已提交的材料可以退还");
                refreshOpenInventory(player, snapshot);
            });
            return;
        }

        List<ItemStack> refunds = new ArrayList<>();
        refunds.addAll(split(Material.IRON_INGOT, station.iron()));
        refunds.addAll(split(Material.GLOWSTONE_DUST, station.glowstone()));
        refunds.addAll(split(Material.REDSTONE, station.redstone()));
        refunds.addAll(split(Material.COPPER_INGOT, station.copper()));
        refunds.addAll(split(Material.GUNPOWDER, station.gunpowder()));
        refunds.addAll(split(Material.OAK_PLANKS, station.oakPlanks()));
        refunds.addAll(split(Material.LAPIS_LAZULI, station.lapisLazuli()));
        refunds.addAll(split(Material.SPYGLASS, station.spyglass()));
        refunds.addAll(split(Material.GOLD_INGOT, station.goldIngot()));
        refunds.addAll(split(Material.DIAMOND, station.diamond()));
        refunds.addAll(split(Material.OAK_LOG, station.oakLog()));
        refunds.addAll(split(Material.BLAZE_ROD, station.blazeRod()));
        refunds.addAll(split(Material.GOLD_BLOCK, station.goldBlock()));
        refunds.addAll(split(Material.IRON_BLOCK, station.ironBlock()));
        station.clearMaterials();
        store.saveAsync();
        visuals.update(station);

        StationGui.StationSnapshot snapshot = snapshot(station);
        Scheduler.player(plugin, player, () -> {
            for (ItemStack stack : refunds) {
                giveOrDrop(player, stack);
            }
            actionBar(player, "§a已退还全部已提交材料");
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6F, 0.85F);
            refreshOpenInventory(player, snapshot);
        });
    }

    public void craft(Player player, String stationId) {
        Station station = store.get(stationId);
        if (station == null) {
            closeIfOpen(player, stationId);
            message(player, "§c合成台数据不存在。");
            return;
        }
        Location base = station.baseLocation();
        if (base == null) {
            message(player, "§c合成台所在世界未加载。");
            return;
        }
        Scheduler.region(plugin, base, () -> craftOnRegion(player, stationId));
    }

    private void craftOnRegion(Player player, String stationId) {
        Station station = store.get(stationId);
        if (station == null) {
            Scheduler.player(plugin, player, () -> message(player, "§c合成台数据不存在。"));
            return;
        }
        World world = station.world();
        Location base = station.baseLocation();
        if (world == null || base == null || !isStructure(base.getBlock())) {
            removeInvalid(station);
            Scheduler.player(plugin, player, () -> message(player, "§c合成台结构不完整。"));
            return;
        }

        StationRecipe recipe = station.selectedRecipe();
        if (recipe == null) {
            Scheduler.player(plugin, player, () -> actionBar(player, "§e请先在界面里左键选择配方"));
            return;
        }

        Settings settings = plugin.settings();
        List<String> missing = missingMaterials(station, recipe);
        if (!missing.isEmpty()) {
            String text = "§c材料不足：" + String.join("§7、§c", missing);
            Scheduler.player(plugin, player, () -> actionBar(player, text));
            return;
        }

        for (StationMaterial material : recipe.materials()) {
            station.set(material, station.amountOf(material) - recipe.required(material, settings));
        }
        store.saveAsync();
        visuals.update(station);

        ItemStack result = switch (recipe) {
            case PISTOL -> plugin.items().pistol();
            case SMG -> plugin.items().smg();
            case RIFLE -> plugin.items().rifle();
            case SNIPER -> plugin.items().sniper();
            case SHOTGUN -> plugin.items().shotgun();
            case BULLETS -> plugin.items().bullets(settings.bulletYield());
        };

        world.playSound(base.clone().add(0.5D, 1.2D, 0.5D), Sound.BLOCK_ANVIL_USE, 0.9F, 1.25F);
        world.playSound(base.clone().add(0.5D, 1.2D, 0.5D), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.8F);

        Scheduler.player(plugin, player, () -> {
            closeIfOpen(player, stationId);
            boolean pickedUp = giveOrDrop(player, result);
            if (pickedUp) {
                message(player, "§a合成完成，已自动拾取 §f" + resultName(recipe, settings) + "§a。");
            } else {
                message(player, "§e背包已满，成品掉落在你脚下。");
            }
            actionBar(player, "§a+" + resultName(recipe, settings));
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.75F, 1.35F);
        });
    }

    public void handleBreak(BlockBreakEvent event) {
        Station station = existingAt(event.getBlock());
        if (station == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.isSneaking()) {
            event.setCancelled(true);
            actionBar(player, "§c潜行 + 左键可拆除枪械合成台");
            return;
        }
        Location dropAt = event.getBlock().getLocation().add(0.5D, 0.5D, 0.5D);
        dismantle(station, dropAt);
        message(player, "§e枪械合成台已拆除，已提交材料会掉落。");
    }

    public void onChunkLoad(Chunk chunk) {
        for (Station station : store.all()) {
            if (!station.worldId().equals(chunk.getWorld().getUID())) {
                continue;
            }
            if ((station.x() >> 4) != chunk.getX() || (station.z() >> 4) != chunk.getZ()) {
                continue;
            }
            Scheduler.regionLater(plugin, station.baseLocation(), 1L, () -> ensureStation(station));
        }
    }

    public void restoreAll() {
        for (Station station : store.all()) {
            World world = station.world();
            if (world == null) {
                continue;
            }
            Scheduler.region(plugin, station.baseLocation(), () -> ensureStation(station));
        }
    }

    public void refreshAll() {
        for (Station station : store.all()) {
            Location base = station.baseLocation();
            if (base == null) {
                continue;
            }
            Scheduler.region(plugin, base, () -> {
                if (!isChunkLoaded(station)) {
                    return;
                }
                ensureStation(station);
            });
        }
    }

    public StationGui.StationSnapshot snapshot(Station station) {
        return new StationGui.StationSnapshot(
                station.id(),
                station.iron(),
                station.glowstone(),
                station.redstone(),
                station.copper(),
                station.gunpowder(),
                station.oakPlanks(),
                station.lapisLazuli(),
                station.spyglass(),
                station.goldIngot(),
                station.diamond(),
                station.oakLog(),
                station.blazeRod(),
                station.goldBlock(),
                station.ironBlock(),
                station.selectedRecipe()
        );
    }

    private void ensureStation(Station station) {
        World world = station.world();
        Location base = station.baseLocation();
        if (world == null || base == null || !isChunkLoaded(station)) {
            return;
        }
        if (!isStructure(base.getBlock())) {
            removeInvalid(station);
            return;
        }
        visuals.ensure(station);
    }

    private boolean isChunkLoaded(Station station) {
        World world = station.world();
        return world != null && world.isChunkLoaded(station.x() >> 4, station.z() >> 4);
    }

    private void removeInvalid(Station station) {
        visuals.remove(station);
        store.remove(station.id());
    }

    private void dismantle(Station station, Location dropAt) {
        List<ItemStack> drops = new ArrayList<>();
        drops.addAll(split(Material.IRON_INGOT, station.iron()));
        drops.addAll(split(Material.GLOWSTONE_DUST, station.glowstone()));
        drops.addAll(split(Material.REDSTONE, station.redstone()));
        drops.addAll(split(Material.COPPER_INGOT, station.copper()));
        drops.addAll(split(Material.GUNPOWDER, station.gunpowder()));
        drops.addAll(split(Material.OAK_PLANKS, station.oakPlanks()));
        drops.addAll(split(Material.LAPIS_LAZULI, station.lapisLazuli()));
        drops.addAll(split(Material.SPYGLASS, station.spyglass()));
        drops.addAll(split(Material.GOLD_INGOT, station.goldIngot()));
        drops.addAll(split(Material.DIAMOND, station.diamond()));
        drops.addAll(split(Material.OAK_LOG, station.oakLog()));
        drops.addAll(split(Material.BLAZE_ROD, station.blazeRod()));
        drops.addAll(split(Material.GOLD_BLOCK, station.goldBlock()));
        drops.addAll(split(Material.IRON_BLOCK, station.ironBlock()));

        station.clearMaterials();
        visuals.remove(station);
        store.remove(station.id());

        World world = dropAt.getWorld();
        if (world != null) {
            for (ItemStack stack : drops) {
                world.dropItemNaturally(dropAt, stack);
            }
        }
    }

    private List<String> missingMaterials(Station station, StationRecipe recipe) {
        List<String> missing = new ArrayList<>();
        for (StationMaterial material : recipe.materials()) {
            int need = recipe.required(material, plugin.settings()) - station.amountOf(material);
            if (need > 0) {
                missing.add(material.displayName() + " ×" + need);
            }
        }
        return missing;
    }

    private static String resultName(StationRecipe recipe, Settings settings) {
        return switch (recipe) {
            case PISTOL -> "手枪";
            case SMG -> "冲锋枪";
            case RIFLE -> "步枪";
            case SNIPER -> "狙击枪";
            case SHOTGUN -> "霰弹枪";
            case BULLETS -> "子弹 ×" + settings.bulletYield();
        };
    }

    private static Block baseOf(Block clicked) {
        if (clicked.getType() == Material.CRAFTING_TABLE) {
            return clicked;
        }
        if (clicked.getType() == Material.OAK_PRESSURE_PLATE) {
            Block below = clicked.getRelative(BlockFace.DOWN);
            if (below.getType() == Material.CRAFTING_TABLE) {
                return below;
            }
        }
        return null;
    }

    private static List<ItemStack> split(Material material, int amount) {
        List<ItemStack> stacks = new ArrayList<>();
        int remaining = amount;
        while (remaining > 0) {
            int stackSize = Math.min(64, remaining);
            stacks.add(new ItemStack(material, stackSize));
            remaining -= stackSize;
        }
        return stacks;
    }

    /**
     * @return true 表示全部放进背包；false 表示有掉落物落在玩家脚下
     */
    private static boolean giveOrDrop(Player player, ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return true;
        }
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack);
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
        return leftovers.isEmpty();
    }

    public void refreshOpenInventory(Player player, StationGui.StationSnapshot snapshot) {
        InventoryView view = player.getOpenInventory();
        Inventory top = view.getTopInventory();
        if (top.getHolder() instanceof StationHolder holder && holder.stationId().equals(snapshot.stationId())) {
            StationGui.refresh(top, plugin, snapshot);
        }
    }

    public void closeIfOpen(Player player, String stationId) {
        InventoryView view = player.getOpenInventory();
        Inventory top = view.getTopInventory();
        if (top.getHolder() instanceof StationHolder holder && holder.stationId().equals(stationId)) {
            player.closeInventory();
        }
    }

    public void message(Player player, String text) {
        if (player == null) {
            return;
        }
        player.sendMessage(plugin.settings().prefix() + text);
    }

    public void actionBar(Player player, String text) {
        if (player == null) {
            return;
        }
        player.sendActionBar(text);
    }

    public void playButtonSound(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7F, 1.2F);
    }
}
