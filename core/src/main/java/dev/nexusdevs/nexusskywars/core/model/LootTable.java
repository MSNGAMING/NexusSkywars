package dev.nexusdevs.nexusskywars.core.model;

import dev.nexusdevs.nexusskywars.api.model.ChestTier;

import java.util.ArrayList;
import java.util.List;

public final class LootTable {
    private final String id;
    private final String voteTier; // BASIC, NORMAL, OVERPOWERED
    private final ChestTier chestTier;
    private int minItemsPerChest;
    private int maxItemsPerChest;
    private final List<LootEntry> entries = new ArrayList<>();

    public LootTable(String id, String voteTier, ChestTier chestTier, int minItemsPerChest, int maxItemsPerChest) {
        this.id = id;
        this.voteTier = voteTier;
        this.chestTier = chestTier;
        this.minItemsPerChest = minItemsPerChest;
        this.maxItemsPerChest = maxItemsPerChest;
    }

    public String getId() { return id; }
    public String getVoteTier() { return voteTier; }
    public ChestTier getChestTier() { return chestTier; }
    public int getMinItemsPerChest() { return minItemsPerChest; }
    public void setMinItemsPerChest(int v) { this.minItemsPerChest = Math.max(1, v); }
    public int getMaxItemsPerChest() { return maxItemsPerChest; }
    public void setMaxItemsPerChest(int v) { this.maxItemsPerChest = Math.max(minItemsPerChest, v); }
    public List<LootEntry> getEntries() { return entries; }
}
