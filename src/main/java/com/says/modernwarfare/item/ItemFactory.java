package com.says.modernwarfare.item;

import com.says.modernwarfare.ModernWarfarePlugin;
import com.says.modernwarfare.config.Settings;
import com.says.modernwarfare.util.Text;
import com.says.modernwarfare.weapon.GunType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * 所有自定义物品都由原版物品 + PersistentDataContainer 构成，不依赖资源包。
 *
 * <p>枪械使用对应原版物品的图标；剩余子弹写入 item damage，所以客户端耐久条
 * 天然就是弹夹余量。另存一份 ammo 数据，方便在插件内部精确恢复。</p>
 */
public final class ItemFactory {

    public static final String TYPE_BULLET = "bullet";

    private final ModernWarfarePlugin plugin;
    private final NamespacedKey itemTypeKey;
    private final NamespacedKey ammoKey;
    private final NamespacedKey stationIdKey;
    private final NamespacedKey displayKindKey;

    public ItemFactory(ModernWarfarePlugin plugin) {
        this.plugin = plugin;
        this.itemTypeKey = new NamespacedKey(plugin, "item_type");
        this.ammoKey = new NamespacedKey(plugin, "ammo");
        this.stationIdKey = new NamespacedKey(plugin, "station_id");
        this.displayKindKey = new NamespacedKey(plugin, "display_kind");
    }

    public NamespacedKey itemTypeKey() {
        return itemTypeKey;
    }

    public NamespacedKey ammoKey() {
        return ammoKey;
    }

    public NamespacedKey stationIdKey() {
        return stationIdKey;
    }

    public NamespacedKey displayKindKey() {
        return displayKindKey;
    }

    public Settings settings() {
        return plugin.settings();
    }

    public ItemStack pistol() {
        return gun(GunType.PISTOL);
    }

    public ItemStack smg() {
        return gun(GunType.SMG);
    }

    public ItemStack rifle() {
        return gun(GunType.RIFLE);
    }

    public ItemStack sniper() {
        return gun(GunType.SNIPER);
    }

    public ItemStack shotgun() {
        return gun(GunType.SHOTGUN);
    }

    public ItemStack gun(GunType type) {
        if (type == null) {
            return new ItemStack(Material.AIR);
        }
        Settings settings = settings();
        int magazine = type.magazine(settings);

        ItemStack item = new ItemStack(type.material());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, type.id());
        meta.getPersistentDataContainer().set(ammoKey, PersistentDataType.INTEGER, magazine);
        meta.displayName(Text.color(type.displayName(), type.color()).decoration(TextDecoration.BOLD, true));
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        applyDurability(meta, magazine, magazine);
        meta.lore(gunLore(type, magazine, magazine));
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack bullets(int amount) {
        int stack = Math.max(1, Math.min(64, amount));
        Settings settings = settings();
        ItemStack item = new ItemStack(Material.COPPER_NUGGET, stack);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, TYPE_BULLET);
        meta.displayName(Text.color("子弹", NamedTextColor.YELLOW));
        meta.lore(Text.lore(
                Component.text("Ran的枪械 · 手枪/冲锋枪/步枪/狙击枪/霰弹枪子弹", NamedTextColor.DARK_GRAY),
                Component.text("右键枪械装填", NamedTextColor.GRAY),
                Component.text("合成台配方：" + settings.recipeCopper()
                        + " 铜锭 + " + settings.recipeGunpowder() + " 火药", NamedTextColor.DARK_GRAY),
                Text.greenYellow("一次产出 " + settings.bulletYield() + " 发")
        ));
        item.setItemMeta(meta);
        return item;
    }

    public boolean isGun(ItemStack item) {
        return gunType(item) != null;
    }

    public GunType gunType(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String value = meta.getPersistentDataContainer().get(itemTypeKey, PersistentDataType.STRING);
        return GunType.fromId(value);
    }

    public boolean isBullet(ItemStack item) {
        return hasType(item, TYPE_BULLET);
    }

    public boolean hasType(ItemStack item, String type) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        String value = meta.getPersistentDataContainer().get(itemTypeKey, PersistentDataType.STRING);
        return type.equals(value);
    }

    /**
     * 读取剩余子弹。优先读自定义数据，读不到时回退到耐久值。
     */
    public int ammo(ItemStack item) {
        GunType type = gunType(item);
        if (type == null) {
            return 0;
        }
        Settings settings = settings();
        int magazine = type.magazine(settings);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return 0;
        }

        Integer stored = meta.getPersistentDataContainer().get(ammoKey, PersistentDataType.INTEGER);
        if (stored != null) {
            return Math.max(0, Math.min(magazine, stored));
        }

        if (meta instanceof Damageable damageable) {
            int max = damageable.hasMaxDamage() && damageable.getMaxDamage() > 0
                    ? damageable.getMaxDamage()
                    : magazine;
            return Math.max(0, Math.min(magazine, max - damageable.getDamage()));
        }
        return 0;
    }

    /**
     * 写回剩余子弹，并同步耐久条、lore、最大耐久。
     */
    public ItemStack withAmmo(ItemStack source, int ammo) {
        GunType type = gunType(source);
        if (type == null) {
            return source;
        }
        Settings settings = settings();
        int magazine = type.magazine(settings);
        int clamped = Math.max(0, Math.min(magazine, ammo));

        ItemStack result = source.clone();
        ItemMeta meta = result.getItemMeta();
        if (meta == null) {
            return result;
        }
        meta.getPersistentDataContainer().set(itemTypeKey, PersistentDataType.STRING, type.id());
        meta.getPersistentDataContainer().set(ammoKey, PersistentDataType.INTEGER, clamped);
        applyDurability(meta, magazine, clamped);
        meta.lore(gunLore(type, clamped, magazine));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        result.setItemMeta(meta);
        return result;
    }

    public ItemStack simpleItem(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(name);
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private void applyDurability(ItemMeta meta, int magazine, int ammo) {
        int damage = Math.max(0, magazine - ammo);
        if (meta instanceof Damageable damageable) {
            damageable.setMaxDamage(magazine);
            damageable.setDamage(damage);
        }
    }

    private List<Component> gunLore(GunType type, int ammo, int magazine) {
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Ran的枪械 · " + type.description(), NamedTextColor.DARK_GRAY));
        lore.add(Component.text("弹药：", NamedTextColor.GRAY)
                .append(Component.text(ammo, ammo == 0 ? NamedTextColor.RED : NamedTextColor.YELLOW))
                .append(Component.text(" / " + magazine, NamedTextColor.GRAY)));
        if (type == GunType.SNIPER) {
            lore.add(Component.text("右键开镜 · 松开右键开火", NamedTextColor.GRAY));
            lore.add(Component.text("潜行 + 右键换弹", NamedTextColor.LIGHT_PURPLE));
        } else if (type.automatic()) {
            lore.add(Component.text("右键连射 · 潜行时左键连发", NamedTextColor.GRAY));
            lore.add(Component.text("潜行 + 右键换弹", NamedTextColor.AQUA));
        } else {
            lore.add(Component.text("左键射击 · 右键换弹", NamedTextColor.GRAY));
        }
        if (type == GunType.SHOTGUN) {
            lore.add(Component.text("一次射出 " + settings().shotgunPellets() + " 个弹丸",
                    NamedTextColor.GOLD));
            lore.add(Component.text("逐颗装填 " + settings().shotgunShellLoadTimeMs() / 1000.0D
                    + " 秒/颗，自动装到满", NamedTextColor.GOLD));
        }
        lore.add(Component.text("枪械无法破坏方块", NamedTextColor.DARK_GRAY));
        lore.add(Component.text((type == GunType.SHOTGUN ? "弹舱容量：" : "弹夹容量：")
                + magazine + " 发", NamedTextColor.DARK_GRAY));
        return lore;
    }
}
