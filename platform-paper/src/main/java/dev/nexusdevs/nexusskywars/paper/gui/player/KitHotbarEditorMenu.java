package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.core.model.KitDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-kit hotbar slot swapper so players never have to reorganize hotbars on cage drop.
 */
public final class KitHotbarEditorMenu extends NexusMenu {
    private final KitDefinition kit;
    private Integer selectedOriginSlot = null;

    public KitHotbarEditorMenu(NexusSkywarsPlugin plugin, Player viewer, KitDefinition kit) {
        super(plugin, viewer);
        this.kit = kit;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<yellow>Hotbar Layout: " + kit.getDisplayName());
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        fillBackground("BLACK_STAINED_GLASS_PANE");
        PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(viewer.getUniqueId(), viewer.getName());
        Map<Integer, Integer> layout = profile.getKitHotbarLayouts()
                .computeIfAbsent(kit.getId(), k -> new HashMap<>());

        // Build effective hotbar slots 0..8
        Map<Integer, Integer> destToOrigin = new HashMap<>();
        for (int s = 0; s < 9; s++) {
            if (kit.getSerializedSlotItems().containsKey(s)) {
                int target = layout.getOrDefault(s, s);
                destToOrigin.put(target, s);
            }
        }

        for (int slot = 0; slot < 9; slot++) {
            final int guiSlot = 9 + slot;
            final int hotbarSlot = slot;
            Integer origin = destToOrigin.get(hotbarSlot);
            ItemStack display;
            boolean selected = selectedOriginSlot != null && selectedOriginSlot.equals(origin);
            if (origin != null) {
                String raw = kit.getSerializedSlotItems().get(origin);
                if (raw.startsWith("b64:")) {
                    display = plugin.getItemAdapter().resolveItem(raw, 1);
                } else {
                    String[] parts = raw.split(":");
                    display = plugin.getItemAdapter().resolveItem(parts[0], parts.length > 1 ? parseIntSafe(parts[1], 1) : 1);
                }
                if (selected) {
                    display = display.clone();
                    var meta = display.getItemMeta();
                    if (meta != null) {
                        meta.setEnchantmentGlintOverride(true);
                        display.setItemMeta(meta);
                    }
                }
            } else {
                display = plugin.getItemAdapter().buildGuiItem("LIGHT_GRAY_STAINED_GLASS_PANE",
                        "<gray>Empty Hotbar Slot " + (slot + 1),
                        List.of("<yellow>Click after selecting an item to move it here."),
                        Map.of(), false, null, null);
            }
            setButton(guiSlot, display, e -> {
                if (selectedOriginSlot == null) {
                    if (origin != null) {
                        selectedOriginSlot = origin;
                        playSound("UI_BUTTON_CLICK");
                        plugin.getTextEngine().sendRaw(viewer, "<yellow>Click destination slot (1-9) to place item.");
                        refresh();
                    }
                } else {
                    int previousDest = layout.getOrDefault(selectedOriginSlot, selectedOriginSlot);
                    if (origin != null && !origin.equals(selectedOriginSlot)) {
                        layout.put(origin, previousDest);
                    }
                    layout.put(selectedOriginSlot, hotbarSlot);
                    selectedOriginSlot = null;
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
                    refresh();
                }
            });
        }

        setButton(22, plugin.getItemAdapter().buildGuiItem("BARRIER", "<red>Reset Layout",
                List.of("<gray>Restore default kit slot order."), Map.of(), false, null, null), e -> {
            layout.clear();
            plugin.getPlayerDataCache().save(viewer.getUniqueId());
            refresh();
        });

        setButton(26, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back to Kits",
                List.of(), Map.of(), false, null, null), e -> new KitSelectorMenu(plugin, viewer).open());
    }

    private int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException ex) { return def; }
    }
}
