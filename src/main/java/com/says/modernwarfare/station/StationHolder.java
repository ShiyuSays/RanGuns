package com.says.modernwarfare.station;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * 大箱子 GUI 的持有者。用于把所有“枪械合成台”界面与普通箱子区分开。
 */
public final class StationHolder implements InventoryHolder {

    private final String stationId;
    private Inventory inventory;

    public StationHolder(String stationId) {
        this.stationId = stationId;
    }

    public String stationId() {
        return stationId;
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
