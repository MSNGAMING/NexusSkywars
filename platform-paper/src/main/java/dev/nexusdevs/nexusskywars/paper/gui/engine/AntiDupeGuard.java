package dev.nexusdevs.nexusskywars.paper.gui.engine;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Blocks shift-click, hotbar number-key swaps, offhand swaps, double-click collect,
 * and 1.21-26.3 bundle-in-GUI cursor duplication vectors across all NexusSkywars menus.
 */
public final class AntiDupeGuard {

    private AntiDupeGuard() {}

    public static boolean isBlockedAction(InventoryClickEvent event, boolean allowBottomInventory) {
        ClickType click = event.getClick();
        InventoryAction action = event.getAction();

        // Always block bundle interactions inside GUIs
        if (isBundle(event.getCursor()) || isBundle(event.getCurrentItem())) {
            return true;
        }

        if (click == ClickType.SWAP_OFFHAND
                || click == ClickType.NUMBER_KEY
                || click == ClickType.DOUBLE_CLICK
                || click == ClickType.DROP
                || click == ClickType.CONTROL_DROP) {
            return true;
        }

        boolean clickedTop = event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getView().getTopInventory());

        if (action == InventoryAction.COLLECT_TO_CURSOR
                || action == InventoryAction.HOTBAR_SWAP
                || action == InventoryAction.CLONE_STACK) {
            return !allowBottomInventory;
        }

        // Allow shift-clicks on top-GUI buttons (already cancelled in MenuListener),
        // while blocking shift-clicks from bottom player inventory into the GUI.
        if (action == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            return !clickedTop && !allowBottomInventory;
        }

        return false;
    }

    private static boolean isBundle(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) return false;
        return stack.getType().name().endsWith("BUNDLE");
    }
}
