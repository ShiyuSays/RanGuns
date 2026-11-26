package com.says.modernwarfare.station;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.item.ItemFactory;
import com.says.modernwarfare.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * 54 格大箱子界面。上方六张配方卡选择手枪/冲锋枪/步枪/狙击枪/霰弹枪/子弹，中间的图标显示
 * 当前配方的材料进度，右下角红羊毛退还、绿羊毛合成。
 */
public final class StationGui {

    public static final int PISTOL_SLOT = 0;
    public static final int SMG_SLOT = 2;
    public static final int RIFLE_SLOT = 4;
    public static final int SNIPER_SLOT = 5;
    public static final int SHOTGUN_SLOT = 6;
    public static final int BULLET_SLOT = 8;
    public static final int RED_SLOT = 48;
    public static final int GREEN_SLOT = 50;

    private static final int SIZE = 54;
    private static final int MATERIAL_CENTER_SLOT = 22;

    private StationGui() {
    }

    public static Inventory create(ModernWarfarePlugin plugin, StationSnapshot snapshot) {
        StationHolder holder = new StationHolder(snapshot.stationId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE, Component.text("枪械合成台"));
        holder.inventory(inventory);
        fill(inventory, plugin, snapshot);
        return inventory;
    }

    public static void fill(Inventory inventory, ModernWarfarePlugin plugin, StationSnapshot snapshot) {
        ItemFactory items = plugin.items();
        Settings settings = plugin.settings();
        inventory.clear();

        ItemStack filler = filler();
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler);
        }

        inventory.setItem(PISTOL_SLOT, recipeCard(
                Material.IRON_HORSE_ARMOR,
                Text.colored("手枪", NamedTextColor.RED, true),
                settings,
                StationRecipe.PISTOL,
                snapshot.selectedRecipe()
        ));
        inventory.setItem(SMG_SLOT, recipeCard(
                Material.WOLF_ARMOR,
                Text.colored("冲锋枪", NamedTextColor.AQUA, true),
                settings,
                StationRecipe.SMG,
                snapshot.selectedRecipe()
        ));
        inventory.setItem(RIFLE_SLOT, recipeCard(
                Material.CARROT_ON_A_STICK,
                Text.colored("步枪", NamedTextColor.GREEN, true),
                settings,
                StationRecipe.RIFLE,
                snapshot.selectedRecipe()
        ));
        inventory.setItem(SNIPER_SLOT, recipeCard(
                Material.FISHING_ROD,
                Text.colored("狙击枪", NamedTextColor.DARK_PURPLE, true),
                settings,
                StationRecipe.SNIPER,
                snapshot.selectedRecipe()
        ));
        inventory.setItem(SHOTGUN_SLOT, recipeCard(
                Material.STONE_HOE,
                Text.colored("霰弹枪", NamedTextColor.GOLD, true),
                settings,
                StationRecipe.SHOTGUN,
                snapshot.selectedRecipe()
        ));
        inventory.setItem(BULLET_SLOT, recipeCard(
                Material.COPPER_NUGGET,
                Text.colored("子弹 ×" + settings.bulletYield(), NamedTextColor.YELLOW, true),
                settings,
                StationRecipe.BULLETS,
                snapshot.selectedRecipe()
        ));

        StationRecipe selected = snapshot.selectedRecipe();
        if (selected != null) {
            List<StationMaterial> materials = selected.materials();
            int start = MATERIAL_CENTER_SLOT - (materials.size() / 2);
            for (int index = 0; index < materials.size(); index++) {
                StationMaterial material = materials.get(index);
                inventory.setItem(start + index, materialIcon(
                        material,
                        snapshot.amount(material),
                        selected.required(material, settings)
                ));
            }
        }

        inventory.setItem(31, items.simpleItem(
                Material.BOOK,
                Text.colored("操作说明", NamedTextColor.AQUA, true),
                Text.lore(
                        Component.text("1. 左键上方配方卡选择配方", NamedTextColor.GRAY),
                        Component.text("2. 手持材料左键点击合成台提交", NamedTextColor.GRAY),
                        Component.text("3. 左键绿色羊毛“合成”", NamedTextColor.GRAY),
                        Component.text("4. 成品会自动放入背包", NamedTextColor.GRAY)
                )
        ));

        inventory.setItem(RED_SLOT, button(
                Material.RED_WOOL,
                Text.colored("退还材料", NamedTextColor.RED, true),
                "左键点击退还全部已提交材料",
                "所有配方的材料会一起退还"
        ));

        boolean ready = selected != null && snapshot.ready(selected, settings);
        inventory.setItem(GREEN_SLOT, button(
                Material.GREEN_WOOL,
                Text.colored("合成", NamedTextColor.GREEN, true),
                selected == null ? "请先在上方配方卡中选择" : "左键合成" + selected.displayName(),
                selected == null ? "选择配方后才能合成"
                        : ready ? "材料已齐，成品自动放入背包" : "材料不足，继续提交材料"
        ));
    }

    public static void refresh(Inventory inventory, ModernWarfarePlugin plugin, StationSnapshot snapshot) {
        if (inventory == null) {
            return;
        }
        fill(inventory, plugin, snapshot);
    }

    private static ItemStack recipeCard(Material material, Component name, Settings settings,
                                        StationRecipe recipe, StationRecipe selected) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            List<Component> lore = new ArrayList<>();
            lore.add(Text.greenYellow("产出：" + outputName(recipe, settings)));
            lore.add(Component.empty());
            for (StationMaterial mat : recipe.materials()) {
                lore.add(Text.color(mat.displayName() + " ×" + recipe.required(mat, settings), NamedTextColor.GRAY));
            }
            lore.add(Component.empty());
            lore.add(Text.color(recipe == selected ? "当前选中" : "左键选择此配方",
                    recipe == selected ? NamedTextColor.GREEN : NamedTextColor.YELLOW));
            meta.lore(lore);
            meta.setEnchantmentGlintOverride(recipe == selected);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack materialIcon(StationMaterial material, int current, int required) {
        ItemStack item = new ItemStack(material.material());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.color(material.displayName(), NamedTextColor.WHITE)
                    .decoration(TextDecoration.BOLD, true));
            meta.lore(List.of(
                    Text.countLine("已提交", current, required, NamedTextColor.GRAY),
                    Component.text(current >= required ? "已满足" : "还差 " + (required - current) + " 个",
                            current >= required ? NamedTextColor.GREEN : NamedTextColor.YELLOW),
                    Component.text("手持该材料左键点击合成台提交", NamedTextColor.DARK_GRAY)
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack button(Material material, Component name, String... loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            List<Component> lore = new ArrayList<>();
            for (String line : loreLines) {
                lore.add(Text.color(line, NamedTextColor.GRAY));
            }
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack filler() {
        ItemStack item = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String outputName(StationRecipe recipe, Settings settings) {
        return switch (recipe) {
            case PISTOL -> "手枪 ×1";
            case SMG -> "冲锋枪 ×1";
            case RIFLE -> "步枪 ×1";
            case SNIPER -> "狙击枪 ×1";
            case SHOTGUN -> "霰弹枪 ×1";
            case BULLETS -> "子弹 ×" + settings.bulletYield();
        };
    }

    /**
     * GUI 渲染所需的只读快照。所有字段在玩家点击/合成台区域线程生成。
     */
    public record StationSnapshot(
            String stationId,
            int iron,
            int glowstone,
            int redstone,
            int copper,
            int gunpowder,
            int oakPlanks,
            int lapisLazuli,
            int spyglass,
            int goldIngot,
            int diamond,
            int oakLog,
            int blazeRod,
            int goldBlock,
            int ironBlock,
            StationRecipe selectedRecipe
    ) {
        public int amount(StationMaterial material) {
            return switch (material) {
                case IRON -> iron;
                case GLOWSTONE -> glowstone;
                case REDSTONE -> redstone;
                case COPPER -> copper;
                case GUNPOWDER -> gunpowder;
                case OAK_PLANKS -> oakPlanks;
                case LAPIS_LAZULI -> lapisLazuli;
                case SPYGLASS -> spyglass;
                case GOLD_INGOT -> goldIngot;
                case DIAMOND -> diamond;
                case OAK_LOG -> oakLog;
                case BLAZE_ROD -> blazeRod;
                case GOLD_BLOCK -> goldBlock;
                case IRON_BLOCK -> ironBlock;
            };
        }

        public int required(StationMaterial material, Settings settings) {
            return selectedRecipe == null ? 0 : selectedRecipe.required(material, settings);
        }

        public boolean ready(StationRecipe recipe, Settings settings) {
            if (recipe == null) {
                return false;
            }
            for (StationMaterial material : recipe.materials()) {
                if (amount(material) < recipe.required(material, settings)) {
                    return false;
                }
            }
            return true;
        }
    }
}
