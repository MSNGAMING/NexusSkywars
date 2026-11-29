package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.core.model.CosmeticDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class CosmeticsShopMenu extends NexusMenu {
    private final CosmeticDefinition.Category filter;

    public CosmeticsShopMenu(NexusSkywarsPlugin plugin, Player viewer, CosmeticDefinition.Category filter) {
        super(plugin, viewer);
        this.filter = filter;
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse(filter == null
                ? "<light_purple><bold>EULA-Safe Cosmetics</bold>"
                : "<light_purple><bold>Cosmetics: " + filter.getDisplayName());
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(viewer.getUniqueId(), viewer.getName());

        if (filter == null) {
            CosmeticDefinition.Category[] cats = {
                    CosmeticDefinition.Category.CAGE,
                    CosmeticDefinition.Category.KILL_EFFECT,
                    CosmeticDefinition.Category.PROJECTILE_TRAIL,
                    CosmeticDefinition.Category.VICTORY_DANCE
            };
            String[] icons = {"GLASS", "LIGHTNING_ROD", "BLAZE_POWDER", "FIREWORK_ROCKET"};
            int[] slots = {11, 13, 15, 22};
            for (int i = 0; i < cats.length; i++) {
                CosmeticDefinition.Category c = cats[i];
                String equipped = profile.getEquippedCosmetic(c);
                setButton(slots[i], plugin.getItemAdapter().buildGuiItem(
                        icons[i],
                        "<gold><bold>" + c.getDisplayName(),
                        List.of("<gray>Equipped: <aqua>" + (equipped == null ? "None" : equipped),
                                "", "<yellow>Click to browse!"),
                        Map.of(), false, null, null
                ), e -> new CosmeticsShopMenu(plugin, viewer, c).open());
            }
            setButton(40, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                    e -> plugin.getMenuManager().openPlayMenu(viewer));
            return;
        }

        int slot = 10;
        for (CosmeticDefinition cos : plugin.getConfigManager().getCosmetics().values()) {
            if (cos.category() != filter) continue;
            if (slot > 34) break;
            boolean unlocked = cos.price() <= 0 || profile.getUnlockedCosmetics().contains(cos.id());
            boolean equipped = cos.id().equals(profile.getEquippedCosmetic(filter));
            List<String> lore = new ArrayList<>(cos.lore());
            lore.add("<gray>Rarity: <light_purple>" + cos.rarity());
            lore.add("");
            if (equipped) lore.add("<green><bold>EQUIPPED");
            else if (unlocked) lore.add("<yellow>Click to Equip");
            else lore.add("<gold>Price: <white>" + (long) cos.price() + " Coins");

            ItemStack item = plugin.getItemAdapter().buildGuiItem(
                    cos.iconMaterial(), cos.displayName(), lore, Map.of(), equipped, null, null);
            setButton(slot++, item, e -> {
                if (unlocked) {
                    profile.getEquippedCosmetics().put(filter, cos.id());
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("UI_BUTTON_CLICK");
                    refresh();
                } else if (profile.getCoins() >= cos.price()) {
                    profile.addCoins(-cos.price());
                    profile.getUnlockedCosmetics().add(cos.id());
                    profile.getEquippedCosmetics().put(filter, cos.id());
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("ENTITY_PLAYER_LEVELUP");
                    refresh();
                } else {
                    playSound("ENTITY_VILLAGER_NO");
                }
            });
        }
        setButton(40, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> new CosmeticsShopMenu(plugin, viewer, null).open());
    }
}
