package com.says.modernwarfare.station;

import com.says.modernwarfare.config.Settings;
import org.bukkit.Material;

import java.util.List;
import java.util.Locale;

/**
 * 枪械合成台支持的配方。配方选择是每个玩家独立的，材料池由整台合成台共享。
 */
public enum StationRecipe {

    PISTOL("手枪", Material.IRON_HORSE_ARMOR, List.of(
            StationMaterial.IRON,
            StationMaterial.GLOWSTONE,
            StationMaterial.REDSTONE
    )),
    SMG("冲锋枪", Material.WOLF_ARMOR, List.of(
            StationMaterial.IRON,
            StationMaterial.OAK_PLANKS,
            StationMaterial.GLOWSTONE,
            StationMaterial.REDSTONE,
            StationMaterial.LAPIS_LAZULI
    )),
    SNIPER("狙击枪", Material.FISHING_ROD, List.of(
            StationMaterial.IRON,
            StationMaterial.OAK_PLANKS,
            StationMaterial.SPYGLASS,
            StationMaterial.REDSTONE,
            StationMaterial.GOLD_INGOT,
            StationMaterial.DIAMOND
    )),
    SHOTGUN("霰弹枪", Material.STONE_HOE, List.of(
            StationMaterial.IRON,
            StationMaterial.OAK_LOG,
            StationMaterial.BLAZE_ROD,
            StationMaterial.GOLD_BLOCK
    )),
    RIFLE("步枪", Material.CARROT_ON_A_STICK, List.of(
            StationMaterial.IRON_BLOCK,
            StationMaterial.IRON,
            StationMaterial.OAK_LOG,
            StationMaterial.LAPIS_LAZULI,
            StationMaterial.REDSTONE
    )),
    BULLETS("子弹", Material.COPPER_NUGGET, List.of(
            StationMaterial.COPPER,
            StationMaterial.GUNPOWDER
    ));

    private final String displayName;
    private final Material icon;
    private final List<StationMaterial> materials;

    StationRecipe(String displayName, Material icon, List<StationMaterial> materials) {
        this.displayName = displayName;
        this.icon = icon;
        this.materials = materials;
    }

    public String displayName() {
        return displayName;
    }

    public Material icon() {
        return icon;
    }

    public List<StationMaterial> materials() {
        return materials;
    }

    /**
     * 该配方对某种材料的需求量。没被该配方使用的材料返回 0。
     */
    public int required(StationMaterial material, Settings settings) {
        return switch (this) {
            case PISTOL -> switch (material) {
                case IRON -> settings.recipeIron();
                case GLOWSTONE -> settings.recipeGlowstone();
                case REDSTONE -> settings.recipeRedstone();
                default -> 0;
            };
            case SMG -> switch (material) {
                case IRON -> settings.smgRecipeIron();
                case OAK_PLANKS -> settings.smgRecipeOak();
                case GLOWSTONE -> settings.smgRecipeGlowstone();
                case REDSTONE -> settings.smgRecipeRedstone();
                case LAPIS_LAZULI -> settings.smgRecipeLapis();
                default -> 0;
            };
            case SNIPER -> switch (material) {
                case IRON -> settings.sniperRecipeIron();
                case OAK_PLANKS -> settings.sniperRecipeOak();
                case SPYGLASS -> settings.sniperRecipeSpyglass();
                case REDSTONE -> settings.sniperRecipeRedstone();
                case GOLD_INGOT -> settings.sniperRecipeGold();
                case DIAMOND -> settings.sniperRecipeDiamond();
                default -> 0;
            };
            case SHOTGUN -> switch (material) {
                case IRON -> settings.shotgunRecipeIron();
                case OAK_LOG -> settings.shotgunRecipeOakLog();
                case BLAZE_ROD -> settings.shotgunRecipeBlazeRod();
                case GOLD_BLOCK -> settings.shotgunRecipeGoldBlock();
                default -> 0;
            };
            case RIFLE -> switch (material) {
                case IRON_BLOCK -> settings.rifleRecipeIronBlock();
                case IRON -> settings.rifleRecipeIron();
                case OAK_LOG -> settings.rifleRecipeOakLog();
                case LAPIS_LAZULI -> settings.rifleRecipeLapis();
                case REDSTONE -> settings.rifleRecipeRedstone();
                default -> 0;
            };
            case BULLETS -> switch (material) {
                case COPPER -> settings.recipeCopper();
                case GUNPOWDER -> settings.recipeGunpowder();
                default -> 0;
            };
        };
    }

    public static StationRecipe fromKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
