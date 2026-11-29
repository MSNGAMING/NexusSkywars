package dev.nexusdevs.nexusskywars.paper.gui.player;

import dev.nexusdevs.nexusskywars.api.model.GameState;
import dev.nexusdevs.nexusskywars.paper.NexusSkywarsPlugin;
import dev.nexusdevs.nexusskywars.paper.arena.Arena;
import dev.nexusdevs.nexusskywars.paper.gui.engine.NexusMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

public final class PlayMenu extends NexusMenu {
    public PlayMenu(NexusSkywarsPlugin plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    public Component title() {
        return plugin.getTextEngine().parse("<gradient:#38bdf8:#818cf8><bold>Arena Browser</bold></gradient>");
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        fillBackground("GRAY_STAINED_GLASS_PANE");
        int slot = 10;
        for (Arena arena : plugin.getArenaManager().getArenas().values()) {
            if (slot > 34) break;
            if (slot % 9 == 0) slot++;
            if (slot % 9 == 8) slot += 2;

            var match = plugin.getMatchManager().getMatch(arena.getId());
            GameState state = match != null ? match.getState() : (arena.isEnabled() ? GameState.WAITING : GameState.DISABLED);
            int players = match != null ? match.getAlivePlayers().size() : 0;

            String icon = switch (state) {
                case WAITING -> "LIME_CONCRETE";
                case STARTING -> "YELLOW_CONCRETE";
                case ACTIVE, REFILL, SUDDEN_DEATH -> "RED_CONCRETE";
                case RESETTING -> "LIGHT_BLUE_CONCRETE";
                default -> "GRAY_CONCRETE";
            };

            ItemStack item = plugin.getItemAdapter().buildGuiItem(
                    icon,
                    "<aqua><bold>" + arena.getDisplayName(),
                    List.of(
                            "<gray>Mode: <white>" + arena.getMode().getDisplayName(),
                            "<gray>Combat: <yellow>" + arena.getCombatProfile().getDisplayName(),
                            "<gray>State: <white>" + state.name(),
                            "<gray>Players: <green>" + players + "<gray>/<white>" + arena.getMaxPlayers(),
                            "",
                            "<yellow>Click to join!"
                    ),
                    Map.of(), state == GameState.STARTING, null, null
            );

            setButton(slot++, item, e -> {
                playSound("UI_BUTTON_CLICK");
                viewer.closeInventory();
                plugin.getMatchManager().joinArena(viewer, arena.getId());
            });
        }

        setButton(40, plugin.getItemAdapter().buildGuiItem(
                "ARROW", "<yellow>Back to Play Hub", List.of(), Map.of(), false, null, null),
                e -> plugin.getMenuManager().openPlayMenu(viewer));
    }
}
