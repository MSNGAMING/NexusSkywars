package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.core.model.LootEntry;
import dev.nexusdevs.nexusskywars.core.model.LootTable;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Drag-and-drop Visual Loot Table Editor + Built-in Live Drop Simulator.
 * Admins can click any item in their bottom inventory to append it (preserving full
 * custom enchantments/nbt via Paper serializeAsBytes), tune weights via Dialog/chat,
 * cycle Essential tags (WEAPON/BLOCKS/ARMOR/UTILITY), or run a simulated chest roll.
 */
public final class LootTableEditorMenu extends NexusMenu {
    private final String tableId;

    public LootTableEditorMenu(NexusSkywarsPlugin plugin, Player viewer, String tableId) {
        super(plugin, viewer);
        this.tableId = tableId;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse(tableId == null
                ? "<aqua><bold>Loot Tables: Choose Tier"
                : "<aqua><bold>Loot Editor: " + tableId);
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public boolean allowPlayerInventoryClick() {
        return tableId != null;
    }

    @Override
    public void onPlayerInventoryClick(InventoryClickEvent event) {
        if (tableId == null) return;
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        LootTable table = plugin.getConfigManager().getLootTables().get(tableId);
        if (table == null) return;

        String b64 = plugin.getItemAdapter().serializeBase64(clicked);
        LootEntry entry = new LootEntry(
                "item_" + UUID.randomUUID().toString().substring(0, 6),
                clicked.getType().name(),
                b64,
                1,
                clicked.getAmount(),
                15.0,
                "NONE"
        );
        table.getEntries().add(entry);
        plugin.getConfigManager().saveLootTable(table);
        playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
        refresh();
    }

    @Override
    public void render() {
        fillBackground("BLACK_STAINED_GLASS_PANE");
        if (tableId == null) {
            int slot = 10;
            for (LootTable t : plugin.getConfigManager().getLootTables().values()) {
                if (slot > 43) break;
                setButton(slot++, plugin.getItemAdapter().buildGuiItem(
                        "CHEST",
                        "<gold>" + t.getId(),
                        List.of("<gray>Vote Tier: <white>" + t.getVoteTier(),
                                "<gray>Chest Tier: <aqua>" + t.getChestTier().getDisplayName(),
                                "<gray>Entries: <green>" + t.getEntries().size(),
                                "<yellow>Click to edit visually!"),
                        Map.of(), false, null, null
                ), e -> new LootTableEditorMenu(plugin, viewer, t.getId()).open());
            }
            setButton(49, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                    e -> plugin.getMenuManager().openAdminHub(viewer));
            return;
        }

        LootTable table = plugin.getConfigManager().getLootTables().get(tableId);
        if (table == null) return;

        int slot = 0;
        for (LootEntry entry : List.copyOf(table.getEntries())) {
            if (slot >= 45) break;
            String ref = (entry.getSerializedBytesBase64() != null && !entry.getSerializedBytesBase64().isEmpty())
                    ? "b64:" + entry.getSerializedBytesBase64() : entry.getItemRef();
            ItemStack item = plugin.getItemAdapter().buildGuiItem(
                    ref,
                    "<white>" + entry.getId() + " <gray>(" + entry.getItemRef() + ")",
                    List.of(
                            "<gray>Weight: <aqua>" + entry.getWeight(),
                            "<gray>Amount: <white>" + entry.getMinAmount() + " - " + entry.getMaxAmount(),
                            "<gray>Essential Tag: <gold>" + entry.getEssentialCategory(),
                            "",
                            "<yellow>Left-Click: Edit Weight",
                            "<aqua>Right-Click: Cycle Essential Tag",
                            "<red>Shift-Right-Click: Remove Entry"
                    ), Map.of(), !entry.getEssentialCategory().equals("NONE"), null, null);

            setButton(slot++, item, e -> {
                if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    table.getEntries().remove(entry);
                    plugin.getConfigManager().saveLootTable(table);
                    playSound("ENTITY_ITEM_BREAK");
                    refresh();
                } else if (e.getClick() == ClickType.RIGHT) {
                    List<String> cats = List.of("NONE", "WEAPON", "BLOCKS", "ARMOR", "UTILITY");
                    int next = (cats.indexOf(entry.getEssentialCategory()) + 1) % cats.size();
                    entry.setEssentialCategory(cats.get(next));
                    plugin.getConfigManager().saveLootTable(table);
                    playSound("UI_BUTTON_CLICK");
                    refresh();
                } else {
                    plugin.getInputBridge().promptText(viewer, "Edit Loot Weight", "Weight for " + entry.getId(),
                            String.valueOf(entry.getWeight()), val -> {
                                try {
                                    entry.setWeight(Double.parseDouble(val));
                                    plugin.getConfigManager().saveLootTable(table);
                                } catch (NumberFormatException ignored) {}
                                new LootTableEditorMenu(plugin, viewer, tableId).open();
                            });
                }
            });
        }

        // Toolbar row (45..53)
        setButton(46, plugin.getItemAdapter().buildGuiItem("BOOK", "<green>Tip: Add Items",
                List.of("<gray>Click any item in your own inventory", "<gray>to add it straight to this loot table!"),
                Map.of(), false, null, null), null);

        setButton(49, plugin.getItemAdapter().buildGuiItem("ENDER_CHEST", "<gold><bold>Run Drop Simulator",
                List.of("<gray>Rolls a sample chest using current weights", "<gray>and prints the generated loot to chat."),
                Map.of(), true, null, null), e -> {
            List<ItemStack> sample = plugin.getSmartLootEngine().rollSampleChest(table);
            plugin.getTextEngine().sendRaw(viewer, "<aqua><bold>Drop Simulator (" + table.getId() + "):");
            for (ItemStack s : sample) {
                plugin.getTextEngine().sendRaw(viewer, " <gray>- <white>" + s.getAmount() + "x " + s.getType().name());
            }
            playSound("BLOCK_CHEST_OPEN");
        });

        setButton(53, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> new LootTableEditorMenu(plugin, viewer, null).open());
    }
}
