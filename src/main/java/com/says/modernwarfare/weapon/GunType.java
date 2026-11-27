package com.says.modernwarfare.weapon;

import com.says.modernwarfare.config.Settings;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/**
 * 枪械类型。每种枪有自己的图标、弹夹、伤害、射程、射速与换弹时间。
 */
public enum GunType {

    PISTOL("pistol", "手枪", "半自动手枪", Material.IRON_HORSE_ARMOR, NamedTextColor.RED),
    SMG("smg", "冲锋枪", "冲锋枪", Material.WOLF_ARMOR, NamedTextColor.AQUA),
    RIFLE("rifle", "步枪", "全自动步枪 · 600 发/分", Material.CARROT_ON_A_STICK, NamedTextColor.GREEN),
    SNIPER("sniper", "狙击枪", "栓动狙击枪 · 潜行开镜", Material.FISHING_ROD, NamedTextColor.DARK_PURPLE),
    SHOTGUN("shotgun", "霰弹枪", "泵动霰弹枪 · 8 弹丸散布", Material.STONE_HOE, NamedTextColor.GOLD);

    private final String id;
    private final String displayName;
    private final String description;
    private final Material material;
    private final NamedTextColor color;

    GunType(String id, String displayName, String description, Material material, NamedTextColor color) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.material = material;
        this.color = color;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public Material material() {
        return material;
    }

    public NamedTextColor color() {
        return color;
    }

    public boolean automatic() {
        return this == SMG || this == RIFLE;
    }

    /**
     * 触发护甲穿透的概率。霰弹枪会对每颗弹丸分别判定。
     */
    public double armorPenetrationChance(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.pistolArmorPenetrationChance();
            case SMG -> settings.smgArmorPenetrationChance();
            case RIFLE -> settings.rifleArmorPenetrationChance();
            case SNIPER -> settings.sniperArmorPenetrationChance();
            case SHOTGUN -> settings.shotgunArmorPenetrationChance();
        };
    }

    /**
     * 每发向视角后方施加的推力。霰弹枪每次扣扳机只结算一次。
     */
    public double recoil(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.pistolRecoil();
            case SMG -> settings.smgRecoil();
            case RIFLE -> settings.rifleRecoil();
            case SNIPER -> settings.sniperRecoil();
            case SHOTGUN -> settings.shotgunRecoil();
        };
    }

    public int magazine(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.magazineSize();
            case SMG -> settings.smgMagazineSize();
            case RIFLE -> settings.rifleMagazineSize();
            case SNIPER -> settings.sniperMagazineSize();
            case SHOTGUN -> settings.shotgunMagazineSize();
        };
    }

    public double damage(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.damage();
            case SMG -> settings.smgDamage();
            case RIFLE -> settings.rifleDamage();
            case SNIPER -> settings.sniperDamage();
            case SHOTGUN -> settings.shotgunDamage();
        };
    }

    public double range(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.range();
            case SMG -> settings.smgRange();
            case RIFLE -> settings.rifleRange();
            case SNIPER -> settings.sniperRange();
            case SHOTGUN -> settings.shotgunRange();
        };
    }

    /**
     * 两发之间的间隔。冲锋枪按 800 发/分钟换算，约 75 毫秒一发；
     * 狙击枪使用单独的栓动间隔。
     */
    public long fireIntervalMs(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.fireCooldownMs();
            case SMG -> Math.max(1L, 60_000L / Math.max(1, settings.smgFireRateRpm()));
            case RIFLE -> Math.max(1L, 60_000L / Math.max(1, settings.rifleFireRateRpm()));
            case SNIPER -> settings.sniperFireCooldownMs();
            case SHOTGUN -> settings.shotgunFireCooldownMs();
        };
    }

    public long reloadTimeMs(Settings settings) {
        return switch (this) {
            case PISTOL -> settings.reloadTimeMs();
            case SMG -> settings.smgReloadTimeMs();
            case RIFLE -> settings.rifleReloadTimeMs();
            case SNIPER -> settings.sniperReloadTimeMs();
            case SHOTGUN -> settings.shotgunShellLoadTimeMs();
        };
    }

    public static GunType fromId(String id) {
        for (GunType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }
}
