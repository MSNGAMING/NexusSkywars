package dev.nexusdevs.nexusskywars.paper.game;

import dev.nexusdevs.nexusskywars.api.model.ChestTier;
import dev.nexusdevs.nexusskywars.core.model.LootEntry;
import dev.nexusdevs.nexusskywars.core.model.LootTable;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Smart 3-tier chest loot distributor (Island / Semi-Mid / Center):
 * - Guarantees core island essentials (weapon, building blocks, armor) so spawn RNG never ruins rounds.
 * - Regenerates smashed chests automatically on refill.
 */
public final class SmartLootEngine {
    private final NexusSkywarsPlugin plugin;

    public SmartLootEngine(NexusSkywarsPlugin plugin) {
        this.plugin = plugin;
    }

    public void populateArenaChests(Arena arena, String voteChestTier, boolean regenerateBroken) {
        boolean guaranteeEssentials = plugin.getConfigManager().getMainConfig()
                .getBoolean("gameplay.guaranteed-island-essentials", true);

        for (Map.Entry<Location, ChestTier> entry : arena.getClassifiedChests().entrySet()) {
            Location loc = entry.getKey();
            ChestTier chestTier = entry.getValue();
            LootTable table = resolveTable(voteChestTier, chestTier);
            if (table == null || table.getEntries().isEmpty()) continue;

            List<ItemStack> rolled = rollChestItems(table, guaranteeEssentials && chestTier == ChestTier.ISLAND);

            plugin.getScheduler().runAtLocation(loc, () -> {
                Block block = loc.getBlock();
                if (block.getType() != Material.CHEST && block.getType() != Material.TRAPPED_CHEST) {
                    if (!regenerateBroken) return;
                    block.setType(Material.CHEST, false);
                }
                if (block.getState() instanceof Chest chest) {
                    Inventory inv = chest.getBlockInventory();
                    inv.clear();
                    List<Integer> slots = new ArrayList<>();
                    for (int i = 0; i < inv.getSize(); i++) slots.add(i);
                    Collections.shuffle(slots);
                    for (int i = 0; i < Math.min(rolled.size(), slots.size()); i++) {
                        inv.setItem(slots.get(i), rolled.get(i));
                    }
                }
            });
        }
    }

    public List<ItemStack> rollSampleChest(LootTable table) {
        return rollChestItems(table, table.getChestTier() == ChestTier.ISLAND);
    }

    private List<ItemStack> rollChestItems(LootTable table, boolean guaranteeEssentials) {
        List<ItemStack> result = new ArrayList<>();
        Set<String> pickedIds = new HashSet<>();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int targetCount = rng.nextInt(table.getMinItemsPerChest(), table.getMaxItemsPerChest() + 1);

        if (guaranteeEssentials) {
            for (String essential : List.of("WEAPON", "BLOCKS", "ARMOR")) {
                if (result.size() >= table.getMaxItemsPerChest()) break;
                LootEntry picked = pickWeighted(table.getEntries().stream()
                        .filter(e -> e.getEssentialCategory().equals(essential) && !pickedIds.contains(e.getId()))
                        .toList());
                if (picked != null) {
                    pickedIds.add(picked.getId());
                    result.add(instantiate(picked, rng));
                }
            }
        }

        int safety = 0;
        while (result.size() < targetCount && safety++ < 25) {
            List<LootEntry> remaining = table.getEntries().stream()
                    .filter(e -> !pickedIds.contains(e.getId()))
                    .toList();
            LootEntry picked = pickWeighted(remaining.isEmpty() ? table.getEntries() : remaining);
            if (picked == null) break;
            pickedIds.add(picked.getId());
            result.add(instantiate(picked, rng));
        }
        return result;
    }

    private LootEntry pickWeighted(List<LootEntry> list) {
        if (list.isEmpty()) return null;
        double total = 0;
        for (LootEntry e : list) total += e.getWeight();
        double roll = ThreadLocalRandom.current().nextDouble() * total;
        double acc = 0;
        for (LootEntry e : list) {
            acc += e.getWeight();
            if (roll <= acc) return e;
        }
        return list.getLast();
    }

    private ItemStack instantiate(LootEntry entry, ThreadLocalRandom rng) {
        int amount = rng.nextInt(entry.getMinAmount(), entry.getMaxAmount() + 1);
        String ref = (entry.getSerializedBytesBase64() != null && !entry.getSerializedBytesBase64().isEmpty())
                ? "b64:" + entry.getSerializedBytesBase64() : entry.getItemRef();
        return plugin.getItemAdapter().resolveItem(ref, amount);
    }

    private LootTable resolveTable(String voteTier, ChestTier chestTier) {
        Map<String, LootTable> tables = plugin.getConfigManager().getLootTables();
        LootTable exact = tables.get(voteTier.toUpperCase() + "_" + chestTier.name());
        if (exact != null) return exact;
        LootTable normalFallback = tables.get("NORMAL_" + chestTier.name());
        if (normalFallback != null) return normalFallback;
        return tables.values().stream().findFirst().orElse(null);
    }
}
