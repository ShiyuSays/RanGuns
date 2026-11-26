package com.says.modernwarfare.station;

import org.bukkit.Material;

/**
 * 合成台接受的三种材料。顺序就是 GUI 与悬浮字中的显示顺序。
 */
public enum StationMaterial {

    IRON("铁锭", Material.IRON_INGOT),
    GLOWSTONE("荧石粉", Material.GLOWSTONE_DUST),
    REDSTONE("红石", Material.REDSTONE),
    COPPER("铜锭", Material.COPPER_INGOT),
    GUNPOWDER("火药", Material.GUNPOWDER),
    OAK_PLANKS("橡木木板", Material.OAK_PLANKS),
    LAPIS_LAZULI("青金石", Material.LAPIS_LAZULI),
    SPYGLASS("望远镜", Material.SPYGLASS),
    GOLD_INGOT("金锭", Material.GOLD_INGOT),
    DIAMOND("钻石", Material.DIAMOND),
    OAK_LOG("橡木原木", Material.OAK_LOG),
    BLAZE_ROD("烈焰棒", Material.BLAZE_ROD),
    GOLD_BLOCK("金块", Material.GOLD_BLOCK),
    IRON_BLOCK("铁块", Material.IRON_BLOCK);

    private final String displayName;
    private final Material material;

    StationMaterial(String displayName, Material material) {
        this.displayName = displayName;
        this.material = material;
    }

    public String displayName() {
        return displayName;
    }

    public Material material() {
        return material;
    }

    public static StationMaterial fromMaterial(Material material) {
        for (StationMaterial value : values()) {
            if (value.material == material) {
                return value;
            }
        }
        return null;
    }
}
