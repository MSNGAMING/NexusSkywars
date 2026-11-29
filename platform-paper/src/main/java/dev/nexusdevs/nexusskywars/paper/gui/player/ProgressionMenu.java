package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.core.model.CosmeticDefinition;
import dev.nexusdevs.nexusskywars.core.model.PlayerProfile;
import dev.nexusdevs.nexusskywars.core.progression.LevelCalculator;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * SkyWars Levels, Prestige Emblem showcase, Ranked Division, and Soul Well cosmetic roll.
 */
public final class ProgressionMenu extends NexusMenu {
    public ProgressionMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<aqua><bold>Progression & Soul Well</bold>");
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        PlayerProfile p = plugin.getPlayerDataCache().getOrCreate(viewer.getUniqueId(), viewer.getName());
        int level = LevelCalculator.levelForXp(p.getXp());
        String prestigeTag = LevelCalculator.prestigeColorTag(level);

        setButton(11, plugin.getItemAdapter().buildGuiItem(
                "EXPERIENCE_BOTTLE",
                prestigeTag + "<bold>SkyWars Level " + level + " ★",
                List.of(
                        "<gray>Total XP: <white>" + p.getXp(),
                        "<gray>Wins: <green>" + p.getWins() + " <dark_gray>| <gray>Kills: <gold>" + p.getKills(),
                        "<gray>Ranked Rating: <aqua>" + p.getRankedRating() + " (" + LevelCalculator.rankedDivision(p.getRankedRating()) + "<aqua>)",
                        "<gray>Coins: <yellow>" + (long) p.getCoins()
                ), Map.of(), true, null, null), null);

        setButton(15, plugin.getItemAdapter().buildGuiItem(
                "END_PORTAL_FRAME",
                "<dark_purple><bold>Soul Well Roll",
                List.of(
                        "<gray>Current Souls: <aqua>" + p.getSouls() + "<gray>/250",
                        "<gray>Cost: <white>10 Souls",
                        "<gray>Duplicates automatically convert to <gold>500 Coins<gray>!",
                        "",
                        "<yellow>Click to roll the Soul Well!"
                ), Map.of(), p.getSouls() >= 10, null, null), e -> {
            if (p.getSouls() < 10) {
                playSound("ENTITY_VILLAGER_NO");
                plugin.getTextEngine().sendRaw(viewer, "<red>You need at least 10 Souls to roll!");
                return;
            }
            p.addSouls(-10);
            List<CosmeticDefinition> pool = new ArrayList<>(plugin.getConfigManager().getCosmetics().values());
            if (!pool.isEmpty()) {
                CosmeticDefinition won = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
                if (p.getUnlockedCosmetics().add(won.id())) {
                    plugin.getTextEngine().sendRaw(viewer,
                            "<light_purple><bold>SOUL WELL!</bold> <gray>Unlocked " + won.displayName());
                } else {
                    p.addCoins(500);
                    plugin.getTextEngine().sendRaw(viewer,
                            "<gold><bold>DUPLICATE!</bold> <gray>Converted " + won.displayName() + " <gray>into <yellow>+500 Coins<gray>!");
                }
                playSound("ENTITY_PLAYER_LEVELUP");
                plugin.getPlayerDataCache().save(viewer.getUniqueId());
                refresh();
            }
        });

        setButton(22, plugin.getItemAdapter().buildGuiItem("ARROW", "<yellow>Back", List.of(), Map.of(), false, null, null),
                e -> plugin.getMenuManager().openPlayMenu(viewer));
    }
}
