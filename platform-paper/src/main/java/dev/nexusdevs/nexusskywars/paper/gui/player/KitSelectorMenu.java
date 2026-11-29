package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.core.model.KitDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class KitSelectorMenu extends NexusMenu {
    public KitSelectorMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<gold><bold>Kits & Hotbar Layouts</bold>");
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(viewer.getUniqueId(), viewer.getName());

        List<KitDefinition> sorted = new ArrayList<>(plugin.getConfigManager().getKits().values());
        sorted.sort(Comparator.comparing((KitDefinition k) -> !profile.getFavoriteKits().contains(k.getId()))
                .thenComparing(KitDefinition::getPrice));

        int slot = 10;
        for (KitDefinition kit : sorted) {
            if (slot > 34) break;
            if (slot % 9 == 0) slot++;
            if (slot % 9 == 8) slot += 2;

            boolean hasPerm = kit.getPermission() == null || kit.getPermission().isBlank()
                    || viewer.hasPermission(kit.getPermission());
            boolean unlocked = hasPerm && (kit.getPrice() <= 0 || profile.getUnlockedKits().contains(kit.getId()));
            boolean selected = kit.getId().equalsIgnoreCase(profile.getSelectedKit());
            boolean fav = profile.getFavoriteKits().contains(kit.getId());

            List<String> lore = new ArrayList<>(kit.getLore());
            lore.add("");
            lore.add("<gray>Scope: <aqua>" + kit.getModeScope());
            lore.add(fav ? "<gold>★ Favorited" : "<dark_gray>☆ Shift-Click to Favorite");
            if (!hasPerm) {
                lore.add("<red><bold>LOCKED <gray>(Requires permission)");
            } else if (selected) {
                lore.add("<green><bold>SELECTED");
                lore.add("<yellow>Right-Click: Edit Hotbar Layout");
            } else if (unlocked) {
                lore.add("<green>Left-Click: Select Kit");
                lore.add("<yellow>Right-Click: Edit Hotbar Layout");
            } else {
                lore.add("<gold>Price: <white>" + (long) kit.getPrice() + " Coins");
                lore.add("<yellow>Left-Click: Purchase Kit");
            }

            ItemStack icon = plugin.getItemAdapter().buildGuiItem(
                    kit.getIconMaterial(),
                    (fav ? "<gold>★ " : "") + kit.getDisplayName(),
                    lore, Map.of(), selected, null, null);

            setButton(slot++, icon, e -> {
                if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
                    if (profile.getFavoriteKits().contains(kit.getId())) {
                        profile.getFavoriteKits().remove(kit.getId());
                    } else {
                        profile.getFavoriteKits().add(kit.getId());
                    }
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("ENTITY_EXPERIENCE_ORB_PICKUP");
                    refresh();
                    return;
                }
                if (!hasPerm) {
                    playSound("ENTITY_VILLAGER_NO");
                    plugin.getTextEngine().send(viewer, "no-permission");
                    return;
                }
                if (e.getClick() == ClickType.RIGHT && unlocked) {
                    new KitHotbarEditorMenu(plugin, viewer, kit).open();
                    return;
                }
                if (unlocked) {
                    profile.setSelectedKit(kit.getId());
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("UI_BUTTON_CLICK");
                    refresh();
                } else if (profile.getCoins() >= kit.getPrice()) {
                    profile.addCoins(-kit.getPrice());
                    profile.getUnlockedKits().add(kit.getId());
                    profile.setSelectedKit(kit.getId());
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("ENTITY_PLAYER_LEVELUP");
                    refresh();
                } else {
                    playSound("ENTITY_VILLAGER_NO");
                    plugin.getTextEngine().sendRaw(viewer, "<red>Not enough coins to unlock this kit!");
                }
            });
        }

        setButton(40, plugin.getItemAdapter().buildGuiItem(
                "ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> plugin.getMenuManager().openPlayMenu(viewer));
    }
}
