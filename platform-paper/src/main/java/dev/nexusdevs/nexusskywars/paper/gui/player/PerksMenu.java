package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.core.model.PerkDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class PerksMenu extends NexusMenu {
    public PerksMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<green><bold>SkyWars Perks</bold>");
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        PlayerProfile profile = plugin.getPlayerDataCache().getOrCreate(viewer.getUniqueId(), viewer.getName());

        int slot = 10;
        for (PerkDefinition perk : plugin.getConfigManager().getPerks().values()) {
            if (slot > 25) break;
            if (slot % 9 == 0) slot++;
            if (slot % 9 == 8) slot += 2;

            int current = profile.getPerkTier(perk.id());
            boolean maxed = current >= perk.maxTier();
            double nextCost = perk.costForTier(current + 1);
            double displayVal = perk.valueAtTier(Math.max(1, current));

            List<String> lore = new ArrayList<>();
            for (String line : perk.description()) {
                lore.add(line.replace("{value}", String.valueOf(displayVal)));
            }
            lore.add("");
            lore.add("<gray>Tier: <aqua>" + current + "<gray>/<white>" + perk.maxTier());
            lore.add(maxed ? "<green><bold>MAXED OUT" : "<gold>Upgrade Cost: <white>" + (long) nextCost + " Coins");

            setButton(slot++, plugin.getItemAdapter().buildGuiItem(
                    perk.iconMaterial(), perk.displayName(), lore, Map.of(), current > 0, null, null
            ), e -> {
                if (maxed) return;
                if (profile.getCoins() >= nextCost) {
                    profile.addCoins(-nextCost);
                    profile.getPerkTiers().put(perk.id(), current + 1);
                    plugin.getPlayerDataCache().save(viewer.getUniqueId());
                    playSound("ENTITY_PLAYER_LEVELUP");
                    refresh();
                } else {
                    playSound("ENTITY_VILLAGER_NO");
                    plugin.getTextEngine().sendRaw(viewer, "<red>Insufficient coins!");
                }
            });
        }
        setButton(31, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> plugin.getMenuManager().openPlayMenu(viewer));
    }
}
