package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.core.model.KitDefinition;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * One-click Visual Kit Creator capturing the admin's current inventory via Paper byte serialization.
 */
public final class KitCreatorMenu extends NexusMenu {
    public KitCreatorMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<green><bold>Visual Kit Creator</bold>");
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        fillBackground("BLACK_STAINED_GLASS_PANE");
        int slot = 10;
        for (KitDefinition kit : plugin.getConfigManager().getKits().values()) {
            if (slot > 25) break;
            setButton(slot++, plugin.getItemAdapter().buildGuiItem(
                    kit.getIconMaterial(),
                    kit.getDisplayName(),
                    List.of("<gray>ID: " + kit.getId(),
                            "<gray>Price: <gold>" + (long) kit.getPrice(),
                            "<gray>Items: " + kit.getSerializedSlotItems().size(),
                            "<yellow>Left-Click: Edit Price",
                            "<aqua>Right-Click: Overwrite Items From Your Inventory"),
                    Map.of(), false, null, null
            ), e -> {
                if (e.isRightClick()) {
                    captureInventoryIntoKit(viewer, kit);
                    plugin.getConfigManager().saveKit(kit);
                    playSound("ENTITY_PLAYER_LEVELUP");
                    plugin.getTextEngine().sendRaw(viewer, "<green>Captured inventory into kit <white>" + kit.getId());
                    refresh();
                } else {
                    plugin.getInputBridge().promptText(viewer, "Edit Kit Price", "Price for " + kit.getId(),
                            String.valueOf((long) kit.getPrice()), val -> {
                                try {
                                    kit.setPrice(Double.parseDouble(val));
                                    plugin.getConfigManager().saveKit(kit);
                                } catch (NumberFormatException ignored) {}
                                new KitCreatorMenu(plugin, viewer).open();
                            });
                }
            });
        }

        setButton(31, plugin.getItemAdapter().buildGuiItem("ANVIL", "<green><bold>+ Capture New Kit From Inventory",
                List.of("<gray>Saves your current hotbar, inventory, and armor",
                        "<gray>directly into kits.yml without hand-editing YAML."),
                Map.of(), true, null, null), e -> {
            plugin.getInputBridge().promptText(viewer, "Create New Kit", "Kit ID", "brawler", raw -> {
                String id = raw.toLowerCase().replaceAll("[^a-z0-9_]", "");
                if (id.isEmpty()) return;
                ItemStack hand = viewer.getInventory().getItemInMainHand();
                String icon = (hand.getType() != Material.AIR) ? hand.getType().name() : "IRON_SWORD";
                KitDefinition def = new KitDefinition(id, "<gold>" + id, icon, 1500, "", "ALL");
                def.setLore(List.of("<gray>Custom kit created in-game."));
                captureInventoryIntoKit(viewer, def);
                plugin.getConfigManager().saveKit(def);
                plugin.getTextEngine().sendRaw(viewer, "<green>Created kit <white>" + id + "<green>!");
                new KitCreatorMenu(plugin, viewer).open();
            });
        });

        setButton(27, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> plugin.getMenuManager().openAdminHub(viewer));
    }

    private void captureInventoryIntoKit(Player admin, KitDefinition kit) {
        kit.getSerializedSlotItems().clear();
        ItemStack[] contents = admin.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item != null && item.getType() != Material.AIR) {
                kit.getSerializedSlotItems().put(i, "b64:" + plugin.getItemAdapter().serializeBase64(item));
            }
        }
    }
}
