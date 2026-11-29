package dev.nexusdevs.nexusskywars.paper.gui.admin;

import dev.nexusdevs.nexusskywars.core.model.MenuBlueprint;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Live In-Game Menu Designer:
 * - Move/swap slots directly inside the GUI
 * - Replace button icon from held item
 * - Edit MiniMessage title, button display name, and action via Paper Dialogs / chat
 * - Auto-persists immediately to menus/<id>.yml
 */
public final class LiveMenuDesignerMenu extends NexusMenu {
    private final String blueprintId;
    private Integer movingFromSlot = null;

    public LiveMenuDesignerMenu(NexusSkywarsPlugin plugin, Player viewer, String blueprintId) {
        super(plugin, viewer);
        this.blueprintId = blueprintId;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<light_purple><bold>Menu Designer: " + blueprintId);
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        MenuBlueprint bp = plugin.getConfigManager().getMenuBlueprints().get(blueprintId);
        if (bp == null) return;

        int editableSlots = Math.min(45, bp.getRows() * 9);
        for (int slot = 0; slot < editableSlots; slot++) {
            final int s = slot;
            MenuBlueprint.SlotSpec spec = bp.getSlots().get(s);
            ItemStack display;
            if (spec != null) {
                List<String> lore = new ArrayList<>(spec.getLore());
                lore.add("");
                lore.add("<dark_gray>Action: <aqua>" + spec.getAction());
                lore.add("<yellow>Left-Click: Pick Up / Move Slot");
                lore.add("<green>Right-Click: Edit Name (Dialog/Chat)");
                lore.add("<light_purple>Shift-Left: Set Icon From Hand");
                lore.add("<red>Shift-Right: Delete Slot");
                display = plugin.getItemAdapter().buildGuiItem(
                        spec.getItemRef(), spec.getDisplayName(), lore, Map.of(),
                        movingFromSlot != null && movingFromSlot == s, spec.getItemModel(), spec.getCustomModelData());
            } else {
                display = plugin.getItemAdapter().buildGuiItem(
                        "LIGHT_GRAY_STAINED_GLASS_PANE",
                        "<gray>Empty Slot #" + s,
                        List.of("<yellow>Click to drop moved button here",
                                "<green>Shift-Left: Create New Button Here"),
                        Map.of(), false, null, null);
            }

            setButton(s, display, e -> {
                if (movingFromSlot != null) {
                    if (movingFromSlot != s) {
                        MenuBlueprint.SlotSpec moving = bp.getSlots().remove(movingFromSlot);
                        MenuBlueprint.SlotSpec displaced = bp.getSlots().put(s, moving);
                        if (displaced != null) bp.getSlots().put(movingFromSlot, displaced);
                        plugin.getConfigManager().saveMenuBlueprint(bp);
                    }
                    movingFromSlot = null;
                    playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
                    refresh();
                    return;
                }

                if (spec == null) {
                    if (e.getClick() == ClickType.SHIFT_LEFT) {
                        ItemStack hand = viewer.getInventory().getItemInMainHand();
                        String mat = hand.getType() != Material.AIR ? hand.getType().name() : "PAPER";
                        bp.getSlots().put(s, new MenuBlueprint.SlotSpec(
                                mat, "<white>New Button", List.of("<gray>Edited live in-game"),
                                "NONE", "", "UI_BUTTON_CLICK", false, "", null));
                        plugin.getConfigManager().saveMenuBlueprint(bp);
                        playSound("UI_BUTTON_CLICK");
                        refresh();
                    }
                    return;
                }

                if (e.getClick() == ClickType.LEFT) {
                    movingFromSlot = s;
                    playSound("UI_BUTTON_CLICK");
                    refresh();
                } else if (e.getClick() == ClickType.RIGHT) {
                    plugin.getInputBridge().promptText(viewer, "Edit Button Name", "MiniMessage Display Name",
                            spec.getDisplayName(), val -> {
                                spec.setDisplayName(val);
                                plugin.getConfigManager().saveMenuBlueprint(bp);
                                new LiveMenuDesignerMenu(plugin, viewer, blueprintId).open();
                            });
                } else if (e.getClick() == ClickType.SHIFT_LEFT) {
                    ItemStack hand = viewer.getInventory().getItemInMainHand();
                    if (hand.getType() != Material.AIR) {
                        spec.setItemRef(hand.getType().name());
                        plugin.getConfigManager().saveMenuBlueprint(bp);
                        playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
                        refresh();
                    }
                } else if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    bp.getSlots().remove(s);
                    plugin.getConfigManager().saveMenuBlueprint(bp);
                    playSound("ENTITY_ITEM_BREAK");
                    refresh();
                }
            });
        }

        // Control bar (45..53)
        setButton(45, plugin.getItemAdapter().buildGuiItem("NAME_TAG", "<gold>Edit Menu Title",
                List.of("<gray>Current: " + bp.getTitle(), "<yellow>Supports MiniMessage & resource pack font tags!"),
                Map.of(), false, null, null), e -> {
            plugin.getInputBridge().promptText(viewer, "Edit Menu Title", "MiniMessage Title", bp.getTitle(), val -> {
                bp.setTitle(val);
                plugin.getConfigManager().saveMenuBlueprint(bp);
                new LiveMenuDesignerMenu(plugin, viewer, blueprintId).open();
            });
        });

        setButton(47, plugin.getItemAdapter().buildGuiItem("COMPARATOR", "<aqua>Switch Blueprint",
                List.of("<gray>Toggle between play_menu and admin_hub."), Map.of(), false, null, null), e -> {
            String next = blueprintId.equals("play_menu") ? "admin_hub" : "play_menu";
            new LiveMenuDesignerMenu(plugin, viewer, next).open();
        });

        setButton(53, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back to Admin Hub",
                List.of(), Map.of(), false, null, null), e -> plugin.getMenuManager().openAdminHub(viewer));
    }
}
