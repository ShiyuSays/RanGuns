package com.says.modernwarfare.config;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * 插件运行参数。所有值都在读取时夹到安全范围，避免配置写错把服务器弄崩。
 */
public final class Settings {


    private final int magazineSize;
    private final double damage;
    private final double range;
    private final double pistolArmorPenetrationChance;
    private final double pistolRecoil;
    private final long fireCooldownMs;
    private final long reloadTimeMs;
    private final int smgMagazineSize;
    private final double smgDamage;
    private final double smgRange;
    private final double smgArmorPenetrationChance;
    private final double smgRecoil;
    private final int smgFireRateRpm;
    private final long smgReloadTimeMs;
    private final int rifleMagazineSize;
    private final double rifleDamage;
    private final double rifleRange;
    private final double rifleArmorPenetrationChance;
    private final double rifleRecoil;
    private final int rifleFireRateRpm;
    private final long rifleReloadTimeMs;
    private final int sniperMagazineSize;
    private final double sniperDamage;
    private final double sniperRange;
    private final double sniperArmorPenetrationChance;
    private final double sniperRecoil;
    private final long sniperFireCooldownMs;
    private final long sniperReloadTimeMs;
    private final int shotgunMagazineSize;
    private final double shotgunDamage;
    private final double shotgunRange;
    private final double shotgunArmorPenetrationChance;
    private final double shotgunRecoil;
    private final int shotgunPellets;
    private final double shotgunSpread;
    private final long shotgunFireCooldownMs;
    private final long shotgunShellLoadTimeMs;
    private final int bulletYield;
    private final int recipeIron;
    private final int recipeGlowstone;
    private final int recipeRedstone;
    private final int recipeCopper;
    private final int recipeGunpowder;
    private final int smgRecipeIron;
    private final int smgRecipeOak;
    private final int smgRecipeGlowstone;
    private final int smgRecipeRedstone;
    private final int smgRecipeLapis;
    private final int rifleRecipeIronBlock;
    private final int rifleRecipeIron;
    private final int rifleRecipeOakLog;
    private final int rifleRecipeLapis;
    private final int rifleRecipeRedstone;
    private final int sniperRecipeIron;
    private final int sniperRecipeOak;
    private final int sniperRecipeSpyglass;
    private final int sniperRecipeRedstone;
    private final int sniperRecipeGold;
    private final int sniperRecipeDiamond;
    private final int shotgunRecipeIron;
    private final int shotgunRecipeOakLog;
    private final int shotgunRecipeBlazeRod;
    private final int shotgunRecipeGoldBlock;
    private final String hologramTitle;
    private final boolean protectStations;
    private final String prefix;

    private Settings(FileConfiguration config) {

        this.magazineSize = clamp(config.getInt("pistol.magazine-size", 8), 1, 64);
        this.damage = clamp(config.getDouble("pistol.damage", 6.0D), 0.5D, 40.0D);
        this.range = clamp(config.getDouble("pistol.range", 16.0D), 4.0D, 128.0D);
        this.pistolArmorPenetrationChance = clamp(config.getDouble("pistol.armor-penetration-chance", 0.4D), 0.0D, 1.0D);
        this.pistolRecoil = clamp(config.getDouble("pistol.recoil", 0.04D), 0.0D, 5.0D);
        this.fireCooldownMs = clamp(config.getLong("pistol.fire-cooldown-ms", 250L), 0L, 10_000L);
        this.reloadTimeMs = clamp(config.getLong("pistol.reload-time-ms", 1500L), 0L, 10_000L);
        this.smgMagazineSize = clamp(config.getInt("smg.magazine-size", 40), 1, 128);
        this.smgDamage = clamp(config.getDouble("smg.damage", 7.0D), 0.5D, 40.0D);
        this.smgRange = clamp(config.getDouble("smg.range", 16.0D), 4.0D, 128.0D);
        this.smgArmorPenetrationChance = clamp(config.getDouble("smg.armor-penetration-chance", 0.4D), 0.0D, 1.0D);
        this.smgRecoil = clamp(config.getDouble("smg.recoil", 0.04D), 0.0D, 5.0D);
        this.smgFireRateRpm = clamp(config.getInt("smg.fire-rate-rpm", 800), 30, 6000);
        this.smgReloadTimeMs = clamp(config.getLong("smg.reload-time-ms", 2000L), 0L, 10_000L);
        this.rifleMagazineSize = clamp(config.getInt("rifle.magazine-size", 30), 1, 128);
        this.rifleDamage = clamp(config.getDouble("rifle.damage", 10.0D), 0.5D, 40.0D);
        this.rifleRange = clamp(config.getDouble("rifle.range", 28.0D), 4.0D, 128.0D);
        this.rifleArmorPenetrationChance = clamp(config.getDouble("rifle.armor-penetration-chance", 0.5D), 0.0D, 1.0D);
        this.rifleRecoil = clamp(config.getDouble("rifle.recoil", 0.06D), 0.0D, 5.0D);
        this.rifleFireRateRpm = clamp(config.getInt("rifle.fire-rate-rpm", 600), 30, 6000);
        this.rifleReloadTimeMs = clamp(config.getLong("rifle.reload-time-ms", 2500L), 0L, 20_000L);
        this.sniperMagazineSize = clamp(config.getInt("sniper.magazine-size", 5), 1, 16);
        this.sniperDamage = clamp(config.getDouble("sniper.damage", 24.0D), 0.5D, 100.0D);
        this.sniperRange = clamp(config.getDouble("sniper.range", 64.0D), 8.0D, 256.0D);
        this.sniperArmorPenetrationChance = clamp(config.getDouble("sniper.armor-penetration-chance", 0.8D), 0.0D, 1.0D);
        this.sniperRecoil = clamp(config.getDouble("sniper.recoil", 0.08D), 0.0D, 5.0D);
        this.sniperFireCooldownMs = clamp(config.getLong("sniper.fire-cooldown-ms", 1200L), 0L, 20_000L);
        this.sniperReloadTimeMs = clamp(config.getLong("sniper.reload-time-ms", 3000L), 0L, 20_000L);
        this.shotgunMagazineSize = clamp(config.getInt("shotgun.magazine-size", 7), 1, 32);
        this.shotgunDamage = clamp(config.getDouble("shotgun.damage", 4.0D), 0.5D, 40.0D);
        this.shotgunRange = clamp(config.getDouble("shotgun.range", 10.0D), 2.0D, 128.0D);
        this.shotgunArmorPenetrationChance = clamp(config.getDouble("shotgun.armor-penetration-chance", 0.3D), 0.0D, 1.0D);
        this.shotgunRecoil = clamp(config.getDouble("shotgun.recoil", 0.1D), 0.0D, 5.0D);
        this.shotgunPellets = clamp(config.getInt("shotgun.pellets", 8), 1, 32);
        this.shotgunSpread = clamp(config.getDouble("shotgun.spread", 0.12D), 0.0D, 1.0D);
        this.shotgunFireCooldownMs = clamp(config.getLong("shotgun.fire-cooldown-ms", 1000L), 0L, 20_000L);
        this.shotgunShellLoadTimeMs = clamp(config.getLong("shotgun.shell-load-time-ms", 700L), 50L, 10_000L);
        this.bulletYield = clamp(config.getInt("bullet.output", 30), 1, 64);
        this.recipeIron = clamp(config.getInt("recipe.iron-ingots", 16), 1, 576);
        this.recipeGlowstone = clamp(config.getInt("recipe.glowstone-dust", 2), 1, 576);
        this.recipeRedstone = clamp(config.getInt("recipe.redstone", 3), 1, 576);
        this.recipeCopper = clamp(config.getInt("bullet.recipe.copper-ingots", 20), 1, 576);
        this.recipeGunpowder = clamp(config.getInt("bullet.recipe.gunpowder", 20), 1, 576);
        this.smgRecipeIron = clamp(config.getInt("smg.recipe.iron-ingots", 22), 1, 576);
        this.smgRecipeOak = clamp(config.getInt("smg.recipe.oak-planks", 4), 1, 576);
        this.smgRecipeGlowstone = clamp(config.getInt("smg.recipe.glowstone-dust", 2), 1, 576);
        this.smgRecipeRedstone = clamp(config.getInt("smg.recipe.redstone", 3), 1, 576);
        this.smgRecipeLapis = clamp(config.getInt("smg.recipe.lapis-lazuli", 2), 1, 576);
        this.rifleRecipeIronBlock = clamp(config.getInt("rifle.recipe.iron-blocks", 2), 1, 576);
        this.rifleRecipeIron = clamp(config.getInt("rifle.recipe.iron-ingots", 13), 1, 576);
        this.rifleRecipeOakLog = clamp(config.getInt("rifle.recipe.oak-logs", 3), 1, 576);
        this.rifleRecipeLapis = clamp(config.getInt("rifle.recipe.lapis-lazuli", 3), 1, 576);
        this.rifleRecipeRedstone = clamp(config.getInt("rifle.recipe.redstone", 4), 1, 576);
        this.sniperRecipeIron = clamp(config.getInt("sniper.recipe.iron-ingots", 40), 1, 576);
        this.sniperRecipeOak = clamp(config.getInt("sniper.recipe.oak-planks", 10), 1, 576);
        this.sniperRecipeSpyglass = clamp(config.getInt("sniper.recipe.spyglass", 1), 1, 576);
        this.sniperRecipeRedstone = clamp(config.getInt("sniper.recipe.redstone", 3), 1, 576);
        this.sniperRecipeGold = clamp(config.getInt("sniper.recipe.gold-ingots", 2), 1, 576);
        this.sniperRecipeDiamond = clamp(config.getInt("sniper.recipe.diamond", 1), 1, 576);
        this.shotgunRecipeIron = clamp(config.getInt("shotgun.recipe.iron-ingots", 20), 1, 576);
        this.shotgunRecipeOakLog = clamp(config.getInt("shotgun.recipe.oak-logs", 6), 1, 576);
        this.shotgunRecipeBlazeRod = clamp(config.getInt("shotgun.recipe.blaze-rod", 1), 1, 576);
        this.shotgunRecipeGoldBlock = clamp(config.getInt("shotgun.recipe.gold-block", 1), 1, 576);
        String title = config.getString("station.hologram-title", "枪械合成台");
        this.hologramTitle = title == null || title.isBlank() ? "枪械合成台" : title;
        this.protectStations = config.getBoolean("station.protect", true);
        String configuredPrefix = config.getString("messages.prefix", "§8[§6Ran的枪械§8] §r");
        this.prefix = configuredPrefix == null ? "§8[§6Ran的枪械§8] §r" : configuredPrefix;
    }

    public static Settings load(FileConfiguration config) {
        return new Settings(config);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }



    public int magazineSize() {
        return magazineSize;
    }

    public double damage() {
        return damage;
    }

    public double pistolArmorPenetrationChance() {
        return pistolArmorPenetrationChance;
    }

    public double pistolRecoil() {
        return pistolRecoil;
    }

    public double range() {
        return range;
    }

    public long fireCooldownMs() {
        return fireCooldownMs;
    }

    public long reloadTimeMs() {
        return reloadTimeMs;
    }

    public int smgMagazineSize() {
        return smgMagazineSize;
    }

    public double smgDamage() {
        return smgDamage;
    }

    public double smgArmorPenetrationChance() {
        return smgArmorPenetrationChance;
    }

    public double smgRecoil() {
        return smgRecoil;
    }

    public double smgRange() {
        return smgRange;
    }

    public int smgFireRateRpm() {
        return smgFireRateRpm;
    }

    public long smgReloadTimeMs() {
        return smgReloadTimeMs;
    }

    public int rifleMagazineSize() {
        return rifleMagazineSize;
    }

    public double rifleDamage() {
        return rifleDamage;
    }

    public double rifleArmorPenetrationChance() {
        return rifleArmorPenetrationChance;
    }

    public double rifleRecoil() {
        return rifleRecoil;
    }

    public double rifleRange() {
        return rifleRange;
    }

    public int rifleFireRateRpm() {
        return rifleFireRateRpm;
    }

    public long rifleReloadTimeMs() {
        return rifleReloadTimeMs;
    }

    public int sniperMagazineSize() {
        return sniperMagazineSize;
    }

    public double sniperDamage() {
        return sniperDamage;
    }

    public double sniperArmorPenetrationChance() {
        return sniperArmorPenetrationChance;
    }

    public double sniperRecoil() {
        return sniperRecoil;
    }

    public double sniperRange() {
        return sniperRange;
    }

    public long sniperFireCooldownMs() {
        return sniperFireCooldownMs;
    }

    public long sniperReloadTimeMs() {
        return sniperReloadTimeMs;
    }

    public int shotgunMagazineSize() {
        return shotgunMagazineSize;
    }

    public double shotgunDamage() {
        return shotgunDamage;
    }

    public double shotgunArmorPenetrationChance() {
        return shotgunArmorPenetrationChance;
    }

    public double shotgunRecoil() {
        return shotgunRecoil;
    }

    public double shotgunRange() {
        return shotgunRange;
    }

    public int shotgunPellets() {
        return shotgunPellets;
    }

    public double shotgunSpread() {
        return shotgunSpread;
    }

    public long shotgunFireCooldownMs() {
        return shotgunFireCooldownMs;
    }

    public long shotgunShellLoadTimeMs() {
        return shotgunShellLoadTimeMs;
    }

    public int bulletYield() {
        return bulletYield;
    }

    public int recipeIron() {
        return recipeIron;
    }

    public int recipeGlowstone() {
        return recipeGlowstone;
    }

    public int recipeRedstone() {
        return recipeRedstone;
    }

    public int recipeCopper() {
        return recipeCopper;
    }

    public int recipeGunpowder() {
        return recipeGunpowder;
    }

    public int smgRecipeIron() {
        return smgRecipeIron;
    }

    public int smgRecipeOak() {
        return smgRecipeOak;
    }

    public int smgRecipeGlowstone() {
        return smgRecipeGlowstone;
    }

    public int smgRecipeRedstone() {
        return smgRecipeRedstone;
    }

    public int smgRecipeLapis() {
        return smgRecipeLapis;
    }

    public int rifleRecipeIronBlock() {
        return rifleRecipeIronBlock;
    }

    public int rifleRecipeIron() {
        return rifleRecipeIron;
    }

    public int rifleRecipeOakLog() {
        return rifleRecipeOakLog;
    }

    public int rifleRecipeLapis() {
        return rifleRecipeLapis;
    }

    public int rifleRecipeRedstone() {
        return rifleRecipeRedstone;
    }

    public int sniperRecipeIron() {
        return sniperRecipeIron;
    }

    public int sniperRecipeOak() {
        return sniperRecipeOak;
    }

    public int sniperRecipeSpyglass() {
        return sniperRecipeSpyglass;
    }

    public int sniperRecipeRedstone() {
        return sniperRecipeRedstone;
    }

    public int sniperRecipeGold() {
        return sniperRecipeGold;
    }

    public int sniperRecipeDiamond() {
        return sniperRecipeDiamond;
    }

    public int shotgunRecipeIron() {
        return shotgunRecipeIron;
    }

    public int shotgunRecipeOakLog() {
        return shotgunRecipeOakLog;
    }

    public int shotgunRecipeBlazeRod() {
        return shotgunRecipeBlazeRod;
    }

    public int shotgunRecipeGoldBlock() {
        return shotgunRecipeGoldBlock;
    }

    public String hologramTitle() {
        return hologramTitle;
    }

    public boolean protectStations() {
        return protectStations;
    }

    public String prefix() {
        return prefix;
    }
}
