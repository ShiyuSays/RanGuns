package com.says.modernwarfare.station;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

/**
 * 一台枪械合成台。以合成台方块（工作台）的坐标作为唯一身份。
 *
 * <p>两种配方共用一个材料池，材料数量可能被跨区域线程读取，字段使用 volatile。
 * 真正的写操作统一在合成台所属区域线程执行。</p>
 */
public final class Station {

    private final String id;
    private final UUID worldId;
    private final int x;
    private final int y;
    private final int z;

    private volatile int iron;
    private volatile int glowstone;
    private volatile int redstone;
    private volatile int copper;
    private volatile int gunpowder;
    private volatile int oakPlanks;
    private volatile int lapisLazuli;
    private volatile int spyglass;
    private volatile int goldIngot;
    private volatile int diamond;
    private volatile int oakLog;
    private volatile int blazeRod;
    private volatile int goldBlock;
    private volatile int ironBlock;
    private volatile StationRecipe selectedRecipe;

    public Station(UUID worldId, int x, int y, int z,
                   int iron, int glowstone, int redstone, int copper, int gunpowder,
                   int oakPlanks, int lapisLazuli,
                   int spyglass, int goldIngot, int diamond,
                   int oakLog, int blazeRod, int goldBlock, int ironBlock) {
        this.worldId = worldId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.iron = Math.max(0, iron);
        this.glowstone = Math.max(0, glowstone);
        this.redstone = Math.max(0, redstone);
        this.copper = Math.max(0, copper);
        this.gunpowder = Math.max(0, gunpowder);
        this.oakPlanks = Math.max(0, oakPlanks);
        this.lapisLazuli = Math.max(0, lapisLazuli);
        this.spyglass = Math.max(0, spyglass);
        this.goldIngot = Math.max(0, goldIngot);
        this.diamond = Math.max(0, diamond);
        this.oakLog = Math.max(0, oakLog);
        this.blazeRod = Math.max(0, blazeRod);
        this.goldBlock = Math.max(0, goldBlock);
        this.ironBlock = Math.max(0, ironBlock);
        this.id = idOf(worldId, x, y, z);
    }

    public static String idOf(UUID worldId, int x, int y, int z) {
        return worldId + "_" + x + "_" + y + "_" + z;
    }

    public String id() {
        return id;
    }

    public UUID worldId() {
        return worldId;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public World world() {
        return Bukkit.getWorld(worldId);
    }

    public Location baseLocation() {
        World world = world();
        return world == null ? null : new Location(world, x, y, z);
    }

    public Location centerLocation() {
        World world = world();
        return world == null ? null : new Location(world, x + 0.5D, y, z + 0.5D);
    }

    public int iron() {
        return iron;
    }

    public void iron(int value) {
        this.iron = Math.max(0, value);
    }

    public int glowstone() {
        return glowstone;
    }

    public void glowstone(int value) {
        this.glowstone = Math.max(0, value);
    }

    public int redstone() {
        return redstone;
    }

    public void redstone(int value) {
        this.redstone = Math.max(0, value);
    }

    public int copper() {
        return copper;
    }

    public void copper(int value) {
        this.copper = Math.max(0, value);
    }

    public int gunpowder() {
        return gunpowder;
    }

    public void gunpowder(int value) {
        this.gunpowder = Math.max(0, value);
    }

    public int oakPlanks() {
        return oakPlanks;
    }

    public void oakPlanks(int value) {
        this.oakPlanks = Math.max(0, value);
    }

    public int lapisLazuli() {
        return lapisLazuli;
    }

    public void lapisLazuli(int value) {
        this.lapisLazuli = Math.max(0, value);
    }

    public int spyglass() {
        return spyglass;
    }

    public void spyglass(int value) {
        this.spyglass = Math.max(0, value);
    }

    public int goldIngot() {
        return goldIngot;
    }

    public void goldIngot(int value) {
        this.goldIngot = Math.max(0, value);
    }

    public int diamond() {
        return diamond;
    }

    public void diamond(int value) {
        this.diamond = Math.max(0, value);
    }

    public int oakLog() {
        return oakLog;
    }

    public void oakLog(int value) {
        this.oakLog = Math.max(0, value);
    }

    public int blazeRod() {
        return blazeRod;
    }

    public void blazeRod(int value) {
        this.blazeRod = Math.max(0, value);
    }

    public int goldBlock() {
        return goldBlock;
    }

    public void goldBlock(int value) {
        this.goldBlock = Math.max(0, value);
    }

    public int ironBlock() {
        return ironBlock;
    }

    public void ironBlock(int value) {
        this.ironBlock = Math.max(0, value);
    }

    public int amountOf(StationMaterial material) {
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

    public void add(StationMaterial material, int amount) {
        switch (material) {
            case IRON -> iron += amount;
            case GLOWSTONE -> glowstone += amount;
            case REDSTONE -> redstone += amount;
            case COPPER -> copper += amount;
            case GUNPOWDER -> gunpowder += amount;
            case OAK_PLANKS -> oakPlanks += amount;
            case LAPIS_LAZULI -> lapisLazuli += amount;
            case SPYGLASS -> spyglass += amount;
            case GOLD_INGOT -> goldIngot += amount;
            case DIAMOND -> diamond += amount;
            case OAK_LOG -> oakLog += amount;
            case BLAZE_ROD -> blazeRod += amount;
            case GOLD_BLOCK -> goldBlock += amount;
            case IRON_BLOCK -> ironBlock += amount;
        }
    }

    public void set(StationMaterial material, int amount) {
        switch (material) {
            case IRON -> iron = Math.max(0, amount);
            case GLOWSTONE -> glowstone = Math.max(0, amount);
            case REDSTONE -> redstone = Math.max(0, amount);
            case COPPER -> copper = Math.max(0, amount);
            case GUNPOWDER -> gunpowder = Math.max(0, amount);
            case OAK_PLANKS -> oakPlanks = Math.max(0, amount);
            case LAPIS_LAZULI -> lapisLazuli = Math.max(0, amount);
            case SPYGLASS -> spyglass = Math.max(0, amount);
            case GOLD_INGOT -> goldIngot = Math.max(0, amount);
            case DIAMOND -> diamond = Math.max(0, amount);
            case OAK_LOG -> oakLog = Math.max(0, amount);
            case BLAZE_ROD -> blazeRod = Math.max(0, amount);
            case GOLD_BLOCK -> goldBlock = Math.max(0, amount);
            case IRON_BLOCK -> ironBlock = Math.max(0, amount);
        }
    }

    public void clearMaterials() {
        iron = 0;
        glowstone = 0;
        redstone = 0;
        copper = 0;
        gunpowder = 0;
        oakPlanks = 0;
        lapisLazuli = 0;
        spyglass = 0;
        goldIngot = 0;
        diamond = 0;
        oakLog = 0;
        blazeRod = 0;
        goldBlock = 0;
        ironBlock = 0;
    }

    public boolean hasAnyMaterial() {
        return iron > 0 || glowstone > 0 || redstone > 0 || copper > 0 || gunpowder > 0
                || oakPlanks > 0 || lapisLazuli > 0 || spyglass > 0 || goldIngot > 0 || diamond > 0
                || oakLog > 0 || blazeRod > 0 || goldBlock > 0 || ironBlock > 0;
    }

    public StationRecipe selectedRecipe() {
        return selectedRecipe;
    }

    public void selectedRecipe(StationRecipe recipe) {
        this.selectedRecipe = recipe;
    }
}
